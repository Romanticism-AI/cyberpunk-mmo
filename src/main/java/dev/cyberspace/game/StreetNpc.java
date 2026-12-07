package dev.cyberspace.game;

import dev.cyberspace.core.Rules;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

public final class StreetNpc extends PathfinderMob {
    private Rules.Role role=Rules.Role.C;
    private boolean authorizedDamage=false;
    private String districtIdentity="";
    private static final net.minecraft.network.syncher.EntityDataAccessor<String> VISUAL=net.minecraft.network.syncher.SynchedEntityData.defineId(StreetNpc.class,net.minecraft.network.syncher.EntityDataSerializers.STRING);
    @Override protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder b){super.defineSynchedData(b);b.define(VISUAL,"");}
    public String visualIdentity(){return entityData.get(VISUAL);}
    public String districtIdentity(){return districtIdentity;}
    public void assignDistrict(Rules.Role faction,String id,String name){assign(faction);districtIdentity=id;entityData.set(VISUAL,id);setCustomName(Component.literal(dev.cyberspace.core.DistrictOrganization.combatSide(faction).label+" · "+name));}
    public void assignResidence(String id,String name){assign(Rules.Role.C);districtIdentity=id;entityData.set(VISUAL,id);setCustomName(Component.literal(name));}
    public StreetNpc(EntityType<? extends PathfinderMob> type,Level level){super(type,level);setPersistenceRequired();}
    public static AttributeSupplier.Builder attributes(){return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH,20).add(Attributes.MOVEMENT_SPEED,.26).add(Attributes.FOLLOW_RANGE,32);}
    @Override protected void registerGoals() {} // Runtime is the sole decision owner.
    public Rules.Role role(){return role;}
    public void assign(Rules.Role r){role=r;setCustomName(Component.literal(switch(r){case C->"C · Lio";case A->"A · Cobre";case B->"B · Aguja";}));setCustomNameVisible(true);}
    @Override protected net.minecraft.world.InteractionResult mobInteract(net.minecraft.world.entity.player.Player player,net.minecraft.world.InteractionHand hand){
        if(districtIdentity.isEmpty()||hand!=net.minecraft.world.InteractionHand.MAIN_HAND)return super.mobInteract(player,hand);
        if(level().isClientSide)return net.minecraft.world.InteractionResult.SUCCESS;
        if(player instanceof net.minecraft.server.level.ServerPlayer p&&!dev.cyberspace.workshop.DistrictCombat.interactWeapon(p)&&!dev.cyberspace.workshop.DangerZones.interact(this,p)&&!dev.cyberspace.workshop.HousingExpansion.interact(this,p)&&!dev.cyberspace.workshop.MetroLife.interact(this,p))dev.cyberspace.workshop.DistrictFactions.interact(this,p);
        return net.minecraft.world.InteractionResult.CONSUME;
    }
    @Override public boolean hurt(DamageSource source,float amount){return authorizedDamage && super.hurt(source,amount);}
    public boolean contractHit(net.minecraft.server.level.ServerPlayer from,float amount){
        if(!Float.isFinite(amount)||amount<=0||amount>20||!dev.cyberspace.workshop.DistrictFactions.canIntervene(from,this))return false;
        authorizedDamage=true;try{return hurt(damageSources().playerAttack(from),Math.min(amount,Math.max(0,getHealth()-1)));}finally{authorizedDamage=false;}
    }
    public boolean zoneHit(net.minecraft.server.level.ServerPlayer from,float amount){
        if(!Float.isFinite(amount)||amount<=0||!dev.cyberspace.workshop.DangerZones.canDefend(from,this))return false;
        authorizedDamage=true;try{return hurt(damageSources().playerAttack(from),Math.min(20,amount));}finally{authorizedDamage=false;}
    }
    @Override public void tick(){super.tick();if(!level().isClientSide&&tickCount%20==0){if((districtIdentity.startsWith("S03-")||districtIdentity.startsWith("Q03-"))&&!dev.cyberspace.workshop.DangerZones.canonical(this))discard();else if(districtIdentity.startsWith("RES-")&&!dev.cyberspace.workshop.HousingExpansion.canonical(this))discard();else if(districtIdentity.startsWith("METRO-")&&!dev.cyberspace.workshop.MetroLife.canonical(this))discard();}}
    @Override public void die(DamageSource source){dev.cyberspace.workshop.DangerZones.killed(this);super.die(source);}
    public boolean testHit(StreetNpc from){return factionHit(from,Rules.DAMAGE);}
    public boolean factionHit(StreetNpc from,float damage){if(!Float.isFinite(damage)||damage<=0||damage>20||!from.role().rival(role)||getHealth()<=0||isInvisible())return false;authorizedDamage=true;try{return hurt(damageSources().mobAttack(from),damage);}finally{authorizedDamage=false;}}
    @Override public void addAdditionalSaveData(CompoundTag tag){super.addAdditionalSaveData(tag);tag.putString("StreetRole",role.name());tag.putString("DistrictIdentity",districtIdentity);}
    @Override public void readAdditionalSaveData(CompoundTag tag){super.readAdditionalSaveData(tag);Component savedName=getCustomName();try{assign(Rules.Role.valueOf(tag.getString("StreetRole")));}catch(IllegalArgumentException e){assign(Rules.Role.C);}districtIdentity=tag.getString("DistrictIdentity");entityData.set(VISUAL,districtIdentity);if(!districtIdentity.isEmpty()&&savedName!=null)setCustomName(savedName);}
}
