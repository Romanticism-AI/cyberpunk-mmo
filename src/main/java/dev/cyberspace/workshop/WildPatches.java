package dev.cyberspace.workshop;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** One visible pile = one resource. All births, decay and consumption are server-owned. */
final class WildPatches {
    enum Kind {
        DUNG(1,FaunaCycle.cap(1),FaunaCycle.DUNG_LIFE), GUANO(2,FaunaCycle.cap(2),FaunaCycle.DUNG_LIFE), BAT_BODY(2,6,FaunaCycle.CORPSE_LIFE), MUTANT_BODY(3,8,FaunaCycle.CORPSE_LIFE);
        final int tier,cap,life;
        Kind(int tier,int cap,int life){this.tier=tier;this.cap=cap;this.life=life;}
        boolean corpse(){return this==BAT_BODY||this==MUTANT_BODY;}
        Block block(){return switch(this){case DUNG->WorkshopContent.DUNG_NODE.get();case GUANO->WorkshopContent.GUANO_NODE.get();case BAT_BODY->WorkshopContent.BAT_BODY_NODE.get();case MUTANT_BODY->WorkshopContent.MUTANT_BODY_NODE.get();};}
        Item item(){return switch(this){case DUNG->WorkshopContent.RAT_DUNG.get();case GUANO->WorkshopContent.BAT_GUANO.get();case BAT_BODY->WorkshopContent.BAT_CARCASS.get();case MUTANT_BODY->WorkshopContent.MUTANT_MEAT.get();};}
        boolean habitat(BlockPos p){return this==MUTANT_BODY?DangerZones.zone(Vec3.atCenterOf(p))==DangerZones.Zone.DEEP:SewerZone.ratHabitat(Vec3.atCenterOf(p));}
    }
    private record Patch(Kind kind,long expires,UUID owner,long exclusive){}
    private final Map<BlockPos,Patch> patches=new LinkedHashMap<>();
    private final Map<UUID,Long> next=new HashMap<>();
    private boolean migrated;
    int count(Kind k){return (int)patches.values().stream().filter(p->p.kind()==k).count();}
    boolean matches(BlockPos p,Block b){var patch=patches.get(p);return patch!=null&&patch.kind().block()==b;}
    List<DistrictMap.Marker> markers(){return patches.entrySet().stream().filter(e->!e.getValue().kind().corpse()).map(e->new DistrictMap.Marker(e.getKey(),Blocks.AIR,e.getValue().kind().block())).toList();}
    private boolean safe(ServerLevel l,BlockPos p,Kind k){
        // Only authored floor surfaces: never deposit on a crop, machine or wall ledge.
        if(!l.hasChunkAt(p))return false;var floor=l.getBlockState(p.below());if(!floor.is(Blocks.DEEPSLATE_TILES)&&!floor.is(Blocks.POLISHED_BLACKSTONE)&&!floor.is(Blocks.POLISHED_BLACKSTONE_BRICKS)&&!floor.is(Blocks.POLISHED_BLACKSTONE_BRICK_SLAB))return false;
        return k.habitat(p)&&l.isPositionEntityTicking(p)&&!patches.containsKey(p)&&l.getBlockState(p).isAir()&&l.getBlockState(p.above()).isAir()&&l.getBlockState(p.below()).isFaceSturdy(l,p.below(),Direction.UP)&&!p.equals(SewerZone.LANDING)&&!DistrictMap.stations().contains(p)&&!RecoveryWork.reserved(l,p);
    }
    private BlockPos find(ServerLevel l,Vec3 origin,Kind k){
        var at=BlockPos.containing(origin);var candidates=new ArrayList<BlockPos>();
        for(int radius=0;radius<=2;radius++)for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++)if(Math.max(Math.abs(dx),Math.abs(dz))==radius){
            for(int dy=1;dy>=-6;dy--){var p=at.offset(dx,dy,dz);if(!l.hasChunkAt(p))break;if(safe(l,p,k)){candidates.add(p);break;}if(!l.getBlockState(p).isAir()&&dy<=0)break;}
        }
        if(candidates.isEmpty())return null;
        // Closest valid landing cell, with randomized equal-distance positions.
        java.util.Collections.shuffle(candidates,new java.util.Random(l.getRandom().nextLong()));
        return candidates.stream().min(Comparator.comparingDouble(p->p.distToCenterSqr(origin.x,origin.y,origin.z))).orElse(null);
    }
    boolean place(ServerLevel l,WorkshopLedger w,Kind k,Vec3 origin,UUID owner){
        if(count(k)>=k.cap)return false;var pos=find(l,origin,k);if(pos==null)return false;
        long now=w.activeTicks();if(!l.setBlockAndUpdate(pos,k.block().defaultBlockState()))return false;
        patches.put(pos,new Patch(k,now+k.life,owner,owner==null?0:now+400));w.setDirty();return true;
    }
    void upgrade(ServerLevel l,WorkshopLedger w){
        if(migrated||!l.hasChunkAt(SewerZone.DUNG)||BatColony.GUANO.stream().anyMatch(p->!l.hasChunkAt(p)))return;
        // Only remove the exact authored legacy fixtures, never arbitrary world blocks.
        var old=l.getBlockState(SewerZone.DUNG);
        if(old.is(Blocks.BROWN_MUSHROOM_BLOCK)||old.is(WorkshopContent.DUNG_NODE.get()))l.setBlockAndUpdate(SewerZone.DUNG,Blocks.AIR.defaultBlockState());
        for(var p:BatColony.GUANO)if(l.getBlockState(p).is(WorkshopContent.GUANO_NODE.get()))l.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState());
        migrated=true;w.setDirty();
    }
    void step(ServerLevel l,WorkshopLedger w){
        if(!w.agriculture.enabled())return;upgrade(l,w);if(!migrated)return;
        long now=w.activeTicks();
        if(now%600==0)reconcileOrphans(l,w);
        for(var pos:List.copyOf(patches.keySet())){var patch=patches.get(pos);if(!l.hasChunkAt(pos))continue;
            if(now>=patch.expires()||!l.getBlockState(pos).is(patch.kind().block())){if(l.getBlockState(pos).is(patch.kind().block()))l.removeBlock(pos,false);patches.remove(pos);w.setDirty();}}
        if(!w.agriculture.enabled()||l.players().stream().noneMatch(p->SewerRat.hunter(p,l)&&SewerZone.contains(p.position())))return;
        // Preserve already generated reserves on migration, then switch to per-animal output.
        if(w.sewerEcology.dung()>0&&place(l,w,Kind.DUNG,Vec3.atCenterOf(SewerZone.DUNG),null))w.sewerEcology.takeDung();
        for(var pos:BatColony.GUANO)if(w.batColony.guano(pos)>0&&place(l,w,Kind.GUANO,Vec3.atCenterOf(pos),null))w.batColony.take(pos);
        var living=new HashSet<UUID>();living.addAll(w.sewerEcology.identities());living.addAll(w.batColony.identities());
        if(next.keySet().retainAll(living))w.setDirty();
        for(var id:living){var entity=l.getEntity(id);if(entity==null||!entity.isAlive())continue;
            Kind kind=entity instanceof SewerRat rat&&!rat.mutant()?Kind.DUNG:entity instanceof SewerBat?Kind.GUANO:null;if(kind==null)continue;
            Long due=next.get(id);
            if(due==null){next.put(id,now+delay(l,kind));w.setDirty();continue;}
            if(now<due)continue;
            // A rat consumes an actual organic offcut; bats migrate in from the wider sewer ecosystem.
            boolean fed=FaunaCycle.canDrop(kind.tier,count(kind),w.sewerEcology.organic(),entity.isAlive());
            boolean placed=fed&&place(l,w,kind,entity.position(),null);
            if(placed&&kind==Kind.DUNG)w.sewerEcology.withdrawOrganic(1);
            next.put(id,now+(placed?delay(l,kind):200+l.getRandom().nextInt(201)));w.setDirty();
        }
    }
    private void reconcileOrphans(ServerLevel l,WorkshopLedger w){
        for(int x=71;x<=90;x++)for(int z=111;z<=123;z++)for(int y=w.danger.installed()?50:58;y<=63;y++){if(y==57||y==56)continue;var pos=new BlockPos(x,y,z);if(!l.hasChunkAt(pos)||DangerZones.deposit(pos)!=null)continue;var block=l.getBlockState(pos).getBlock();if((block==WorkshopContent.DUNG_NODE.get()||block==WorkshopContent.GUANO_NODE.get()||block==WorkshopContent.BAT_BODY_NODE.get()||block==WorkshopContent.MUTANT_BODY_NODE.get())&&!matches(pos,block))l.removeBlock(pos,false);}
    }
    private static int delay(ServerLevel l,Kind k){return FaunaCycle.delay(k.tier,l.getRandom().nextInt(FaunaCycle.spread(k.tier)+1));}
    boolean corpse(ServerLevel l,WorkshopLedger w,Entity animal,ServerPlayer killer,int tier){
        Kind kind=tier==2?Kind.BAT_BODY:Kind.MUTANT_BODY;
        UUID claim=ResourceAccess.collectCarcass(DistrictTalents.level(w,killer.getUUID()),tier)?killer.getUUID():null;
        boolean placed=place(l,w,kind,animal.position(),claim);
        killer.displayClientMessage(Component.literal(placed?(claim==null?"Animal abatido. Se requiere acreditación N"+ResourceAccess.level(tier)+" para recuperar la muestra intacta.":"Cuerpo disponible · recupera la muestra antes de que se deteriore."):"El cuerpo se perdió entre agua y residuos."),true);
        return placed;
    }
    RecoveryNodeBlock.Result extract(ServerLevel l,WorkshopLedger w,BlockPos pos,Block block,Container inv,int slots,int grade){
        var patch=patches.get(pos);
        if(patch==null||patch.kind().corpse()||patch.expires()<=w.activeTicks()||!matches(pos,block)||!l.getBlockState(pos).is(block))return RecoveryNodeBlock.Result.INVALID;
        return take(l,w,pos,patch,inv,slots,grade);
    }
    private RecoveryNodeBlock.Result take(ServerLevel l,WorkshopLedger w,BlockPos pos,Patch patch,Container inv,int slots,int grade){
        var plan=InventoryOps.planAdd(inv,slots,ResourceQuality.harvested(patch.kind().item(),1,grade,patch.kind().tier),1);
        if(plan==null)return RecoveryNodeBlock.Result.FULL;
        if(!l.removeBlock(pos,false))return RecoveryNodeBlock.Result.INVALID;
        patches.remove(pos);InventoryOps.apply(inv,plan);w.setDirty();return RecoveryNodeBlock.Result.EXTRACTED;
    }
    void recoverCorpse(ServerPlayer p,BlockPos pos,Block block){
        var l=p.serverLevel();if(l!=l.getServer().overworld())return;var w=WorkshopLedger.get(l);var patch=patches.get(pos);
        if(patch==null||!patch.kind().corpse()||patch.expires()<=w.activeTicks()||!matches(pos,block)||!l.getBlockState(pos).is(block)||!p.isAlive()||p.isCreative()||p.isSpectator()||!RecoveryWork.visible(p,pos,4.5))return;
        int tier=patch.kind().tier;
        if(!ResourceAccess.collectCarcass(DistrictTalents.level(w,p.getUUID()),tier)||tier==3&&!DangerZones.insideAllowed(p,DangerZones.Zone.DEEP)||tier==2&&!SewerZone.contains(p.position())){p.displayClientMessage(Component.literal("Manipulación biológica: requiere N"+ResourceAccess.level(tier)+" y acceso a la zona."),true);return;}
        if(patch.owner()!=null&&!patch.owner().equals(p.getUUID())&&w.activeTicks()<patch.exclusive()){p.displayClientMessage(Component.literal("El cazador tiene prioridad temporal."),true);return;}
        var tool=p.getMainHandItem();
        if(tier==3&&(!tool.is(WorkshopContent.RECOVERY_SAMPLER.get())||tool.getDamageValue()>=tool.getMaxDamage())){p.displayClientMessage(Component.literal("Usa un muestreador biológico sellado; evita contaminación."),true);return;}
        var result=take(l,w,pos,patch,p.getInventory(),36,ResourceQuality.STANDARD);
        if(result==RecoveryNodeBlock.Result.EXTRACTED){if(tier==3){RecoveryTiers.wear(tool);p.getInventory().setChanged();}int characterLevel=DistrictTalents.level(w,p.getUUID());w.practiceXP(p.getUUID(),ResourceAccess.carcassXp(characterLevel,tier),tier==2&&!ResourceAccess.recover(characterLevel,tier)?1:tier);}
        p.displayClientMessage(Component.literal(result==RecoveryNodeBlock.Result.EXTRACTED?"Muestra recuperada.":result==RecoveryNodeBlock.Result.FULL?"Inventario lleno.":"Muestra no disponible."),true);
    }
    CompoundTag save(){var t=new CompoundTag();t.putBoolean("Migrated",migrated);var rows=new CompoundTag();patches.forEach((p,a)->{var row=new CompoundTag();row.putString("Kind",a.kind().name());row.putLong("Expires",a.expires());row.putLong("Exclusive",a.exclusive());if(a.owner()!=null)row.putUUID("Owner",a.owner());rows.put(Long.toString(p.asLong()),row);});t.put("Patches",rows);var times=new CompoundTag();next.forEach((id,time)->times.putLong(id.toString(),time));t.put("Next",times);return t;}
    void load(CompoundTag t,long now){patches.clear();next.clear();migrated=t.getBoolean("Migrated");var rows=t.getCompound("Patches");for(var key:rows.getAllKeys())try{var row=rows.getCompound(key);var k=Kind.valueOf(row.getString("Kind"));var pos=BlockPos.of(Long.parseLong(key));long expires=row.getLong("Expires");if(k.habitat(pos)&&count(k)<k.cap&&expires>=0&&expires<=now+k.life)patches.put(pos,new Patch(k,expires,row.hasUUID("Owner")?row.getUUID("Owner"):null,Math.clamp(row.getLong("Exclusive"),0,now+400)));}catch(IllegalArgumentException ignored){}
        var times=t.getCompound("Next");for(String key:times.getAllKeys())try{if(next.size()<32)next.put(UUID.fromString(key),Math.clamp(times.getLong(key),0,now+3000));}catch(IllegalArgumentException ignored){}
    }
}
