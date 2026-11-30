package dev.calleviva.workshop;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;

/** Persistent role, native pathfinder; the district controller owns work decisions. */
public final class WorkerNpc extends PathfinderMob {
    public enum Role {
        SIMA("N07 · Sima"), ROOK("N08 · Rook"), TARO("N04 · Taro"), NELA("N03 · Nela"), IVO("N02 · Ivo"), LIO("N06 · Lio"), MARA("N01 · Mara");
        final String label;
        Role(String label){this.label=label;}
    }
    private static final net.minecraft.network.syncher.EntityDataAccessor<String> OUTFIT=net.minecraft.network.syncher.SynchedEntityData.defineId(WorkerNpc.class,net.minecraft.network.syncher.EntityDataSerializers.STRING);
    @Override protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder b){super.defineSynchedData(b);b.define(OUTFIT,"reclaimer");}
    public String outfit(){return entityData.get(OUTFIT);}
    private Role role=Role.SIMA;
    private String activity="";
    net.minecraft.core.BlockPos navigationTarget;
    private int benchTicks;
    private long dangerUntil=-1;
    boolean panicked(long tick){
        if(dangerUntil<0)return false;
        if(tick<=dangerUntil||!DistrictFactions.protectedZone(position()))return true;
        dangerUntil=-1;return false;
    }
    void frightened(long tick){dangerUntil=tick+dev.calleviva.core.Rules.CIVIL_WAIT;benchTicks=0;}
    @Override public boolean hurt(net.minecraft.world.damagesource.DamageSource source,float amount){
        if(level() instanceof net.minecraft.server.level.ServerLevel l&&DistrictFactions.enabled(l)&&DistrictFactions.inside(position()))return false;
        return super.hurt(source,amount);
    }
    boolean readyAtBench(boolean working){
        if(!working){benchTicks=0;return false;}
        benchTicks+=20;
        if(benchTicks<100)return false;
        benchTicks=0;return true;
    }
    public WorkerNpc(EntityType<? extends PathfinderMob> type,Level level){super(type,level);setPersistenceRequired();}
    public static AttributeSupplier.Builder attributes(){return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH,20).add(Attributes.MOVEMENT_SPEED,.26).add(Attributes.FOLLOW_RANGE,96);}
    @Override protected void registerGoals(){}
    public Role role(){return role;}
    public void assign(Role role){this.role=role;entityData.set(OUTFIT,dev.calleviva.gear.DistrictGear.outfitForRole(role.name()));activity="";activity("Descanso");setCustomNameVisible(true);}
    void activity(String value){if(!value.equals(activity)){activity=value;setCustomName(Component.literal(role.label+" · "+value));}}
    @Override protected InteractionResult mobInteract(Player player,InteractionHand hand){
        if(hand!=InteractionHand.MAIN_HAND)return InteractionResult.PASS;
        if(level().isClientSide)return InteractionResult.SUCCESS;
        if(!(player instanceof ServerPlayer p)||p.isCreative()||p.isSpectator())return InteractionResult.PASS;
        if(role==Role.NELA||role==Role.IVO){
            MarketTerminalBlock.interactWorker(p,role);
        }else if(role==Role.MARA){
            WorkshopTerminalBlock.interactFixer(p);
        }else{
            p.sendSystemMessage(Component.literal(role.label+" · "+activity));
        }
        return InteractionResult.CONSUME;
    }
    @Override public void addAdditionalSaveData(CompoundTag tag){super.addAdditionalSaveData(tag);tag.putString("WorkshopRole",role.name());tag.putLong("DistrictDangerUntil",dangerUntil);}
    @Override public void readAdditionalSaveData(CompoundTag tag){super.readAdditionalSaveData(tag);try{assign(Role.valueOf(tag.getString("WorkshopRole")));}catch(IllegalArgumentException ex){assign(Role.SIMA);}dangerUntil=tag.contains("DistrictDangerUntil")?tag.getLong("DistrictDangerUntil"):-1;}
}
