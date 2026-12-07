package dev.cyberspace.workshop;

import java.util.UUID;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;

/** Persistent collective restoration of a sealed hydraulic depot, independent of personal story replay. */
final class MetroMicrozones {
    static final String ID="story:regulation_gallery";
    static final BlockPos SURVEY=MetroDistrict.p(79,-166), WATER=MetroDistrict.p(79,-177);
    static final int CAP=4, PACK=2, WAGE=20;
    static final long CUSTODY=2L*WorkshopLedger.DAY;
    private UUID surveyor,courier,mechanic,waterCarrier;
    private boolean prepared;
    private long deadline;
    private int stock;
    boolean open(){return mechanic!=null;}
    boolean surveyed(){return surveyor!=null;}
    boolean supplied(){return courier!=null;}
    UUID waterCarrier(){return waterCarrier;}
    boolean carrying(UUID id){return id!=null&&id.equals(waterCarrier);}
    boolean prepared(){return prepared;}
    int stock(){return stock;}
    boolean needsWater(){return open()&&!prepared&&stock<=CAP-PACK;}
    boolean inspect(UUID id){if(id==null||surveyed())return false;surveyor=id;return true;}
    boolean supplied(UUID id){if(!surveyed()||supplied()||id==null||id.equals(surveyor))return false;courier=id;return true;}
    boolean repaired(UUID id){if(!supplied()||open()||id==null||id.equals(surveyor)||id.equals(courier))return false;mechanic=id;return true;}
    boolean prepare(){if(!needsWater())return false;prepared=true;return true;}
    boolean pickup(UUID id,long now){if(id==null||!prepared||waterCarrier!=null)return false;waterCarrier=id;deadline=now+CUSTODY;return true;}
    boolean deliver(UUID id,long now){if(!carrying(id)||!prepared||now>=deadline||stock+PACK>CAP)return false;stock+=PACK;prepared=false;waterCarrier=null;deadline=0;return true;}
    boolean release(UUID id){if(!carrying(id))return false;waterCarrier=null;deadline=0;return true;}
    boolean expire(long now){return waterCarrier!=null&&now>=deadline&&release(waterCarrier);}
    boolean consume(){if(!open()||stock==0)return false;stock--;return true;}
    String status(){return "Galería de Regulación · "+(open()?"abierta · agua "+stock+"/"+CAP+(prepared?" · lote "+(waterCarrier==null?"en bombeo":"en tránsito"):""):!surveyed()?"clausurada: inspección de un recolector pendiente":!supplied()?"inspeccionada: entrega un repuesto de Fundición a Niko":"repuesto recibido: mecánico R2 debe reparar bombeo con el kit local");}
    static List<BlockPos> gate(){var a=new java.util.ArrayList<BlockPos>();for(int x=78;x<=80;x++)for(int y=65;y<=68;y++)a.add(new BlockPos(x,y,-169));return List.copyOf(a);}
    static String validate(ServerLevel l,boolean open){
        if(!MetroLife.fixture(l,SURVEY)||!MetroLife.fixture(l,WATER)||!DistrictMap.walkable(l,SURVEY.south())||!DistrictMap.walkable(l,WATER.south()))return "Galería: falta terminal o acceso";
        for(var p:gate())if(!l.hasChunkAt(p)||!(open?l.getBlockState(p).isAir():l.getBlockState(p).is(Blocks.IRON_BLOCK)))return "Galería: portón incorrecto";
        return null;
    }
    static boolean reconcile(ServerLevel l,boolean open){
        if(!open)return false;
        var cells=gate();if(cells.stream().anyMatch(p->!l.hasChunkAt(p)||!(l.getBlockState(p).isAir()||l.getBlockState(p).is(Blocks.IRON_BLOCK))))return false;
        for(var p:cells)if(!l.getBlockState(p).isAir())l.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState());
        return true;
    }
    static LinkMissionGuide.Objective objective(WorkshopLedger l,UUID id){
        var m=l.metroMicrozones;
        if(!l.metroEnabled()||!DistrictStory.eligible(l,id))return null;
        if(m.carrying(id))return new LinkMissionGuide.Objective("gallery_water","Reserva hidráulica · reparto","Entrega dos aguas en la Galería",WATER,Math.max(0,(m.deadline-l.activeTicks())/20),"s activos");
        if(m.open())return null;
        var skill=l.welcome.focus(id);
        if(!m.surveyed()&&skill==WorkshopLedger.Profession.RECOVERY)return new LinkMissionGuide.Objective(ID,"Galería · diagnóstico","Inspecciona el portón con Lázaro",SURVEY,-1,"");
        if(m.surveyed()&&!m.supplied()&&skill==WorkshopLedger.Profession.LOGISTICS)return new LinkMissionGuide.Objective(ID,"Galería · repuesto","Bram: entrega el siguiente repuesto de bombeo",MetroFoundryService.BENCH,-1,"");
        if(m.supplied()&&skill==WorkshopLedger.Profession.MECHANIC)return new LinkMissionGuide.Objective(ID,"Galería · puesta en marcha","Repara la bomba con su repuesto local (R2)",MetroUtility.PUMP,-1,"");
        return null;
    }
    static int execute(ServerPlayer p,String action){
        var l=WorkshopLedger.get(p.serverLevel());var id=p.getUUID();var m=l.metroMicrozones;
        if(!l.metroEnabled()||!DistrictTalentRuntime.eligible(p))return msg(p,"Red cerrada.",false);
        if(action==null||action.isBlank()||action.equals("status"))return msg(p,m.status()+" · /district metro gallery inspect|pickup|deliver|return|buy",true);
        if(action.equals("buy")){
            if(!MetroLife.staffed(p,WATER)||!m.open())return msg(p,"La reserva no atiende todavía.",false);
            var result=l.buyGalleryWater(id,p.getInventory(),36);return msg(p,"Reserva hidráulica · "+result,result==WorkshopLedger.Trade.BOUGHT);
        }
        boolean ok=switch(action){
            case "inspect"->MetroLife.staffed(p,SURVEY)&&l.inspectGallery(id);
            case "pickup"->MetroLife.staffed(p,MetroUtility.PUMP)&&l.pickupGalleryWater(id);
            case "deliver"->m.open()&&MetroLife.staffed(p,WATER)&&l.deliverGalleryWater(id);
            case "return"->MetroLife.staffed(p,MetroUtility.PUMP)&&l.returnGalleryWater(id);
            default->false;
        };
        return msg(p,ok?m.status():"Operación rechazada: comprueba oficio, turno, acceso, existencias y custodia.",ok);
    }
    private static int msg(ServerPlayer p,String s,boolean ok){p.sendSystemMessage(Component.literal(s));return ok?1:0;}
    CompoundTag save(){var t=new CompoundTag();if(surveyor!=null)t.putUUID("Surveyor",surveyor);if(courier!=null)t.putUUID("Courier",courier);if(mechanic!=null)t.putUUID("Mechanic",mechanic);if(waterCarrier!=null)t.putUUID("WaterCarrier",waterCarrier);t.putBoolean("Prepared",prepared);t.putLong("Deadline",deadline);t.putInt("Stock",stock);return t;}
    private static UUID id(CompoundTag t,String k){return t.hasUUID(k)?t.getUUID(k):null;}
    void load(CompoundTag t,long now){
        surveyor=id(t,"Surveyor");courier=id(t,"Courier");mechanic=id(t,"Mechanic");waterCarrier=id(t,"WaterCarrier");prepared=t.getBoolean("Prepared");deadline=t.getLong("Deadline");stock=t.getInt("Stock");
        if(courier!=null&&(surveyor==null||courier.equals(surveyor))||mechanic!=null&&(courier==null||mechanic.equals(courier)||mechanic.equals(surveyor))||stock<0||stock>CAP||!open()&&(stock!=0||prepared)||prepared&&stock+PACK>CAP||waterCarrier!=null&&(!prepared||deadline<=0||deadline>now+CUSTODY)||waterCarrier==null&&deadline!=0)throw new IllegalStateException("Invalid gallery registry");
        expire(now);
    }
    void validateParticipants(WorkshopLedger l){
        if(surveyor!=null&&!l.specialist(surveyor,WorkshopLedger.Profession.RECOVERY)||courier!=null&&!l.specialist(courier,WorkshopLedger.Profession.LOGISTICS)||mechanic!=null&&!l.specialist(mechanic,WorkshopLedger.Profession.MECHANIC)||waterCarrier!=null&&(!l.specialist(waterCarrier,WorkshopLedger.Profession.LOGISTICS)||!l.welcomeEnabled(waterCarrier)||l.activeDelivery(waterCarrier)!=null||l.metroKitFreight.carrying(waterCarrier)||l.metroMeals.carrying(waterCarrier)||l.metroRecovery.carrying(waterCarrier)||l.metroCollective.carrying(waterCarrier)))throw new IllegalStateException("Invalid gallery participants");
    }
}
