package dev.cyberspace.workshop;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;

/** Independent canonical colony; roosts and guano stock persist. No forced chunks. */
final class BatColony {
    static final int CAP=6, GUANO_CAP=4;
    static final List<BlockPos> ROOSTS=List.of(new BlockPos(76,62,112),new BlockPos(80,62,113),new BlockPos(84,62,115),new BlockPos(86,62,119),new BlockPos(89,62,117),new BlockPos(89,62,112));
    static final List<BlockPos> GUANO=List.of(new BlockPos(79,58,113),new BlockPos(85,58,119));
    private final Map<UUID,Long> bats=new LinkedHashMap<>();
    private long nextArrival,lastGuano=-1;
    private final BatArrivals arrivals=new BatArrivals();
    private final int[] guano=new int[GUANO.size()];
    boolean owns(UUID id){return bats.containsKey(id);}
    int count(){return bats.size();}
    Set<UUID> identities(){return Set.copyOf(bats.keySet());}
    int guano(){return java.util.Arrays.stream(guano).sum();}
    int guano(BlockPos pos){int i=GUANO.indexOf(pos);return i<0?0:guano[i];}
    boolean take(BlockPos pos){int i=GUANO.indexOf(pos);if(i<0||guano[i]==0)return false;guano[i]--;return true;}
    boolean lose(UUID id,long now){if(bats.remove(id)==null)return false;arrivals.lost(now);return true;}
    static boolean habitat(Vec3 pos){return new AABB(71,58,111,91,64,124).contains(pos);}
    static boolean safeRoost(ServerLevel l,BlockPos p){return l.hasChunkAt(p)&&l.getBlockState(p).isAir()&&l.getBlockState(p.below()).isAir()&&habitat(Vec3.atCenterOf(p));}
    void step(ServerLevel level,WorkshopLedger w){
        if(!w.agriculture.enabled()||level.players().stream().noneMatch(p->SewerRat.hunter(p,level)&&SewerZone.contains(p.position()))||ROOSTS.stream().anyMatch(p->!level.isPositionEntityTicking(p)))return;
        long now=w.activeTicks();int living=0;
        for(var id:List.copyOf(bats.keySet())){if(level.getEntity(id) instanceof SewerBat bat&&bat.isAlive()){bats.put(id,now);living++;}
            else if(now-bats.get(id)>=1200&&lose(id,now))w.setDirty();}
        if(now<nextArrival||!arrivals.canArrive(bats.size(),now))return;
        for(var pos:ROOSTS){
            if(!safeRoost(level,pos)||bats.keySet().stream().anyMatch(id->level.getEntity(id) instanceof SewerBat b&&pos.equals(b.roost()))||level.players().stream().anyMatch(p->p.isAlive()&&p.distanceToSqr(Vec3.atCenterOf(pos))<9))continue;
            var bat=dev.cyberspace.Cyberspace.SEWER_BAT.get().create(level);if(bat==null)return;
            bat.assign(pos);bat.moveTo(pos.getX()+.5,pos.getY()+.1,pos.getZ()+.5,0,0);
            bats.put(bat.getUUID(),now);
            if(level.addFreshEntity(bat)){arrivals.arrived(bats.size()-1,now);nextArrival=now+200;w.setDirty();}else bats.remove(bat.getUUID());
            return;
        }
    }
    private static BlockPos nearestPatch(BlockPos home){return GUANO.stream().min(java.util.Comparator.comparingDouble(home::distSqr)).orElseThrow();}
    CompoundTag save(){var t=new CompoundTag();t.putIntArray("GuanoPatches",guano);t.putLong("Next",nextArrival);t.putLongArray("Vacancies",arrivals.save());t.putLong("Last",lastGuano);var ids=new CompoundTag();bats.forEach((id,tick)->ids.putLong(id.toString(),tick));t.put("Bats",ids);return t;}
    void load(CompoundTag t,long now){bats.clear();var stock=t.getIntArray("GuanoPatches");for(int i=0;i<guano.length;i++)guano[i]=stock.length==guano.length?Math.clamp(stock[i],0,GUANO_CAP/guano.length):0;nextArrival=Math.clamp(t.getLong("Next"),0,now+800);lastGuano=t.contains("Last")?Math.clamp(t.getLong("Last"),-1,now):-1;var ids=t.getCompound("Bats");for(String key:ids.getAllKeys())try{if(bats.size()<CAP)bats.put(UUID.fromString(key),Math.clamp(ids.getLong(key),0,now));}catch(IllegalArgumentException ignored){}arrivals.load(t.getLongArray("Vacancies"),bats.size(),now);}
}
