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
    public SewerRat(EntityType<? extends PathfinderMob> type,Level level){super(type,level);setPersistenceRequired();xpReward=0;}
    public static AttributeSupplier.Builder attributes(){
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH,5).add(Attributes.MOVEMENT_SPEED,.28).add(Attributes.FOLLOW_RANGE,12);
    }
    @Override protected void registerGoals(){
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(1,new PanicGoal(this,1.35));
        goalSelector.addGoal(2,new AvoidEntityGoal<>(this,Player.class,5f,1.05,1.35));
        goalSelector.addGoal(3,new MoveTowardsRestrictionGoal(this,1.0));
        goalSelector.addGoal(4,new WaterAvoidingRandomStrollGoal(this,.8));
        goalSelector.addGoal(5,new RandomLookAroundGoal(this));
    }
    private boolean canonical(ServerLevel l){
        return l==l.getServer().overworld()&&WorkshopLedger.get(l).sewerEnabled()&&WorkshopLedger.get(l).sewerEcology.owns(getUUID());
    }
    static boolean hunter(ServerPlayer p,ServerLevel l){
        return l==l.getServer().overworld()&&p.serverLevel()==l&&p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&SewerZone.contains(p.position());
    }
    boolean canHunt(ServerPlayer p){
        return level() instanceof ServerLevel l&&isAlive()&&canonical(l)&&SewerZone.ratHabitat(position())&&hunter(p,l)&&DistrictCombat.hunting(p);
    }
    boolean huntHit(ServerPlayer p,float amount){
        return canHunt(p)&&Float.isFinite(amount)&&amount>0&&hurt(damageSources().playerAttack(p),Math.min(20,amount));
    }
    @Override public boolean hurt(DamageSource source,float amount){
        if(level() instanceof ServerLevel l&&(!canonical(l)||!SewerZone.ratHabitat(position())||!(source.getEntity() instanceof ServerPlayer p)||!hunter(p,l)))return false;
        return super.hurt(source,amount);
    }
    @Override public void die(DamageSource source){
        if(level() instanceof ServerLevel l&&canonical(l)){
            var ledger=WorkshopLedger.get(l);
            if(ledger.sewerEcology.remove(getUUID())){
                ledger.setDirty();
                if(SewerZone.ratHabitat(position())&&source.getEntity() instanceof ServerPlayer p&&hunter(p,l))
                    spawnAtLocation(WorkshopContent.RAT_CARCASS.get());
            }
        }
        super.die(source);
    }
    @Override public void tick(){
        super.tick();
        if(level() instanceof ServerLevel l&&isAlive()){
            if(!canonical(l)){discard();return;}
            if(!SewerZone.ratHabitat(position())){
                var ledger=WorkshopLedger.get(l);ledger.sewerEcology.remove(getUUID());ledger.setDirty();discard();return;
            }
            if(tickCount%20==0){
                restrictTo(SewerZone.RAT_HOME,4);
                boolean active=l.players().stream().anyMatch(p->hunter(p,l));
                if(isNoAi()==active)setNoAi(!active);
                if(!active)getNavigation().stop();
            }
        }
    }
}
