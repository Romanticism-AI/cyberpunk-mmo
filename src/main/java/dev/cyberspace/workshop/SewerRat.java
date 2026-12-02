package dev.cyberspace.workshop;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Native district animal. No natural spawning or reward outside U01. */
public final class SewerRat extends PathfinderMob {
    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> MUTANT=net.minecraft.network.syncher.SynchedEntityData.defineId(SewerRat.class,net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
    @Override protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder b){super.defineSynchedData(b);b.define(MUTANT,false);}
    private net.minecraft.core.BlockPos habitatHome;
    net.minecraft.core.BlockPos assignedHabitat(){return habitatHome;}
    void assignHabitat(net.minecraft.core.BlockPos pos){habitatHome=pos.immutable();restrictTo(habitatHome,mutant()?6:4);}
    public boolean mutant(){return entityData.get(MUTANT);}
    void makeMutant(){entityData.set(MUTANT,true);getAttribute(Attributes.MAX_HEALTH).setBaseValue(14);getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(.32);setHealth(14);setCustomName(net.minecraft.network.chat.Component.literal("Rata mutante"));setCustomNameVisible(true);}
    @Override public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag t){super.addAdditionalSaveData(t);t.putBoolean("Mutant",mutant());if(habitatHome!=null)t.putLong("HabitatHome",habitatHome.asLong());}
    @Override public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag t){super.readAdditionalSaveData(t);if(t.getBoolean("Mutant")){float health=getHealth();makeMutant();setHealth(Math.min(14,health));}if(t.contains("HabitatHome")){var pos=net.minecraft.core.BlockPos.of(t.getLong("HabitatHome"));if(mutant()?DangerZones.zone(net.minecraft.world.phys.Vec3.atCenterOf(pos))==DangerZones.Zone.DEEP:SewerZone.ratHabitat(net.minecraft.world.phys.Vec3.atCenterOf(pos)))assignHabitat(pos);}}
    public SewerRat(EntityType<? extends PathfinderMob> type,Level level){super(type,level);setPersistenceRequired();xpReward=0;}
    public static AttributeSupplier.Builder attributes(){
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH,5).add(Attributes.MOVEMENT_SPEED,.28).add(Attributes.FOLLOW_RANGE,12);
    }
    @Override protected void registerGoals(){
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(1,new PanicGoal(this,1.35){@Override public boolean canUse(){return !mutant()&&super.canUse();}@Override public boolean canContinueToUse(){return !mutant()&&super.canContinueToUse();}});
        goalSelector.addGoal(2,new AvoidEntityGoal<Player>(this,Player.class,5f,1.05,1.35){@Override public boolean canUse(){return !mutant()&&super.canUse();}@Override public boolean canContinueToUse(){return !mutant()&&super.canContinueToUse();}});
        goalSelector.addGoal(3,new MoveTowardsRestrictionGoal(this,1.0));
        goalSelector.addGoal(4,new WaterAvoidingRandomStrollGoal(this,.8));
        goalSelector.addGoal(5,new RandomLookAroundGoal(this));
    }
    private boolean canonical(ServerLevel l){
        var w=WorkshopLedger.get(l);return l==l.getServer().overworld()&&(mutant()?w.danger.installed()&&w.danger.mutants.owns(getUUID()):w.sewerEnabled()&&w.sewerEcology.owns(getUUID()));
    }
    static boolean hunter(ServerPlayer p,ServerLevel l){
        return l==l.getServer().overworld()&&p.serverLevel()==l&&p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&(SewerZone.contains(p.position())||DangerZones.insideAllowed(p,DangerZones.Zone.DEEP));
    }
    private boolean habitat(){return mutant()?DangerZones.zone(position())==DangerZones.Zone.DEEP:SewerZone.ratHabitat(position());}
    private boolean sameHunt(ServerPlayer p,ServerLevel l){return hunter(p,l)&&(mutant()?DangerZones.insideAllowed(p,DangerZones.Zone.DEEP):SewerZone.contains(p.position()));}
    boolean canHunt(ServerPlayer p){
        return level() instanceof ServerLevel l&&isAlive()&&canonical(l)&&habitat()&&sameHunt(p,l)&&DistrictCombat.hunting(p)&&ResourceAccess.hunt(DistrictTalents.level(WorkshopLedger.get(l),p.getUUID()),mutant()?3:1);
    }
    boolean huntHit(ServerPlayer p,float amount){
        return canHunt(p)&&Float.isFinite(amount)&&amount>0&&hurt(damageSources().playerAttack(p),Math.min(20,amount));
    }
    @Override public boolean hurt(DamageSource source,float amount){
        if(level() instanceof ServerLevel l&&(!canonical(l)||!habitat()||!(source.getEntity() instanceof ServerPlayer p)||!canHunt(p)))return false;
        return super.hurt(source,amount);
    }
    @Override public void die(DamageSource source){
        if(level() instanceof ServerLevel l&&canonical(l)){
            var ledger=WorkshopLedger.get(l);
            var colony=mutant()?ledger.danger.mutants:ledger.sewerEcology;
            if(colony.lost(getUUID(),ledger.activeTicks(),mutant())){
                ledger.setDirty();
                if(habitat()&&source.getEntity() instanceof ServerPlayer p&&sameHunt(p,l)){
                    if(!mutant()||DistrictTalents.level(ledger,p.getUUID())>=DistrictBalance.FRONTIER_LEVEL){spawnAtLocation(ResourceQuality.harvested(mutant()?WorkshopContent.MUTANT_MEAT.get():WorkshopContent.RAT_CARCASS.get(),1,ResourceQuality.STANDARD,mutant()?3:1));ledger.practiceXP(p.getUUID(),mutant()?8:2,mutant()?3:1);}
                }
            }
        }
        super.die(source);
    }
    @Override public void tick(){
        super.tick();
        if(level() instanceof ServerLevel l&&isAlive()){
            if(!canonical(l)){discard();return;}
            if(!habitat()){
                var ledger=WorkshopLedger.get(l);(mutant()?ledger.danger.mutants:ledger.sewerEcology).lost(getUUID(),ledger.activeTicks(),mutant());ledger.setDirty();discard();return;
            }
            if(tickCount%20==0){
                if(habitatHome==null)assignHabitat(blockPosition());else restrictTo(habitatHome,mutant()?6:4);
                boolean active=l.players().stream().anyMatch(p->sameHunt(p,l));
                if(isNoAi()==active)setNoAi(!active);
                if(!active)getNavigation().stop();
                else if(mutant()){
                    var target=l.players().stream().filter(p->sameHunt(p,l)&&distanceToSqr(p)<=64&&hasLineOfSight(p)).min(java.util.Comparator.comparingDouble(p->distanceToSqr(p))).orElse(null);
                    if(target!=null){if(distanceToSqr(target)<2.0){getNavigation().stop();target.hurt(l.damageSources().mobAttack(this),3f);}else getNavigation().moveTo(target,1.2);}
                }
            }
        }
    }
}
