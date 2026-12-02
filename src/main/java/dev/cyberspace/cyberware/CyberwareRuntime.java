package dev.cyberspace.cyberware;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Opt-in operator fixture. Regular players can inspect and activate an already installed part.
 * No items, credits or clinical transaction are granted by this experiment.
 */
public final class CyberwareRuntime {
    private CyberwareRuntime(){}
    public static void register(RegisterCommandsEvent event){
        var root=event.getDispatcher().register(Commands.literal("cyberware")
            .then(Commands.literal("status").executes(c->status(c.getSource())))
            .then(Commands.literal("catalog").executes(c->catalog(c.getSource())))
            .then(Commands.literal("open").executes(c->{CyberwareNet.open(c.getSource().getPlayerOrException());return 1;}))
            .then(Commands.literal("activate").executes(c->activate(c.getSource(),null))
                .then(Commands.argument("part",StringArgumentType.word()).executes(c->activate(c.getSource(),StringArgumentType.getString(c,"part")))))
            .then(Commands.literal("clinic").executes(c->dev.cyberspace.workshop.ClinicService.status(c.getSource().getPlayerOrException())))
            .then(Commands.literal("clinic_bind").requires(s->s.hasPermission(2))
                .then(Commands.argument("position",net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos()).executes(c->dev.cyberspace.workshop.ClinicService.bind(c.getSource().getPlayerOrException(),net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(c,"position")))))
            .then(Commands.literal("clinic_fabricate").requires(s->s.hasPermission(2))
                .then(Commands.argument("part",StringArgumentType.word()).executes(c->dev.cyberspace.workshop.ClinicService.fabricate(c.getSource().getPlayerOrException(),StringArgumentType.getString(c,"part")))))
            .then(Commands.literal("clinic_install")
                .then(Commands.argument("part",StringArgumentType.word()).then(Commands.argument("revision",com.mojang.brigadier.arguments.LongArgumentType.longArg(0))
                    .executes(c->dev.cyberspace.workshop.ClinicService.operate(c.getSource().getPlayerOrException(),StringArgumentType.getString(c,"part"),null,com.mojang.brigadier.arguments.LongArgumentType.getLong(c,"revision"))))))
            .then(Commands.literal("clinic_remove")
                .then(Commands.argument("slot",StringArgumentType.word()).then(Commands.argument("revision",com.mojang.brigadier.arguments.LongArgumentType.longArg(0))
                    .executes(c->{try{return dev.cyberspace.workshop.ClinicService.operate(c.getSource().getPlayerOrException(),null,Cyberware.Slot.valueOf(StringArgumentType.getString(c,"slot")),com.mojang.brigadier.arguments.LongArgumentType.getLong(c,"revision"));}catch(IllegalArgumentException ex){return fail(c.getSource(),"Unknown slot");}}))))
            .then(Commands.literal("test_install").requires(s->s.hasPermission(2))
                .then(Commands.argument("part",StringArgumentType.word()).suggests((c,b)->{Cyberware.CATALOG.forEach(p->b.suggest(p.id()));return b.buildFuture();})
                    .executes(c->change(c.getSource(),StringArgumentType.getString(c,"part"),true))))
            .then(Commands.literal("test_remove").requires(s->s.hasPermission(2))
                .then(Commands.argument("slot",StringArgumentType.word()).suggests((c,b)->{for(var slot:Cyberware.Slot.values())b.suggest(slot.name());return b.buildFuture();})
                    .executes(c->change(c.getSource(),StringArgumentType.getString(c,"slot"),false)))));
    }
    private static int catalog(CommandSourceStack s){
        for(var part:Cyberware.CATALOG)s.sendSuccess(()->Component.literal(part.id()+" · "+part.label()+" / "+part.maker().label+" | "+part.slot()+" | capacidad "+part.capacity()+" | precio provisional "+part.price()),false);
        return 1;
    }
    private static int status(CommandSourceStack s)throws com.mojang.brigadier.exceptions.CommandSyntaxException{
        var p=s.getPlayerOrException();var profile=profile(p);
        s.sendSuccess(()->Component.literal("Cyberware experimental: "+profile.used()+"/"+Cyberware.CAPACITY+" · "+profile.installed()+" · revisión "+profile.revision()),false);
        s.sendSuccess(()->Component.literal("Trabajo +"+Math.round(profile.stat(Cyberware.Stat.WORK_SPEED)*100)+"% | movimiento +"+Math.round(profile.stat(Cyberware.Stat.MOVE_SPEED)*100)+"% | armadura +"+profile.stat(Cyberware.Stat.ARMOR)+" | óptica: "+profile.has(Cyberware.Ability.LOW_LIGHT)),false);
        return 1;
    }
    private static int change(CommandSourceStack s,String value,boolean install)throws com.mojang.brigadier.exceptions.CommandSyntaxException{
        var p=s.getPlayerOrException();if(!p.isAlive()||p.isSpectator())return fail(s,"Invalid player");
        var old=profile(p);Cyberware.Change change;
        try{change=install?old.install(value):old.remove(Cyberware.Slot.valueOf(value));}
        catch(IllegalArgumentException ex){return fail(s,"Unknown slot");}
        if(change.result()!=Cyberware.Result.OK)return fail(s,change.result().name());
        dev.cyberspace.workshop.ClinicService.put(p.serverLevel(),p.getUUID(),change.profile());refresh(p);return status(s);
    }
    public static Cyberware.Profile profile(ServerPlayer p){return dev.cyberspace.workshop.ClinicService.profile(p.serverLevel(),p.getUUID(),CyberwareStore.get(p.serverLevel()).profile(p.getUUID()));}
    public static void refresh(ServerPlayer p){apply(p,profile(p));CyberwareNet.publishAppearance(p);CyberwareNet.refresh(p);}
    private static int activate(CommandSourceStack s,String id)throws com.mojang.brigadier.exceptions.CommandSyntaxException{
        return activatePart(s.getPlayerOrException(),id)?1:0;
    }
    public static boolean activateInstalledAbility(ServerPlayer p,Cyberware.Ability ability){
        var id=profile(p).installed().values().stream().sorted().filter(key->Cyberware.find(key).orElseThrow().ability()==ability).findFirst().orElse(null);
        return id!=null&&activatePart(p,id);
    }
    static boolean activatePart(ServerPlayer p,String id){
        if(!p.isAlive()||p.isSpectator())return false;
        var profile=profile(p);
        long now=p.serverLevel().getServer().overworld().getGameTime();
        String chosen=id;
        if(chosen==null)chosen=profile.installed().values().stream().sorted().filter(k->Cyberware.find(k).orElseThrow().ability()!=Cyberware.Ability.NONE).findFirst().orElse("");
        var change=profile.activate(chosen,now);
        if(change.result()!=Cyberware.Result.OK){p.displayClientMessage(Component.literal("Cyberware: "+change.result()),true);return false;}
        var part=Cyberware.find(chosen).orElseThrow();
        int duration=dev.cyberspace.workshop.DistrictTalentRuntime.duration(p,part.pulse().duration(),part.ability());
        boolean success=switch(part.ability()){
            case LOW_LIGHT -> p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,duration,0,false,false));
            case RUSH -> p.getFoodData().getFoodLevel()>6&&p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,duration,1,false,true));
            case BRACE -> p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,duration,0,false,true));
            case STABILIZE -> p.getHealth()<p.getMaxHealth()/2&&p.getFoodData().getFoodLevel()>6&&p.addEffect(new MobEffectInstance(MobEffects.REGENERATION,duration,0,false,true));
            case SALVAGE_SCAN -> {dev.cyberspace.workshop.RecoveryWork.scan(p,dev.cyberspace.workshop.DistrictTalentRuntime.scanRange(p,profile.scanRange()));yield true;}
            case WORK_BURST -> dev.cyberspace.workshop.RecoveryWork.accelerate(p);
            case FIELD_PATCH -> patch(p);
            case DIAGNOSTIC -> diagnose(p,dev.cyberspace.workshop.DistrictTalentRuntime.scanRange(p,profile.scanRange()));
            case KICKSTART -> kickstart(p);
            case NONE -> false;
        };
        if(!success){p.displayClientMessage(Component.literal("Condiciones de activación no satisfechas."),true);return false;}
        if(part.pulse().exhaustion()>0)p.causeFoodExhaustion(part.pulse().exhaustion());
        int cooldown=dev.cyberspace.workshop.DistrictTalentRuntime.cooldown(p,profile.cooldown(part),part.ability());
        var activated=new Cyberware.Profile(change.profile().installed(),Math.addExact(now,cooldown),change.profile().revision());
        dev.cyberspace.workshop.ClinicService.put(p.serverLevel(),p.getUUID(),activated);
        p.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,p.getX(),p.getY()+1,p.getZ(),8,.25,.35,.25,.03);
        p.displayClientMessage(Component.literal(part.label()+" · "+part.ability()+" · recarga "+cooldown/20.0+" s"),true);
        return true;
    }
    /** Repair consumes one real kit; first damaged equipped armor only, no creation. */
    public static boolean fieldPatch(ServerPlayer p){return patch(p);}
    static boolean patch(net.minecraft.world.entity.player.Player p){
        var inventory=p.getInventory();int kit=-1;
        for(int i=0;i<36;i++)if(inventory.getItem(i).is(dev.cyberspace.workshop.WorkshopContent.REPAIR_KIT.get())){kit=i;break;}
        if(kit<0)return false;
        for(var slot:java.util.List.of(net.minecraft.world.entity.EquipmentSlot.CHEST,net.minecraft.world.entity.EquipmentSlot.LEGS,net.minecraft.world.entity.EquipmentSlot.HEAD,net.minecraft.world.entity.EquipmentSlot.FEET)){
            var item=p.getItemBySlot(slot);
            if(item.isDamageableItem()&&item.getDamageValue()>0){
                inventory.getItem(kit).shrink(1);item.setDamageValue(Math.max(0,item.getDamageValue()-(p instanceof ServerPlayer server?dev.cyberspace.workshop.DistrictTalentRuntime.repairAmount(server,item.getMaxDamage()):Math.max(1,item.getMaxDamage()/5))));return true;
            }
        }
        return false;
    }
    private static boolean diagnose(ServerPlayer p,double range){
        var list=p.serverLevel().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(range),e->e!=p&&e.isAlive()&&(e instanceof dev.cyberspace.game.StreetNpc||e instanceof dev.cyberspace.workshop.WorkerNpc)&&p.distanceToSqr(e)<=range*range&&p.hasLineOfSight(e));
        list.sort(java.util.Comparator.comparingDouble(p::distanceToSqr));
        int shown=0;
        for(var e:list){if(shown++>=6)break;int pct=Math.round(100*e.getHealth()/e.getMaxHealth());p.sendSystemMessage(Component.literal("TRIAJE · "+e.getName().getString()+" · "+pct+"% salud · "+e.blockPosition().toShortString()));}
        if(list.isEmpty())p.sendSystemMessage(Component.literal("TRIAJE · ningún habitante visible."));
        return true;
    }
    static boolean kickstart(net.minecraft.world.entity.player.Player p){
        if(!p.onGround()||p.isPassenger()||p.isInWater()||p.isInLava()||p.getFoodData().getFoodLevel()<=6)return false;
        p.setDeltaMovement(p.getDeltaMovement().x,Math.max(.55,p.getDeltaMovement().y),p.getDeltaMovement().z);p.hurtMarked=true;return true;
    }
    private static int fail(CommandSourceStack s,String msg){s.sendFailure(Component.literal(msg));return 0;}
    /** Transient stable IDs: no stacking on reconnect or respawn; no global time changes. */
    public static void apply(LivingEntity entity,Cyberware.Profile profile){
        // Remove legacy mining modifier; extraction speed is now a domain stat.
        modifier(entity,Attributes.BLOCK_BREAK_SPEED,"work_speed",0,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        modifier(entity,Attributes.MOVEMENT_SPEED,"move_speed",profile.stat(Cyberware.Stat.MOVE_SPEED),AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        modifier(entity,Attributes.ARMOR,"armor",profile.stat(Cyberware.Stat.ARMOR),AttributeModifier.Operation.ADD_VALUE);
        modifier(entity,Attributes.SAFE_FALL_DISTANCE,"safe_fall",profile.stat(Cyberware.Stat.SAFE_FALL),AttributeModifier.Operation.ADD_VALUE);
        modifier(entity,Attributes.KNOCKBACK_RESISTANCE,"knockback",Math.min(.6,profile.stat(Cyberware.Stat.KNOCKBACK)),AttributeModifier.Operation.ADD_VALUE);
        modifier(entity,Attributes.JUMP_STRENGTH,"jump",Math.min(.25,profile.stat(Cyberware.Stat.JUMP)),AttributeModifier.Operation.ADD_VALUE);
        modifier(entity,Attributes.ATTACK_SPEED,"attack_speed",Math.min(.35,profile.stat(Cyberware.Stat.ATTACK_SPEED)),AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        modifier(entity,Attributes.FALL_DAMAGE_MULTIPLIER,"fall_reduction",-Math.min(.4,profile.stat(Cyberware.Stat.FALL_REDUCTION)),AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }
    private static void modifier(LivingEntity entity,Holder<Attribute> attribute,String name,double value,AttributeModifier.Operation operation){
        var instance=entity.getAttribute(attribute);if(instance==null)return;
        var id=ResourceLocation.fromNamespaceAndPath("cyberspace","cyberware/"+name);
        var previous=instance.getModifier(id);
        if(value==0){if(previous!=null)instance.removeModifier(id);return;}
        if(previous==null||previous.amount()!=value||previous.operation()!=operation)instance.addOrUpdateTransientModifier(new AttributeModifier(id,value,operation));
    }
    public static void tick(ServerTickEvent.Post e){
        var server=e.getServer();if(server.getTickCount()%20!=0||server.getPlayerList().getPlayers().isEmpty())return;
        for(ServerPlayer p:server.getPlayerList().getPlayers())apply(p,profile(p));
    }
}
