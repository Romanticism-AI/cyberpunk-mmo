package dev.cyberspace.workshop;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Native Bat flight/animations, but district-owned population and authoritative T2 hunting. */
public final class SewerBat extends Bat {
    private BlockPos roost;
    public SewerBat(EntityType<? extends Bat> type,Level level){super(type,level);setPersistenceRequired();xpReward=0;setCustomName(Component.literal("Murciélago de alcantarilla · muestra T2"));setCustomNameVisible(true);}
    BlockPos roost(){return roost;}
    void assign(BlockPos p){roost=p.immutable();}
    private boolean canonical(ServerLevel l){return l==l.getServer().overworld()&&WorkshopLedger.get(l).batColony.owns(getUUID());}
    boolean canHunt(ServerPlayer p){return level() instanceof ServerLevel l&&isAlive()&&canonical(l)&&BatColony.habitat(position())&&p.serverLevel()==l&&SewerZone.contains(p.position())&&DistrictCombat.hunting(p);}
    boolean huntHit(ServerPlayer p,float amount){return canHunt(p)&&Float.isFinite(amount)&&amount>0&&hurt(damageSources().playerAttack(p),Math.min(20,amount));}
    @Override public boolean hurt(DamageSource source,float amount){if(level() instanceof ServerLevel&&(!(source.getEntity() instanceof ServerPlayer p)||!canHunt(p)))return false;return super.hurt(source,amount);}
    @Override public void die(DamageSource source){
        if(level() instanceof ServerLevel l&&canonical(l)){
            var w=WorkshopLedger.get(l);boolean authorized=source.getEntity() instanceof ServerPlayer p&&canHuntAtDeath(p,l,w);
            if(w.batColony.lose(getUUID(),w.activeTicks())){w.setDirty();if(authorized&&source.getEntity() instanceof ServerPlayer p){w.wild.corpse(l,w,this,p,2);}}
        }
        super.die(source);
    }
    private boolean canHuntAtDeath(ServerPlayer p,ServerLevel l,WorkshopLedger w){return BatColony.habitat(position())&&p.serverLevel()==l&&SewerZone.contains(p.position())&&DistrictCombat.hunting(p);}
    @Override public void tick(){super.tick();if(level() instanceof ServerLevel l&&isAlive()){
        if(!canonical(l)){discard();return;}
        if(tickCount%5==0)evadeNearby(l);
        if(!BatColony.habitat(position())||roost!=null&&distanceToSqr(Vec3.atCenterOf(roost))>100){
            if(roost!=null&&BatColony.safeRoost(l,roost)){setDeltaMovement(Vec3.ZERO);moveTo(roost.getX()+.5,roost.getY()+.1,roost.getZ()+.5,0,0);}
            else{var w=WorkshopLedger.get(l);w.batColony.lose(getUUID(),w.activeTicks());w.setDirty();discard();}
        }
    }}
    // Flight, not melee immunity: a startled animal moves away and upward if there is room.
    private void evadeNearby(ServerLevel l){
        ServerPlayer nearest=null;double best=12.25;
        for(var p:l.players()){if(!canHunt(p))continue;double d=distanceToSqr(p);if(d<best){best=d;nearest=p;}}
        if(nearest==null)return;
        Vec3 away=position().subtract(nearest.position());Vec3 horizontal=new Vec3(away.x,0,away.z).normalize();
        Vec3 target=position().add(horizontal.scale(1.2)).add(0,.65,0);
        if(!BatColony.habitat(target)||!l.hasChunkAt(BlockPos.containing(target))||!l.getBlockState(BlockPos.containing(target)).isAir())return;
        setResting(false);setDeltaMovement(horizontal.scale(.23).add(0,.16,0));
    }
    @Override public void addAdditionalSaveData(CompoundTag t){super.addAdditionalSaveData(t);if(roost!=null)t.putLong("Roost",roost.asLong());}
    @Override public void readAdditionalSaveData(CompoundTag t){super.readAdditionalSaveData(t);if(t.contains("Roost")){var p=BlockPos.of(t.getLong("Roost"));if(BatColony.ROOSTS.contains(p))assign(p);}}
}
