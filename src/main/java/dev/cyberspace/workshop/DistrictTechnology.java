package dev.cyberspace.workshop;

import dev.cyberspace.core.CombatRules.Weapon;
import dev.cyberspace.core.CombatRules.Technology;
import dev.cyberspace.core.TechnologyRules;
import dev.cyberspace.core.TechnologyRules.Route;
import dev.cyberspace.game.StreetNpc;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import java.util.WeakHashMap;
import static dev.cyberspace.workshop.DistrictTalents.Talent;

/** Server-owned game-only lock and pulse routing. Ordinary walls and protected spaces always block. */
final class DistrictTechnology {
    private DistrictTechnology(){}
    record Impact(StreetNpc target,Route route,BlockPos panel,Vec3 anchor){}
    private record Lock(ItemStack stack,ServerLevel level,LivingEntity target,long since,long seen){}
    private record Guided(ServerLevel level,LivingEntity target,Vec3 origin,long due,long contractExpiry,float damage,Weapon weapon){}
    private static final WeakHashMap<ServerPlayer,Lock> locks=new WeakHashMap<>();
    private static final WeakHashMap<ServerPlayer,Guided> flights=new WeakHashMap<>();
    static boolean publicPath(Vec3 a,Vec3 b){
        int samples=Math.max(1,(int)Math.ceil(a.distanceTo(b)*4));
        if(samples>160)return false;
        for(int i=0;i<=samples;i++)if(!DistrictFactions.publicSpace(a.lerp(b,i/(double)samples)))return false;
        return true;
    }
    static Route panelMode(BlockState state){
        if(state.is(Blocks.AMETHYST_BLOCK))return Route.REFLECTOR;
        if(state.is(Blocks.CYAN_STAINED_GLASS))return Route.PHASE_SCREEN;
        return Route.DIRECT;
    }
    static boolean clearTo(ServerLevel level,LivingEntity source,Vec3 from,StreetNpc target){
        Vec3 end=target.getBoundingBox().getCenter();
        return publicPath(from,end)&&DistrictCombat.clear(level,source,from,end)&&DistrictCombat.first(level,source,from,end)==target;
    }
    static boolean validDirect(ServerPlayer p,StreetNpc n){
        return n!=null&&DistrictFactions.canIntervene(p,n)&&clearTo(p.serverLevel(),p,p.getEyePosition(),n);
    }
    private static LivingEntity acquiredCandidate(ServerPlayer p,Weapon w){
        var eye=p.getEyePosition();var direction=p.getLookAngle();LivingEntity best=null;double score=.985;
        // Game target acquisition, not an external aim-assistance input. Server chooses eligible NPC only.
        for(var n:p.serverLevel().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(w.range),v->v.isAlive()&&(v instanceof StreetNpc||v instanceof SewerRat||v instanceof SewerBat))){
            var delta=n.getBoundingBox().getCenter().subtract(eye);
            if(delta.lengthSqr()>w.range*w.range||delta.lengthSqr()<.01||!validTarget(p,n))continue;
            double alignment=delta.normalize().dot(direction);
            if(alignment>score){best=n;score=alignment;}
        }return best;
    }
    static void tick(ServerPlayer p){
        var w=DistrictCombat.held(p);
        if(w==null||!w.neuralLink()||!DistrictCombat.firingArea(p)||!DistrictCombat.permitted(p,w)||!DistrictCombat.smartHardware(p)||!DistrictTalentRuntime.recoveryPerks(p).contains(Talent.SMART_LINK)){
            locks.remove(p);
        }else{
            var l=WorkshopLedger.get(p.serverLevel());long now=l.activeTicks();var stack=p.getMainHandItem();
            var old=locks.get(p);if(old!=null&&(old.stack()!=stack||old.level()!=p.serverLevel())){locks.remove(p);old=null;}
            var target=acquiredCandidate(p,w);
            if(target!=null){
                locks.put(p,new Lock(stack,p.serverLevel(),target,old!=null&&old.target()==target?old.since():now,now));
            }else if(old==null||!TechnologyRules.locked(now,old.since(),old.seen(),DistrictTalentRuntime.recoveryPerks(p).contains(Talent.SMART_ACQUISITION))||!validTarget(p,old.target())||p.distanceTo(old.target())>w.range)locks.remove(p);
        }
        var shot=flights.get(p);if(shot==null)return;
        if(p.serverLevel()!=shot.level()){flights.remove(p);return;}
        var l=WorkshopLedger.get(shot.level());long now=l.activeTicks();
        var contract=l.combat.contract(p.getUUID(),now);
        boolean hunt=expeditionTarget(shot.target());
        if(p.serverLevel()!=shot.level()||(hunt?!DistrictCombat.hunting(p):contract==null||contract.expires()!=shot.contractExpiry()||!DistrictCombat.inStreet(p))||!validTarget(p,shot.target())||shot.origin().distanceTo(shot.target().getBoundingBox().getCenter())>shot.weapon().range||!clearTarget(shot.level(),p,shot.origin(),shot.target())){
            flights.remove(p);DistrictCombat.message(p,"SMART · señal perdida");return;
        }
        if(now>=shot.due()){
            flights.remove(p);
            var n=shot.target();boolean hit=n instanceof SewerRat rat?rat.huntHit(p,shot.damage()):n instanceof SewerBat bat?bat.huntHit(p,shot.damage()):n instanceof StreetNpc street&&(DangerZones.zoneIdentity(street.districtIdentity())?DangerZones.strike(p,street,shot.damage()):DistrictFactions.playerHit(p,street,shot.damage(),shot.weapon().family,false));
            DistrictCombat.message(p,hit?"SMART · impacto confirmado":"SMART · señal interrumpida");
            var at=n.getBoundingBox().getCenter();shot.level().sendParticles(ParticleTypes.ELECTRIC_SPARK,at.x,at.y,at.z,5,.1,.1,.1,.02);
        }else{
            // Purely visual fictional guided pulse. No second damage entity or world mutation.
            var at=shot.origin().lerp(shot.target().getBoundingBox().getCenter(),1-Math.max(0,shot.due()-now)/(double)TechnologyRules.GUIDED_DELAY);
            shot.level().sendParticles(ParticleTypes.END_ROD,at.x,at.y,at.z,1,0,0,0,0);
        }
    }
    static LivingEntity lockedTarget(ServerPlayer p,boolean trained){
        var lock=locks.get(p);if(lock==null||lock.stack()!=p.getMainHandItem()||lock.level()!=p.serverLevel())return null;
        long now=WorkshopLedger.get(p.serverLevel()).activeTicks();var w=DistrictCombat.held(p);
        return w!=null&&p.distanceTo(lock.target())<=w.range&&TechnologyRules.locked(now,lock.since(),lock.seen(),trained)&&validTarget(p,lock.target())?lock.target():null;
    }
    static String status(ServerPlayer p){
        if(flights.containsKey(p))return "SMART · EN TRÁNSITO";
        var lock=locks.get(p);if(lock==null)return "SMART · SIN ENLACE";
        return lockedTarget(p,DistrictTalentRuntime.recoveryPerks(p).contains(Talent.SMART_ACQUISITION))!=null?"SMART · FIJADO":"SMART · ADQUIRIENDO";
    }
    static boolean inFlight(ServerPlayer p){return flights.containsKey(p);}
    static void launch(ServerPlayer p,LivingEntity target,Weapon weapon,float damage){
        var l=WorkshopLedger.get(p.serverLevel());long now=l.activeTicks();var c=l.combat.contract(p.getUUID(),now);
        if(target==null||flights.containsKey(p)||!validTarget(p,target)||!expeditionTarget(target)&&c==null)return;
        flights.put(p,new Guided(p.serverLevel(),target,p.getEyePosition(),now+TechnologyRules.GUIDED_DELAY,expeditionTarget(target)?-1:c.expires(),damage,weapon));
    }
    private static boolean expeditionTarget(LivingEntity n){return n instanceof SewerRat||n instanceof SewerBat||n instanceof StreetNpc s&&DangerZones.zoneIdentity(s.districtIdentity());}
    static boolean huntPath(Vec3 a,Vec3 b){
        int samples=Math.max(1,(int)Math.ceil(a.distanceTo(b)*4));
        if(samples>160)return false;
        var zone=DangerZones.zone(a);
        for(int i=0;i<=samples;i++){var p=a.lerp(b,i/(double)samples);if(zone==null?!SewerZone.contains(p):DangerZones.zone(p)!=zone)return false;}
        return true;
    }
    static boolean clearTarget(ServerLevel l,LivingEntity source,Vec3 from,LivingEntity target){
        if(target instanceof StreetNpc n&&!DangerZones.zoneIdentity(n.districtIdentity()))return clearTo(l,source,from,n);
        Vec3 end=target.getBoundingBox().getCenter();
        return expeditionTarget(target)&&huntPath(from,end)&&DistrictCombat.clear(l,source,from,end)&&DistrictCombat.first(l,source,from,end)==target;
    }
    static boolean validTarget(ServerPlayer p,LivingEntity target){
        if(target instanceof SewerRat rat)return rat.canHunt(p)&&clearTarget(p.serverLevel(),p,p.getEyePosition(),rat);
        if(target instanceof SewerBat bat)return bat.canHunt(p)&&clearTarget(p.serverLevel(),p,p.getEyePosition(),bat);
        return target instanceof StreetNpc n&&(DangerZones.zoneIdentity(n.districtIdentity())?DangerZones.canDefend(p,n)&&clearTarget(p.serverLevel(),p,p.getEyePosition(),n):validDirect(p,n));
    }
    static LivingEntity huntTarget(ServerPlayer p,Weapon w){
        var l=p.serverLevel();var eye=p.getEyePosition();var end=eye.add(p.getLookAngle().scale(w.range));
        var block=l.clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        var stop=block.getType()==HitResult.Type.MISS?end:block.getLocation();
        var first=DistrictCombat.first(l,p,eye,stop);
        return first!=null&&expeditionTarget(first)&&validTarget(p,first)?first:null;
    }
    static Impact directOrPanel(ServerPlayer p,Weapon w,boolean allowReflect,boolean charged){
        var level=p.serverLevel();var eye=p.getEyePosition();var end=eye.add(p.getLookAngle().scale(w.range));
        var block=level.clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        var stop=block.getType()==HitResult.Type.MISS?end:block.getLocation();
        var first=DistrictCombat.first(level,p,eye,stop);
        if(first instanceof StreetNpc n)return publicPath(eye,n.getBoundingBox().getCenter())?new Impact(n,Route.DIRECT,null,null):null;
        if(first!=null||block.getType()==HitResult.Type.MISS||!publicPath(eye,stop))return null;
        Route mode=panelMode(level.getBlockState(block.getBlockPos()));
        if(mode==Route.REFLECTOR&&(!allowReflect||w.technology()!=Technology.POWER)||mode==Route.PHASE_SCREEN&&(!charged||w.technology()!=Technology.TECH)||mode==Route.DIRECT)return null;
        var l=WorkshopLedger.get(level);var c=l.combat.contract(p.getUUID(),l.activeTicks());
        // A marked surface routes only to the already reserved opponent. No discovery of concealed targets.
        if(c==null||c.target().isEmpty()||!DistrictFactions.publicSpace(Vec3.atCenterOf(block.getBlockPos())))return null;
        var side=Vec3.atLowerCornerOf(block.getDirection().getNormal()).scale(mode==Route.REFLECTOR?.52:-.52);
        var anchor=Vec3.atCenterOf(block.getBlockPos()).add(side);
        for(var n:level.getEntitiesOfClass(StreetNpc.class,p.getBoundingBox().inflate(w.range),v->v.isAlive()&&c.target().equals(v.districtIdentity()))){
            if(p.distanceTo(n)>w.range||eye.distanceTo(stop)+anchor.distanceTo(n.getBoundingBox().getCenter())>w.range||!DistrictFactions.canIntervene(p,n)||!clearTo(level,p,anchor,n))continue;
            // Both segments must remain in public space; the only crossed block is the designated game panel.
            if(!publicPath(stop,anchor))continue;
            return new Impact(n,mode,block.getBlockPos(),anchor);
        }
        return null;
    }
    static boolean validImpact(ServerPlayer p,Impact impact){
        if(impact==null||!DistrictFactions.canIntervene(p,impact.target()))return false;
        if(impact.route()==Route.DIRECT)return validDirect(p,impact.target());
        var w=DistrictCombat.held(p);if(w==null)return false;
        var recomputed=directOrPanel(p,w,impact.route()==Route.REFLECTOR,impact.route()==Route.PHASE_SCREEN);
        if(!impact.equals(recomputed))return false;
        var level=p.serverLevel();return impact.panel()!=null&&impact.anchor()!=null&&level.hasChunkAt(impact.panel())
            &&panelMode(level.getBlockState(impact.panel()))==impact.route()&&DistrictFactions.publicSpace(Vec3.atCenterOf(impact.panel()))
            &&clearTo(level,p,impact.anchor(),impact.target());
    }
    static void clear(){locks.clear();flights.clear();}
}
