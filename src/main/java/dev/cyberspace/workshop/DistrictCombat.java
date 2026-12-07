package dev.cyberspace.workshop;

import dev.cyberspace.core.CombatRules;
import dev.cyberspace.core.WeaponProgression;
import dev.cyberspace.core.CombatRules.Weapon;
import dev.cyberspace.core.Rules;
import dev.cyberspace.game.StreetNpc;
import dev.cyberspace.cyberware.Cyberware;
import dev.cyberspace.cyberware.CyberwareRuntime;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import static dev.cyberspace.workshop.DistrictTalents.Talent;

/** Single server authority for player weapon actions. No client-supplied damage or hit position. */
public final class DistrictCombat {
    private record Pending(ItemStack stack,ServerLevel level,long ready,long expires,boolean reload){}
    private static final WeakHashMap<ServerPlayer,Pending> pending=new WeakHashMap<>();
    private DistrictCombat(){}
    static boolean hunting(ServerPlayer p){
        var l=p.serverLevel();
        return (SewerRat.hunter(p,l)||DangerZones.insideAllowed(p,DangerZones.Zone.YARD)&&!p.isCreative()&&!p.isSpectator()&&p.isAlive())&&l.hasChunkAt(DistrictMap.TERMINAL)
            &&l.getBlockState(DistrictMap.TERMINAL).is(WorkshopContent.TERMINAL.get())
            &&WorkshopLedger.get(l).sewerEnabled()&&SewerZone.present(l);
    }
    static boolean eligible(ServerPlayer p){return hunting(p)||DistrictTalentRuntime.eligible(p)&&DistrictFactions.enabled(p.serverLevel());}
    static boolean firingArea(ServerPlayer p){return hunting(p)||inStreet(p);}
    static boolean inStreet(ServerPlayer p){return DistrictTalentRuntime.eligible(p)&&DistrictFactions.enabled(p.serverLevel())&&DistrictFactions.publicSpace(p.position());}
    private static boolean authorized(ServerPlayer p,WorkshopLedger l){return hunting(p)||inStreet(p)&&l.combat.contract(p.getUUID(),l.activeTicks())!=null;}
    static Weapon held(ServerPlayer p){return CombatArsenal.weapon(p.getMainHandItem());}
    static boolean permitted(ServerPlayer p,Weapon w){return TaczCompatibility.playable(p.getMainHandItem(),w)&&WeaponProgression.mayUse(w,WeaponQuality.tier(p.getMainHandItem(),w),DistrictTalents.level(WorkshopLedger.get(p.serverLevel()),p.getUUID()));}
    static void fire(ServerPlayer p){
        var w=held(p);if(w!=null&&!w.neuralLink()&&MilitechSecurity.blockAttack(p,aimedEntity(p,w.range)))return;
        if(w==null||!firingArea(p)){message(p,"Combate: calle pública o caza U01 habilitada");return;}
        boolean hunt=hunting(p);
        var level=p.serverLevel();var l=WorkshopLedger.get(level);var id=p.getUUID();long now=l.activeTicks();
        if(!permitted(p,w)){message(p,"Equipo no disponible o nivel RPG insuficiente para su tier");return;}
        if(!authorized(p,l)){message(p,"Necesitas un encargo de intervención de Mara");return;}
        var perks=hunt?DistrictTalentRuntime.recoveryPerks(p):DistrictTalentRuntime.active(p);var stack=p.getMainHandItem();var module=WeaponFirmware.installed(stack,w);
        if(w.neuralLink()&&(!perks.contains(Talent.SMART_LINK)||!smartHardware(p))){message(p,"Nexo: requiere enlace neural, cyberdeck y manos cibernéticas");return;}
        var action=pending.get(p);
        if(action!=null&&(action.stack()!=stack||action.level()!=level)){pending.remove(p);action=null;}
        if(action!=null&&action.reload()){message(p,"Recargando");return;}
        int cost=CombatRules.ammoCost(w,perks.contains(Talent.CELL_EFFICIENCY));
        if(CombatArsenal.magazine(stack,w)<cost){message(p,"Sin carga · recarga");return;}
        int stamina=WeaponFirmware.stamina(module,CombatRules.staminaCost(w,perks.contains(Talent.HEAVY_FRAME),perks.contains(Talent.BURST_CONTROL)));
        if(!l.combat.ready(id,now)||l.combat.stamina(id,now)<stamina){message(p,"Recuperando ritmo o energía");return;}
        if(w.pulseCharge()){
            if(action==null||action.stack()!=stack||action.level()!=level||now>action.expires()){
                int charge=WeaponFirmware.charge(module,perks.contains(Talent.PULSE_ENGINEER)?Math.max(8,w.charge-8):w.charge);
                pending.put(p,new Pending(stack,level,now+charge,now+charge+80,false));message(p,"Cargando pulso · vuelve a pulsar al terminar");return;
            }
            if(now<action.ready()){message(p,"Pulso aún en carga");return;}
        }
        boolean timed=w.pulseCharge()&&action!=null&&dev.cyberspace.core.TechnologyRules.synchronizedPulse(now,action.ready(),perks.contains(Talent.BOLT_CONTROL));
        if(w.neuralLink()&&DistrictTechnology.inFlight(p)){message(p,"SMART · espera la resolución del pulso");return;}
        var locked=w.neuralLink()?DistrictTechnology.lockedTarget(p,perks.contains(Talent.SMART_ACQUISITION)):null;
        if(w.neuralLink()&&locked==null){message(p,"SMART · mantén el objetivo dentro del visor hasta fijarlo");return;}
        boolean reflect=perks.contains(Talent.POWER_RELAY)&&CyberwareRuntime.profile(p).installed().containsKey(Cyberware.Slot.EYES)&&CyberwareRuntime.profile(p).installed().containsKey(Cyberware.Slot.HANDS);
        var resolution=hunt?null:w.neuralLink()&&locked instanceof StreetNpc n?new DistrictTechnology.Impact(n,dev.cyberspace.core.TechnologyRules.Route.DIRECT,null,null):DistrictTechnology.directOrPanel(p,w,reflect,w.pulseCharge());
        LivingEntity target=hunt?(w.neuralLink()?locked:DistrictTechnology.huntTarget(p,w)):resolution==null?null:resolution.target();
        if(hunt&&!(target instanceof SewerRat)&&!(target instanceof SewerBat)&&!(target instanceof StreetNpc n&&DangerZones.canDefend(p,n))){message(p,"Sólo fauna u hostiles autorizados; civiles y jugadores protegidos");return;}
        if(!hunt&&target instanceof StreetNpc n&&!DistrictFactions.canIntervene(p,n)){message(p,"Objetivo no autorizado");return;}
        if(target==null&&w.melee()){message(p,"Sin objetivo al alcance");return;}
        var talents=DistrictTalents.get(level);
        if(w.neuralLink()&&talents.ram(l,id)<WeaponFirmware.ram(module)){message(p,"RAM insuficiente");return;}
        int interval=WeaponFirmware.interval(module,w.family==CombatRules.Family.BLADE&&perks.contains(Talent.BLADE_FLOW)?Math.max(10,w.interval-4):w.interval);
        if(!l.combat.spend(id,now,stamina,interval))return;
        l.setDirty();pending.remove(p);p.swing(net.minecraft.world.InteractionHand.MAIN_HAND);CombatEffects.play(level,p.position(),w);
        if(!CombatArsenal.consume(stack,w,cost))throw new IllegalStateException("Weapon changed within server action");
        if(w.neuralLink())talents.spendRam(l,id,WeaponFirmware.ram(module));
        CombatNet.visual(p,"shoot");
        boolean focus=perks.contains(Talent.AIM_DISCIPLINE)&&(w.family==CombatRules.Family.SIDEARM||w.family==CombatRules.Family.TECH)&&RpgComposure.consume(p);
        float damage=target==null?0:CombatRules.damage(w,p.distanceTo(target),focus,perks.contains(Talent.BRUTE_FORCE),perks.contains(Talent.BLADE_FLOW));
        damage*=WeaponProgression.qualityFactor(w,WeaponQuality.tier(stack,w));
        if(resolution!=null)damage*=dev.cyberspace.core.TechnologyRules.factor(resolution.route(),timed);
        if(w.melee())damage+=Math.max(0,DistrictTalentRuntime.rank(p,DistrictTalents.Attribute.BODY)-3)*.05f;
        if(focus&&w==Weapon.PRECISION&&perks.contains(Talent.OPTICAL_SYNC)&&CyberwareRuntime.profile(p).installed().containsKey(Cyberware.Slot.EYES))damage+=1;
        if(w.neuralLink()){DistrictTechnology.launch(p,target,w,damage);message(p,"SMART · pulso en tránsito");return;}
        boolean hit=hunt?(target instanceof SewerRat rat?rat.huntHit(p,damage):target instanceof SewerBat bat?bat.huntHit(p,damage):target instanceof StreetNpc n&&DangerZones.strike(p,n,damage)):resolution!=null&&DistrictFactions.playerHit(p,resolution,damage,w.family,perks.contains(Talent.IMPACT_CONTROL)&&w.family==CombatRules.Family.BLUNT);
        if(hit&&resolution!=null&&resolution.route()!=dev.cyberspace.core.TechnologyRules.Route.DIRECT){var at=resolution.anchor();level.sendParticles(ParticleTypes.END_ROD,at.x,at.y,at.z,8,.1,.1,.1,.02);}
        if(!w.melee()&&target!=null){
            var at=target.getBoundingBox().getCenter();
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK,at.x,at.y,at.z,6,.1,.1,.1,.02);
        }
        message(p,(hit?(hunt?"Caza · impacto":timed?"TECH · sincronizado":resolution.route()==dev.cyberspace.core.TechnologyRules.Route.REFLECTOR?"POWER · rebote":resolution.route()==dev.cyberspace.core.TechnologyRules.Route.PHASE_SCREEN?"TECH · fase":"Impacto"):target==null?"Sin impacto":"Impacto bloqueado")+" · energía "+l.combat.stamina(id,now)+(w.melee()?"":" · "+CombatArsenal.magazine(stack,w)+"/"+w.capacity));
    }
    static boolean smartHardware(ServerPlayer p){
        var profile=CyberwareRuntime.profile(p);return RpgNeuralInterface.installed(profile)&&profile.installed().containsKey(Cyberware.Slot.HANDS);
    }
    static boolean clear(ServerLevel l,LivingEntity p,Vec3 from,Vec3 to){return l.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;}
    static LivingEntity aimedEntity(ServerPlayer p,double range){var from=p.getEyePosition();var to=from.add(p.getLookAngle().scale(range));var hit=p.serverLevel().clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));return first(p.serverLevel(),p,from,hit.getType()==HitResult.Type.MISS?to:hit.getLocation());}
    static LivingEntity first(ServerLevel l,LivingEntity source,Vec3 a,Vec3 b){
        LivingEntity best=null;double distance=Double.POSITIVE_INFINITY;
        for(var e:l.getEntitiesOfClass(LivingEntity.class,new AABB(a,b).inflate(.5),v->v!=source&&v.isAlive()&&!v.isSpectator())){
            var clip=e.getBoundingBox().clip(a,b);if(clip.isEmpty()&&!e.getBoundingBox().contains(a))continue;
            double n=e.getBoundingBox().contains(a)?0:a.distanceToSqr(clip.orElse(a));if(n<distance){best=e;distance=n;}
        }return best;
    }
    static void reload(ServerPlayer p){
        var w=held(p);if(w==null||w.melee()||!eligible(p)||!permitted(p,w))return;
        var l=WorkshopLedger.get(p.serverLevel());long now=l.activeTicks();var id=p.getUUID();var stack=p.getMainHandItem();
        if(pending.containsKey(p)||!l.combat.ready(id,now)||CombatArsenal.magazine(stack,w)>=w.capacity||InventoryOps.count(p.getInventory(),36,CombatArsenal.ammo(w))==0){message(p,"Recarga no disponible");return;}
        int duration=DistrictTalentRuntime.recoveryPerks(p).contains(Talent.QUICK_RELOAD)?Math.max(12,w.reload-8):w.reload;
        if(!l.combat.spend(id,now,0,duration))return;l.setDirty();pending.put(p,new Pending(stack,p.serverLevel(),now+duration,now+duration+1,true));CombatNet.visual(p,"reload");message(p,"Recargando · conserva el arma en mano");
    }
    public static void attack(AttackEntityEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        if(MilitechSecurity.blockAttack(p,e.getTarget())){e.setCanceled(true);return;}
        if(held(p)!=null){e.setCanceled(true);fire(p);}
        else if(e.getTarget() instanceof StreetNpc n&&DangerZones.canDefend(p,n)){e.setCanceled(true);DangerZones.strike(p,n,1);}
    }
    public static boolean interactWeapon(ServerPlayer p){if(held(p)==null)return false;if(p.isShiftKeyDown())reload(p);else fire(p);return true;}
    public static void tick(ServerTickEvent.Post e){
        for(var p:e.getServer().getPlayerList().getPlayers()){
            DangerZones.enforce(p);DistrictInventory.reconcile(p);if(e.getServer().getTickCount()%20==0)DistrictInventory.update(p);DistrictTechnology.tick(p);
            if(e.getServer().getTickCount()%5==0)CombatNet.update(p);
            var action=pending.get(p);if(action==null)continue;
            if(!eligible(p)||!action.reload()&&!authorized(p,WorkshopLedger.get(p.serverLevel()))||p.serverLevel()!=action.level()||p.getMainHandItem()!=action.stack()||held(p)==null||!permitted(p,held(p))){if(action.reload()&&p.getMainHandItem()==action.stack())CombatNet.visual(p,"cancel_reload");pending.remove(p);continue;}
            long now=WorkshopLedger.get(p.serverLevel()).activeTicks();
            if(action.reload()&&now>=action.ready()){
                pending.remove(p);int n=CombatArsenal.reload(p.getInventory(),36,action.stack(),held(p));if(n==0)CombatNet.visual(p,"cancel_reload");message(p,"Recarga: "+n+" unidades");
            }else if(!action.reload()&&now==action.ready())message(p,"Pulso listo");
            else if(now>action.expires())pending.remove(p);
        }
    }
    static CombatNet.View view(ServerPlayer p){
        if(!eligible(p))return CombatNet.View.offline();
        var l=WorkshopLedger.get(p.serverLevel());var id=p.getUUID();long now=l.activeTicks();var c=l.combat.contract(id,now);var w=held(p);var a=pending.get(p);
        String state=a==null?(w!=null&&w.neuralLink()?DistrictTechnology.status(p):""):a.reload()?"RECARGA":now<a.ready()?"CARGANDO":dev.cyberspace.core.TechnologyRules.synchronizedPulse(now,a.ready(),DistrictTalentRuntime.active(p).contains(Talent.BOLT_CONTROL))?"TECH · SINCRONIZA":"PULSO LISTO";
        return new CombatNet.View(w!=null||c!=null,w==null?"":w.label+" · "+w.technology()+" T"+WeaponQuality.tier(p.getMainHandItem(),w),w==null?0:CombatArsenal.magazine(p.getMainHandItem(),w),w==null?0:w.capacity,l.combat.stamina(id,now),c==null?"":label(c.sponsor()),c==null?"":c.target(),c==null?0:Math.max(0,(c.expires()-now+19)/20),state,firingArea(p));
    }
    public static void stopped(ServerStoppedEvent e){pending.clear();DistrictTechnology.clear();CombatNet.clear();}
    static void message(ServerPlayer p,String text){p.displayClientMessage(Component.literal(text),true);}
    private static int say(ServerPlayer p,String text,boolean ok){p.sendSystemMessage(Component.literal(text));return ok?1:0;}
    private static boolean fixer(ServerPlayer p,WorkshopLedger l){
        if(!WorkerCycle.serviceOpen(p.serverLevel(),l,WorkerNpc.Role.MARA))return false;
        var mara=WorkerCycle.unique(WorkerCycle.inhabitants(p.serverLevel(),l)).get(WorkerNpc.Role.MARA);
        return mara!=null&&p.distanceToSqr(mara)<=16&&p.hasLineOfSight(mara);
    }
    static int contract(ServerPlayer p,Rules.Role side){
        if(!eligible(p))return 0;var l=WorkshopLedger.get(p.serverLevel());var id=p.getUUID();
        if(!fixer(p,l)||!DistrictFactions.emergency(p.serverLevel())||!l.canAcceptJob(id,true)||!l.combat.accept(id,side,l.activeTicks()))return say(p,"Mara: encargo no disponible; consulta durante atención, sin otro encargo y tras descanso.",false);
        l.setDirty();return say(p,"Intervención aceptada: apoya a "+label(side)+". Reduce a una patrulla rival en calle pública. Sin afiliación permanente. /districtcombat",true);
    }
    static int cancel(ServerPlayer p){
        if(!eligible(p))return 0;var l=WorkshopLedger.get(p.serverLevel());
        if(!fixer(p,l)||!l.combat.cancel(p.getUUID(),l.activeTicks()))return 0;
        l.setDirty();return say(p,"Intervención cancelada; sin recompensa.",true);
    }
    static String label(Rules.Role side){return dev.cyberspace.core.DistrictOrganization.combatSide(side).label;}
    private static int status(ServerPlayer p){
        if(!eligible(p))return 0;var l=WorkshopLedger.get(p.serverLevel());var id=p.getUUID();var c=l.combat.contract(id,l.activeTicks());
        say(p,"COMBATE · energía "+l.combat.stamina(id,l.activeTicks())+"/100 · victorias "+l.combat.wins(id)+" · derrotas "+l.combat.losses(id)+" · XP "+l.combat.xp(id),true);
        say(p,"Reputación de intervención: Chatarreros "+l.combat.reputation(id,Rules.Role.A)+" · Quimiobarones "+l.combat.reputation(id,Rules.Role.B),true);
        say(p,c==null?"Sin intervención. Visita a Mara: /districtcombat contract chatarreros|quimiobarones":"Apoyas "+label(c.sponsor())+" · "+(c.expires()-l.activeTicks())/20+" s activos restantes",true);
        for(var f:CombatRules.Family.values())say(p,f.name()+" · intervenciones resueltas "+l.combat.mastery(id,f),true);
        return 1;
    }
    private static int convert(ServerPlayer p,boolean external){
        if(!DistrictTalentRuntime.eligible(p)||!TaczCompatibility.enabled())return 0;
        if(!external&&!TaczCompatibility.lab())return say(p,"La presentación de laboratorio está retirada del juego.",false);
        var l=WorkshopLedger.get(p.serverLevel());
        if(!MechanicService.accessible(p,l)||MechanicService.busy(p.serverLevel())||EquipmentCommission.busy(p.serverLevel())||pending.containsKey(p)||!l.combat.ready(p.getUUID(),l.activeTicks()))return say(p,"Visita el banco de Taro sin acción pendiente.",false);
        var item=CombatArsenal.convert(p.getMainHandItem(),external);
        if(item.isEmpty())return say(p,"No hay conversión disponible para este objeto.",false);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,item);p.getInventory().setChanged();
        return say(p,"Presentación convertida; se conserva el cargador.",true);
    }
    static boolean idleEquipment(ServerPlayer p,WorkshopLedger l){return !pending.containsKey(p)&&!DistrictTechnology.inFlight(p)&&l.combat.ready(p.getUUID(),l.activeTicks());}
    private static int upgrade(ServerPlayer p){
        if(!DistrictTalentRuntime.eligible(p))return 0;var l=WorkshopLedger.get(p.serverLevel());var id=p.getUUID();var w=held(p);
        if(w==null||!permitted(p,w)||!MechanicService.accessible(p,l)||MechanicService.busy(p.serverLevel())||EquipmentCommission.busy(p.serverLevel())||pending.containsKey(p)||!l.combat.ready(id,l.activeTicks()))return say(p,"Requiere equipo disponible y banco de Taro sin acción pendiente.",false);
        if(!l.specialist(id,WorkshopLedger.Profession.MECHANIC))return say(p,"Calibración personal reservada a mecánicos; consulta el servicio de Taro.",false);
        boolean ok=WeaponQuality.upgrade(p.getInventory(),36,p.getMainHandItem(),DistrictTalents.level(l,id),l.profession(id,WorkshopLedger.Profession.MECHANIC).level(),l.combat.blueprint(id,w),l.combat.mastery(id,w.family));
        return say(p,ok?"Calibración completada.":"Comprueba chasis, nivel, rango, familiaridad, plano y materiales.",ok);
    }
    private static int installModule(ServerPlayer p,String key){
        if(!DistrictTalentRuntime.eligible(p))return 0;var l=WorkshopLedger.get(p.serverLevel());
        if(!MechanicService.accessible(p,l)||MechanicService.busy(p.serverLevel())||EquipmentCommission.busy(p.serverLevel())||pending.containsKey(p)||!l.combat.ready(p.getUUID(),l.activeTicks()))return say(p,"Visita el banco de Taro sin acción pendiente.",false);
        var m=WeaponFirmware.Module.parse(key);if(m==null)return 0;
        if(held(p)==null||!permitted(p,held(p)))return say(p,"Equipo no disponible o nivel insuficiente.",false);
        if(!l.specialist(p.getUUID(),WorkshopLedger.Profession.MECHANIC))return say(p,"Montaje personal reservado a mecánicos; consulta el servicio de Taro.",false);
        boolean ok=WeaponFirmware.install(p.getInventory(),36,p.getMainHandItem(),m,l.profession(p.getUUID(),WorkshopLedger.Profession.MECHANIC).level());
        return say(p,ok?"Módulo instalado: "+m.label:"Comprueba materiales, rango, tecnología y ranura libre.",ok);
    }
    private static int fabricate(ServerPlayer p,String key){
        if(!DistrictTalentRuntime.eligible(p))return 0;var l=WorkshopLedger.get(p.serverLevel());
        if(!MechanicService.accessible(p,l)||MechanicService.busy(p.serverLevel())||EquipmentCommission.busy(p.serverLevel()))return say(p,"Requiere banco libre de Taro y atención presencial.",false);
        var w=Weapon.parse(key);boolean success;
        if(w!=null){
            if(!l.specialist(p.getUUID(),WorkshopLedger.Profession.MECHANIC))return say(p,"Fabricación reservada a mecánicos. Puedes contratar el servicio de Taro.",false);
            if(!WeaponProgression.mayFabricate(w,DistrictTalents.level(l,p.getUUID()),l.profession(p.getUUID(),WorkshopLedger.Profession.MECHANIC).level(),l.combat.blueprint(p.getUUID(),w)))return say(p,"Requiere nivel RPG "+WeaponProgression.base(w).level+", mecánica "+Math.max(w.mechanicRank,WeaponProgression.base(w).rank)+" y plano.",false);
            if(!l.combat.blueprint(p.getUUID(),w))return say(p,"Plano reservado: reputación y familiaridad de la organización requeridas.",false);
            var item=CombatArsenal.preferred(w);if(item.isEmpty()||!TaczCompatibility.playable(item,w))return say(p,"Sin recurso externo aprobado para este equipo.",false);
            WeaponQuality.write(item,w,WeaponProgression.base(w).number);
            success=CombatArsenal.craft(p.getInventory(),36,item,1,WeaponProgression.fabricationScrap(w),WeaponProgression.fabricationElectronics(w));
        }else if(key.equals("field_guard")){if(!TaczCompatibility.lab())return say(p,"Dispositivo en espera de recurso externo.",false);if(l.profession(p.getUUID(),WorkshopLedger.Profession.MECHANIC).level()<2)return say(p,"Proyector: mecánica 2 requerida.",false);success=CombatArsenal.craft(p.getInventory(),36,CombatArsenal.FIELD_GUARD.get(),1,6,4);}
        else if(EquipmentSupply.Batch.parse(key)!=null)return EquipmentSupply.produce(p,key);
        else return 0;
        return say(p,success?"Fabricación personal completada.":"Materiales o espacio insuficientes.",success);
    }
    public static void register(RegisterCommandsEvent e){
        e.getDispatcher().register(Commands.literal("districtcombat").executes(c->status(c.getSource().getPlayerOrException()))
            .then(Commands.literal("contract")
                .then(Commands.literal("chatarreros").executes(c->contract(c.getSource().getPlayerOrException(),Rules.Role.A)))
                .then(Commands.literal("quimiobarones").executes(c->contract(c.getSource().getPlayerOrException(),Rules.Role.B))))
            .then(Commands.literal("cancel").executes(c->cancel(c.getSource().getPlayerOrException())))
            .then(Commands.literal("presentation").then(Commands.literal("native").executes(c->convert(c.getSource().getPlayerOrException(),false))).then(Commands.literal("tacz").executes(c->convert(c.getSource().getPlayerOrException(),true))))
            .then(Commands.literal("refit").then(Commands.argument("id",com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c->EquipmentCommission.refit(c.getSource().getPlayerOrException(),com.mojang.brigadier.arguments.StringArgumentType.getString(c,"id")))))
            .then(Commands.literal("inspect").executes(c->EquipmentInspection.inspect(c.getSource().getPlayerOrException())))
            .then(Commands.literal("readiness").requires(source->source.hasPermission(2)).executes(c->EquipmentInspection.readiness(c.getSource())))
            .then(Commands.literal("workshop").executes(c->EquipmentNet.open(c.getSource().getPlayerOrException())?1:0))
            .then(Commands.literal("commission").executes(c->EquipmentCommission.status(c.getSource().getPlayerOrException()))
                .then(Commands.literal("cancel").executes(c->EquipmentCommission.cancel(c.getSource().getPlayerOrException())))
                .then(Commands.argument("id",com.mojang.brigadier.arguments.StringArgumentType.word())
                    .suggests((c,b)->{for(var w:Weapon.values())if(w.sponsor()==null&&WeaponProgression.base(w).number<=3&&EquipmentCommission.available(w))b.suggest(w.id);return b.buildFuture();})
                    .executes(c->EquipmentCommission.start(c.getSource().getPlayerOrException(),Weapon.parse(com.mojang.brigadier.arguments.StringArgumentType.getString(c,"id"))))))
            .then(Commands.literal("upgrade").executes(c->upgrade(c.getSource().getPlayerOrException())))
            .then(Commands.literal("module").then(Commands.argument("id",com.mojang.brigadier.arguments.StringArgumentType.word())
                .suggests((ctx,b)->{for(var m:WeaponFirmware.Module.values())b.suggest(m.id);return b.buildFuture();})
                .executes(ctx->installModule(ctx.getSource().getPlayerOrException(),com.mojang.brigadier.arguments.StringArgumentType.getString(ctx,"id")))))
            .then(Commands.literal("catalog").executes(c->{
                var p=c.getSource().getPlayerOrException();
                for(var w:Weapon.values())say(p,w.id+" · "+w.label+" · "+w.technology()+" / "+w.family+" · T"+WeaponProgression.base(w).number+" · nivel "+WeaponProgression.base(w).level+" · "+(TaczCompatibility.selectedId(w)==null?"SIN RECURSO":"recurso candidato")+" · "+WeaponProgression.fabricationScrap(w)+" CH / "+WeaponProgression.fabricationElectronics(w)+" EL · mecánica "+Math.max(w.mechanicRank,WeaponProgression.base(w).rank)+(w.sponsor()==null?"":" · plano "+label(w.sponsor())),true);
                for(var w:Weapon.values())if(w.sponsor()==null&&WeaponProgression.base(w).number<=3&&EquipmentCommission.available(w))say(p,"Servicio Taro: "+w.id+" · "+WeaponProgression.commissionFee(w)+" cr + materiales · "+(WeaponProgression.base(w).number-1)*3+" trabajos completados · /districtcombat commission "+w.id,true);
                for(var m:WeaponFirmware.Module.values())say(p,"Módulo "+m.id+" · "+m.label+" · "+m.type+" · T"+m.minTier+" · "+m.scrap+" CH / "+m.electronics+" EL · mecánica "+m.rank,true);
                say(p,"kinetic: 2 CH + 1 EL → 6 cargas · cell: 1 CH + 2 EL → 4 celdas · field_guard: recurso externo pendiente",true);return 1;
            }))
            .then(Commands.literal("fabricate").then(Commands.argument("id",com.mojang.brigadier.arguments.StringArgumentType.word())
                .suggests((c,b)->{for(var w:Weapon.values())b.suggest(w.id);for(var batch:EquipmentSupply.Batch.values())b.suggest(batch.id);b.suggest("field_guard");return b.buildFuture();})
                .executes(c->fabricate(c.getSource().getPlayerOrException(),com.mojang.brigadier.arguments.StringArgumentType.getString(c,"id"))))));
    }
}
