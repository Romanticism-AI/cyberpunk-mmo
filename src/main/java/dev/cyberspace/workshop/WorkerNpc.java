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
        SIMA("N07 · Sima Kuroda"), ROOK("N08 · Roan «Rook» Mercer"), TARO("N04 · Taro Kessler"), NELA("N03 · Nela Varga"), IVO("N02 · Ivo Calderón"), LIO("N06 · Lio Sarmiento"), MARA("N01 · Mara Veyra"), VERA("N05 · Vera Ainsworth"), ADA("N09 · Ada Serrat");
        final String label;
        Role(String label){this.label=label;}
        String biography(){return switch(this){
            case MARA->"Antigua coordinadora de evacuaciones de Night City. No dirige tiendas: negocia ayuda cuando falla la red civil. Protege su palabra por encima de cualquier bandera.";
            case TARO->"Mecánico que abandonó una subcontrata militar. Prefiere reparar antes que reemplazar. Le preocupa que la escasez obligue al distrito a depender de las corporaciones.";
            case NELA->"Comerciante independiente. Conserva los libros de deudas de su familia y valora el cumplimiento de los tratos. Compra, almacena y revende materiales. Mantiene un pequeño mostrador de insumos para cultivos y negocia excedentes con distribuidores de fuera del distrito; no cultiva ni procesa fertilizantes.";
            case IVO->"Cocinero de un antiguo comedor de obreros. Combate la escasez con cultivos y bioproteína. No quiere que ningún vecino pase hambre.";
            case SIMA->"Recuperadora meticulosa, formada entre montañas de residuos electrónicos. Sabe distinguir piezas valiosas sin destruirlas.";
            case ROOK->"Mensajero veterano que conoce las rutas del distrito. Nunca abandona una carga bajo su responsabilidad.";
            case LIO->"Recolector que mantiene los depósitos y retira desperdicios. Aspira a convertir el reciclaje en un oficio respetado.";
            case VERA->"Administradora de viviendas. Defiende contratos claros y teme que las propiedades terminen en manos de especuladores.";
            case ADA->"Vecina que mantiene la red de información comunitaria. Recuerda a los habitantes que las crisis no se resuelven solamente con armas.";
        };}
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
        int duration=recoveryDuration();
        if(level() instanceof net.minecraft.server.level.ServerLevel sl&&RecoveryWork.professionalNode(sl,target)
            &&sl.getBlockState(target).getBlock() instanceof RecoveryNodeBlock node)
            duration=dev.cyberspace.cyberware.NpcCyberware.workTicks(implantProfile(),RecoveryTiers.node(target,node).ticks());
        recoveryTicks+=20;if(recoveryTicks<duration)return false;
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
        if(level() instanceof net.minecraft.server.level.ServerLevel l&&MilitechSecurity.active(l,WorkshopLedger.get(l))&&SewerZone.playerArea(WorkshopLedger.get(l),position()))return false;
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
    String activityText(){return activity;}
    void activity(String value){if(!value.equals(activity)){activity=value;setCustomName(Component.literal(role.label+" · "+value));}}
    @Override protected InteractionResult mobInteract(Player player,InteractionHand hand){
        if(hand!=InteractionHand.MAIN_HAND)return InteractionResult.PASS;
        if(level().isClientSide)return InteractionResult.SUCCESS;
        if(!(player instanceof ServerPlayer p)||p.isCreative()||p.isSpectator())return InteractionResult.PASS;
        DistrictInboxService.meet(p,this);
        if(role==Role.NELA||role==Role.IVO){
            if(WorkshopLedger.get(p.serverLevel()).mapBound()){
                if(!FixerNet.open(p,role))p.sendSystemMessage(Component.literal(role.label+" no está atendiendo en su puesto."));
            }else MarketTerminalBlock.interactWorker(p,role);
        }else if(role==Role.VERA){
            if(WorkshopLedger.get(p.serverLevel()).mapBound()){
                if(!FixerNet.open(p,role))p.sendSystemMessage(Component.literal("Vera no está atendiendo en recepción."));
            }else HousingService.status(p);
        }else if(role==Role.MARA){
            if(WorkshopLedger.get(p.serverLevel()).mapBound()){
                if(!FixerNet.open(p))p.sendSystemMessage(Component.literal("Mara no está atendiendo en su puesto."));
            }else WorkshopTerminalBlock.interactFixer(p);
        }else{
            p.sendSystemMessage(Component.literal(role.label+" · "+activity));
            p.sendSystemMessage(Component.literal(serviceAdvice(role,WorkshopLedger.get((net.minecraft.server.level.ServerLevel)level()))));
            if(role==Role.TARO){
                if(WorkshopLedger.get(p.serverLevel()).mapBound()){
                    if(!FixerNet.open(p,role))p.sendSystemMessage(Component.literal("Taro no está atendiendo en el banco."));
                }else {DeliveryService.status(p);MechanicService.status(p);if(!p.isShiftKeyDown())EquipmentNet.open(p);}
            }
            if(role==Role.ADA)MechanicService.status(p);
        }
        return InteractionResult.CONSUME;
    }
    static String serviceAdvice(Role role,WorkshopLedger l){
        return switch(role){
            case VERA -> "H01: unidades 01–04 reservadas a residentes; 05–08 previstas para jugadores. "+(l.workHours()?"Consulta recepción":"Recepción cerrada")+". Subsidio inicial hasta N5; después renta de 420 cr por 15 días reales.";
            case ADA -> "Auxiliar W01: "+l.scrap()+" CH, "+l.electronics()+" EL, "+l.workshopKits()+" kits. "+(l.workHours()?"Consulta a Taro para fabricación":"Taller cerrado")+". No entrega bienes directamente.";
            case TARO -> "Receta: 2 chatarra + 1 electrónica por kit. Taller: "+l.scrap()+" CH, "+l.electronics()+" EL, "+l.workshopKits()+" kits. "+(!l.workHours()?"Cerrado":l.canProduce()?"Producción disponible":"Sin capacidad o insumos");
            case ROOK -> "Carga en tránsito: "+l.carrierScrap()+" CH, "+l.carrierElectronics()+" EL, "+l.carrierKits()+" kits. Entregas al taller y mercado.";
            case LIO -> "Chatarra: busca los nodos de recuperación del depósito. Carga reservada: "+l.collectorScrap()+".";
            case SIMA -> "Consulta /district resources: ubicación, nivel, rango, herramienta y tiempo. Electrónica: busca el nodo de recuperación del depósito. Carga reservada: "+l.collectorCargo()+".";
            default -> "Consulta el puesto de servicio correspondiente.";
        };
    }
    @Override public void addAdditionalSaveData(CompoundTag tag){super.addAdditionalSaveData(tag);tag.putString("WorkshopRole",role.name());tag.putLong("DistrictDangerUntil",dangerUntil);}
    @Override public void readAdditionalSaveData(CompoundTag tag){super.readAdditionalSaveData(tag);try{assign(Role.valueOf(tag.getString("WorkshopRole")));}catch(IllegalArgumentException ex){assign(Role.SIMA);}dangerUntil=tag.contains("DistrictDangerUntil")?tag.getLong("DistrictDangerUntil"):-1;}
}
