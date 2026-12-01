package dev.cyberspace.workshop;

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
        SIMA("N07 · Sima"), ROOK("N08 · Rook"), TARO("N04 · Taro"), NELA("N03 · Nela"), IVO("N02 · Ivo"), LIO("N06 · Lio"), MARA("N01 · Mara"), VERA("N05 · Vera"), ADA("N09 · Ada");
        final String label;
        Role(String label){this.label=label;}
    }
    private static final net.minecraft.network.syncher.EntityDataAccessor<String> OUTFIT=net.minecraft.network.syncher.SynchedEntityData.defineId(WorkerNpc.class,net.minecraft.network.syncher.EntityDataSerializers.STRING);
    private static final net.minecraft.network.syncher.EntityDataAccessor<String> IMPLANTS=net.minecraft.network.syncher.SynchedEntityData.defineId(WorkerNpc.class,net.minecraft.network.syncher.EntityDataSerializers.STRING);
    @Override protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder b){super.defineSynchedData(b);b.define(OUTFIT,"reclaimer");b.define(IMPLANTS,"");}
    public String outfit(){return entityData.get(OUTFIT);}
    private Role role=Role.SIMA;
    private String activity="";
    net.minecraft.core.BlockPos navigationTarget;
    private int benchTicks,recoveryTicks;
    private net.minecraft.core.BlockPos recoveryTarget;
    public String implants(){return entityData.get(IMPLANTS);}
    public dev.cyberspace.cyberware.Cyberware.Profile implantProfile(){return dev.cyberspace.cyberware.NpcCyberware.worker(role.name());}
    int benchDuration(){return dev.cyberspace.cyberware.NpcCyberware.workTicks(implantProfile(),100);}
    int recoveryDuration(){return dev.cyberspace.cyberware.NpcCyberware.workTicks(implantProfile(),60);}
    boolean readyAtRecovery(net.minecraft.core.BlockPos target,boolean working){
        if(!working||target==null){releaseRecovery();return false;}
        if(!target.equals(recoveryTarget)){releaseRecovery();recoveryTarget=target.immutable();}
        if(level() instanceof net.minecraft.server.level.ServerLevel l&&!RecoveryWork.reserveNpc(getUUID(),l,target,l.getGameTime())){releaseRecovery();return false;}
        recoveryTicks+=20;if(recoveryTicks<recoveryDuration())return false;
        releaseRecovery();return true;
    }
    private void releaseRecovery(){
        if(recoveryTarget!=null&&level() instanceof net.minecraft.server.level.ServerLevel l)RecoveryWork.releaseNpc(getUUID(),l,recoveryTarget);
        recoveryTarget=null;recoveryTicks=0;
    }
    private long dangerUntil=-1;
    boolean panicked(long tick){
        if(dangerUntil<0)return false;
        if(tick<=dangerUntil||!DistrictFactions.protectedZone(position()))return true;
        dangerUntil=-1;return false;
    }
    void frightened(long tick){dangerUntil=tick+dev.cyberspace.core.Rules.CIVIL_WAIT;benchTicks=0;readyAtRecovery(null,false);}
    @Override public boolean hurt(net.minecraft.world.damagesource.DamageSource source,float amount){
        if(level() instanceof net.minecraft.server.level.ServerLevel l&&DistrictFactions.enabled(l)&&DistrictFactions.inside(position()))return false;
        return super.hurt(source,amount);
    }
    boolean readyAtBench(boolean working){
        if(!working){benchTicks=0;return false;}
        benchTicks+=20;
        if(benchTicks<benchDuration())return false;
        benchTicks=0;return true;
    }
    public WorkerNpc(EntityType<? extends PathfinderMob> type,Level level){super(type,level);setPersistenceRequired();}
    public static AttributeSupplier.Builder attributes(){return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH,20).add(Attributes.MOVEMENT_SPEED,.26).add(Attributes.FOLLOW_RANGE,96);}
    @Override protected void registerGoals(){}
    public Role role(){return role;}
    public void assign(Role role){releaseRecovery();this.role=role;entityData.set(OUTFIT,dev.cyberspace.gear.DistrictGear.outfitForRole(role.name()));entityData.set(IMPLANTS,dev.cyberspace.cyberware.NpcCyberware.visual(implantProfile()));dev.cyberspace.cyberware.CyberwareRuntime.apply(this,implantProfile());activity="";activity("Descanso");setCustomNameVisible(true);}
    void activity(String value){if(!value.equals(activity)){activity=value;setCustomName(Component.literal(role.label+" · "+value));}}
    @Override protected InteractionResult mobInteract(Player player,InteractionHand hand){
        if(hand!=InteractionHand.MAIN_HAND)return InteractionResult.PASS;
        if(level().isClientSide)return InteractionResult.SUCCESS;
        if(!(player instanceof ServerPlayer p)||p.isCreative()||p.isSpectator())return InteractionResult.PASS;
        if(p.isShiftKeyDown()&&p.getMainHandItem().isEmpty()&&(role==Role.MARA||role==Role.NELA||role==Role.TARO||role==Role.ADA)){MissionNet.open(p);return InteractionResult.CONSUME;}
        // Empty-hand conversation must not automatically settle a supply contract or buy food.
        if(p.getMainHandItem().isEmpty()&&DialogueService.speaker(role)!=null&&WorkshopLedger.get(p.serverLevel()).mapBound()){
            if(!DialogueNet.open(p,this))p.sendSystemMessage(Component.literal("No puedo atenderte desde aquí."));
            return InteractionResult.CONSUME;
        }
        var contact=switch(role){case MARA->ContactStanding.Contact.MARA;case NELA->ContactStanding.Contact.NELA;case TARO->ContactStanding.Contact.TARO;default->null;};
        if(contact!=null&&p.serverLevel()==p.serverLevel().getServer().overworld()&&isAlive()&&p.distanceToSqr(this)<=16&&p.hasLineOfSight(this)){
            var ledger=WorkshopLedger.get(p.serverLevel());
            if(ledger.mapBound()&&!panicked(ledger.activeTicks())){
                var standing=ledger.contact(p.getUUID(),contact);
                if(standing.points()>=25)p.sendSystemMessage(Component.literal(contact.label()+": Buen trabajo. Ya conocemos tu experiencia."));
                else if(standing.points()>=10)p.sendSystemMessage(Component.literal(contact.label()+": Me alegra verte de nuevo."));
                if(role==Role.MARA&&ledger.priorityProcurement(p.getUUID())&&ledger.deliveryOffer(p.getUUID())>0)p.sendSystemMessage(Component.literal("Mara: Taro necesita recuperar el ritmo de fabricación. Tengo un abastecimiento prioritario para ti."));
            }
        }
        if(role==Role.NELA||role==Role.IVO){
            MarketTerminalBlock.interactWorker(p,role);
            if(role==Role.NELA){DeliveryService.status(p);CleanupService.status(p);}
        }else if(role==Role.VERA){
            HousingService.status(p);
            p.sendSystemMessage(Component.literal("En recepción: /district rent 5 (unidad 05 a 08)."));
        }else if(role==Role.MARA){
            if(!WorkshopLedger.get(p.serverLevel()).mapBound())WorkshopTerminalBlock.interactFixer(p);else if(DialogueNet.open(p,this))return InteractionResult.CONSUME;
            DeliveryService.status(p);CleanupService.status(p);
        }else{
            p.sendSystemMessage(Component.literal(role.label+" · "+activity));
            p.sendSystemMessage(Component.literal(serviceAdvice(role,WorkshopLedger.get((net.minecraft.server.level.ServerLevel)level()))));
            if(role==Role.TARO){DeliveryService.status(p);MechanicService.status(p);}
            if(role==Role.ADA)MechanicService.status(p);
        }
        return InteractionResult.CONSUME;
    }
    static String serviceAdvice(Role role,WorkshopLedger l){
        return switch(role){
            case VERA -> "H01: unidades 01–04 reservadas a residentes; 05–08 previstas para jugadores. "+(l.workHours()?"Consulta recepción":"Recepción cerrada")+". Asignación piloto: 45 créditos, requiere unidad construida.";
            case ADA -> "Auxiliar W01: "+l.scrap()+" CH, "+l.electronics()+" EL, "+l.workshopKits()+" kits. "+(l.workHours()?"Consulta a Taro para fabricación":"Taller cerrado")+". No entrega bienes directamente.";
            case TARO -> "Receta: 2 chatarra + 1 electrónica por kit. Taller: "+l.scrap()+" CH, "+l.electronics()+" EL, "+l.workshopKits()+" kits. "+(!l.workHours()?"Cerrado":l.canProduce()?"Producción disponible":"Sin capacidad o insumos");
            case ROOK -> "Carga en tránsito: "+l.carrierScrap()+" CH, "+l.carrierElectronics()+" EL, "+l.carrierKits()+" kits. Entregas al taller y mercado.";
            case LIO -> "Chatarra: busca los nodos de recuperación del depósito. Carga reservada: "+l.collectorScrap()+".";
            case SIMA -> "Electrónica: busca el nodo de recuperación del depósito. Carga reservada: "+l.collectorCargo()+".";
            default -> "Consulta el puesto de servicio correspondiente.";
        };
    }
    @Override public void addAdditionalSaveData(CompoundTag tag){super.addAdditionalSaveData(tag);tag.putString("WorkshopRole",role.name());tag.putLong("DistrictDangerUntil",dangerUntil);}
    @Override public void readAdditionalSaveData(CompoundTag tag){super.readAdditionalSaveData(tag);try{assign(Role.valueOf(tag.getString("WorkshopRole")));}catch(IllegalArgumentException ex){assign(Role.SIMA);}dangerUntil=tag.contains("DistrictDangerUntil")?tag.getLong("DistrictDangerUntil"):-1;}
}
