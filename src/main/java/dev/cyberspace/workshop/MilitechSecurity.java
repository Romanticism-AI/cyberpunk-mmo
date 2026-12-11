package dev.cyberspace.workshop;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import dev.cyberspace.game.StreetNpc;

/** Local private security. Incidents never authorize player damage or replace faction contracts. */
public final class MilitechSecurity {
    static final int WINDOW=1200, NOTICE=100, ALERT=2400;
    record Incident(int count,long last,long until){}
    private final Map<UUID,Incident> incidents=new HashMap<>();
    // Two existing patrols plus four bounded slots. New endpoints must pass
    // loaded-chunk and walkability checks; no forced chunks or map construction.
    static final int CORE_POSTS=6,LEGACY_POSTS=10;
    static final List<BlockPos> POSTS=List.of(new BlockPos(32,65,92),new BlockPos(63,65,92),
        new BlockPos(48,65,93),new BlockPos(15,65,93),new BlockPos(80,65,93),new BlockPos(63,65,105),new BlockPos(48,65,8),new BlockPos(48,65,215),new BlockPos(182,65,144),new BlockPos(-49,65,96),
        MetroDistrict.p(48,-248),MetroDistrict.p(48,503),MetroDistrict.p(-440,96),MetroDistrict.p(567,144),
        MetroDistrict.p(-300,352),MetroDistrict.p(480,32),MetroDistrict.p(-352,96),MetroDistrict.p(527,29));
    static final List<BlockPos> ENDS=List.of(new BlockPos(32,65,100),new BlockPos(63,65,100),
        new BlockPos(48,65,99),new BlockPos(15,65,99),new BlockPos(80,65,99),new BlockPos(63,65,113),new BlockPos(48,65,12),new BlockPos(48,65,211),new BlockPos(178,65,144),new BlockPos(-45,65,96),
        MetroDistrict.p(48,-240),MetroDistrict.p(48,495),MetroDistrict.p(-432,96),MetroDistrict.p(559,144),
        MetroDistrict.p(-292,352),MetroDistrict.p(480,24),MetroDistrict.p(-352,88),MetroDistrict.p(535,29));
    private final UUID[] guards=new UUID[POSTS.size()];
    int strikes(UUID id,long now){var x=incidents.get(id);return x==null||now-x.last()>WINDOW?0:x.count();}
    boolean flagged(UUID id,long now){var x=incidents.get(id);return x!=null&&now<x.until();}
    boolean record(UUID id,long now){
        var x=incidents.get(id);if(x!=null&&now-x.last()<NOTICE)return false;
        int count=Math.min(3,strikes(id,now)+1);long until=count>=3?now+ALERT:x==null?0:x.until();
        incidents.put(id,new Incident(count,now,until));return true;
    }
    void recordTheft(UUID id,long now,boolean witnessed){
        if(witnessed){incidents.put(id,new Incident(3,now,now+ALERT));return;}
        record(id,now);
    }
    private static boolean metroPatrol(BlockPos p,int slot){return slot>=LEGACY_POSTS&&(POSTS.get(slot).distManhattan(p)<=16||ENDS.get(slot).distManhattan(p)<=16);}
    static boolean active(ServerLevel l,WorkshopLedger w){return l==l.getServer().overworld()&&w.mapBound()&&UrbanDistrict.signal(l,w);}
    static boolean protectedTarget(Entity target,boolean authorizedFaction){
        return target instanceof WorkerNpc||target instanceof MilitechGuard||target instanceof StreetNpc&&!authorizedFaction;
    }
    static boolean blockAttack(ServerPlayer p,Entity target){
        var l=p.serverLevel();var w=WorkshopLedger.get(l);
        if(target==null||!active(l,w)||!SewerZone.playerArea(w,p.position())||!SewerZone.playerArea(w,target.position())||!protectedTarget(target,target instanceof StreetNpc n&&(DangerZones.canDefend(p,n)||DistrictCombat.held(p)!=null&&DistrictFactions.canIntervene(p,n))))return false;
        if(!p.isCreative()&&!p.isSpectator())warn(p,w);
        return true;
    }
    static void warn(ServerPlayer p,WorkshopLedger w){
        var id=p.getUUID();long now=w.activeTicks();
        if(w.security.record(id,now)){w.factionPenalty(id,FactionAffinity.Faction.MILITECH,4);w.setDirty();p.displayClientMessage(Component.literal(w.security.flagged(id,now)?"MILITECH · infracción reiterada · vigilancia temporal":"MILITECH · objetivo protegido. Ataque bloqueado."),true);}
    }
    // An authored marker or service station must not become an occupied post.
    // Resolve extra patrol anchors to nearby loaded street cells, deterministically.
    private static BlockPos patrolCell(ServerLevel level,BlockPos anchor,int slot){
        if(level.isPositionEntityTicking(anchor)&&DistrictMap.walkable(level,anchor)&&(DistrictFactions.publicSpace(Vec3.atCenterOf(anchor))||slot>=6&&UrbanDistrict.gatePatrol(anchor)||metroPatrol(anchor,slot)))return anchor;
        if(slot<2)return null;
        var stations=DistrictMap.stations();
        for(int radius=1;radius<=2;radius++)for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
            if(Math.max(Math.abs(dx),Math.abs(dz))!=radius)continue;
            var p=anchor.offset(dx,0,dz);
            if(stations.contains(p)||!(DistrictFactions.publicSpace(Vec3.atCenterOf(p))||metroPatrol(p,slot))||!level.isPositionEntityTicking(p)||!DistrictMap.walkable(level,p))continue;
            return p;
        }
        return null;
    }
    void step(ServerLevel l,WorkshopLedger w){
        long now=w.activeTicks();if(now%20!=0||!active(l,w))return;
        if(now%200==0&&incidents.entrySet().removeIf(e->now-e.getValue().last()>WINDOW&&now>=e.getValue().until()))w.setDirty();
        for(int i=0;i<guards.length;i++){
            if(i>=6&&!w.urbanEnabled()||i>=LEGACY_POSTS&&!w.metroEnabled())continue;
            final int slot=i;
            var post=patrolCell(l,POSTS.get(i),i);var end=patrolCell(l,ENDS.get(i),i);if(post==null||end==null||post.equals(end))continue;
            if(guards[i]==null){
                if(!l.getEntitiesOfClass(MilitechGuard.class,new net.minecraft.world.phys.AABB(post).inflate(1)).isEmpty())continue;
                var g=dev.cyberspace.Cyberspace.MILITECH_GUARD.get().create(l);if(g==null)continue;
                g.assign(i);g.moveTo(post.getX()+.5,post.getY(),post.getZ()+.5,0,0);
                if(!l.addFreshEntity(g))continue;guards[i]=g.getUUID();w.setDirty();
            }
            if(!(l.getEntity(guards[i]) instanceof MilitechGuard g)||!g.isAlive())continue;
            var suspect=l.players().stream().filter(p->p.isAlive()&&!p.isSpectator()&&!p.isCreative()&&flagged(p.getUUID(),now)&&(DistrictFactions.publicSpace(p.position())||UrbanDistrict.gatePatrol(g.blockPosition())&&UrbanDistrict.gatePatrol(p.blockPosition())||metroPatrol(g.blockPosition(),slot)&&metroPatrol(p.blockPosition(),slot))&&p.distanceToSqr(g)<18*18).min(Comparator.comparingDouble(p->p.distanceToSqr(g))).orElse(null);
            BlockPos goal=(now+i*67)/400%2==0?post:end;String activity="Patrulla";
            if(suspect!=null){var pos=suspect.blockPosition();if(pos.getY()==65&&DistrictMap.walkable(l,pos)){goal=pos;activity="Vigilancia";}}
            if(suspect==null&&w.metroEnabled())for(var site:MetroCrime.Site.values()){
                var loss=w.metroIncidents.get(site);var seal=w.metroCustody.get(site);
                boolean inspection=loss!=null&&loss.active(now)&&POSTS.get(slot).equals(MetroCustody.guardPost(site,loss.bonded()));
                boolean custody=seal!=null&&w.metroCustody.active(site,seal.bonded(),now)&&POSTS.get(slot).equals(MetroCustody.guardPost(site,seal.bonded()));
                if(!inspection&&!custody)continue;
                boolean bonded=inspection?loss.bonded():seal.bonded();
                var target=MetroCustody.target(site,bonded);
                if(l.isPositionEntityTicking(target)&&DistrictMap.walkable(l,target)){goal=(now/200)%2==0?post:target;activity=inspection?"Inspección local":"Custodia reforzada";}break;
            }
            g.activity(activity);
            if(g.position().distanceToSqr(Vec3.atBottomCenterOf(goal))<1){MetroLocalRoutes.stop(g);continue;}
            if(slot>=LEGACY_POSTS){g.destination=goal;MetroLocalRoutes.go(l,g,goal);continue;}
            if(goal.equals(g.destination)&&!g.getNavigation().isDone())continue;g.destination=goal;
            var path=DistrictRoutes.nextPath(g,goal);if(path!=null&&path.canReach())g.getNavigation().moveTo(path,1.0);else g.getNavigation().stop();
        }
    }
    void pause(ServerLevel l){for(var id:guards)if(id!=null&&l.getEntity(id) instanceof MilitechGuard g)MetroLocalRoutes.stop(g);}
    boolean assigned(UUID id,BlockPos post){int slot=POSTS.indexOf(post);return slot>=0&&id!=null&&id.equals(guards[slot]);}
    boolean owns(UUID id){return id!=null&&Arrays.asList(guards).contains(id);}
    CompoundTag save(){var t=new CompoundTag();for(int i=0;i<guards.length;i++)if(guards[i]!=null)t.putUUID("Guard"+i,guards[i]);var rows=new CompoundTag();incidents.forEach((id,x)->{var q=new CompoundTag();q.putInt("Count",x.count());q.putLong("Last",x.last());q.putLong("Until",x.until());rows.put(id.toString(),q);});t.put("Incidents",rows);return t;}
    void load(CompoundTag t,long now){for(int i=0;i<guards.length;i++)guards[i]=t.hasUUID("Guard"+i)?t.getUUID("Guard"+i):null;var identities=new HashSet<UUID>();for(var id:guards)if(id!=null&&!identities.add(id))throw new IllegalStateException("Duplicate security identity");incidents.clear();var rows=t.getCompound("Incidents");for(String key:rows.getAllKeys())try{var q=rows.getCompound(key);var x=new Incident(q.getInt("Count"),q.getLong("Last"),q.getLong("Until"));if(x.count()>=1&&x.count()<=3&&x.last()>=0&&x.last()<=now&&x.until()>=0&&x.until()<=now+ALERT)incidents.put(UUID.fromString(key),x);}catch(IllegalArgumentException ignored){}}
}
