package dev.cyberspace.workshop;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** A real surplus consignment sold to an abstract outside buyer only on physical delivery. */
final class MetroExport {
    static final String ID="foundry_export";
    static final BlockPos ORIGIN=MetroFoundryService.BENCH,SCALE=MetroRecovery.EAST_SCALE,DEST=MetroRecovery.ORIGIN;
    static final int PACK=2,LOCAL_RESERVE=2,EXTERNAL_PRICE=180,WAGE=32,NET=EXTERNAL_PRICE-WAGE;
    static final long CUSTODY=2L*WorkshopLedger.DAY;
    private boolean prepared,checked;
    private UUID owner;
    private long deadline,lastDeliveryDay=-1;
    boolean prepared(){return prepared;}
    boolean checked(){return checked;}
    UUID owner(){return owner;}
    long deadline(){return deadline;}
    long lastDeliveryDay(){return lastDeliveryDay;}
    boolean carrying(UUID id){return id!=null&&id.equals(owner);}
    boolean available(long now){return now>=0&&now<=Long.MAX_VALUE-CUSTODY&&now/WorkshopLedger.DAY>lastDeliveryDay&&owner==null;}
    boolean canPrepare(int kits,long now){return !prepared&&available(now)&&kits>=LOCAL_RESERVE+PACK;}
    boolean prepare(int kits,long now){if(!canPrepare(kits,now))return false;prepared=true;return true;}
    boolean pickup(UUID id,long now){
        if(id==null||!prepared||!available(now)||now>Long.MAX_VALUE-CUSTODY)return false;
        owner=id;deadline=now+CUSTODY;checked=false;return true;
    }
    boolean inspect(UUID id,long now){if(!carrying(id)||checked||now>=deadline||now<0)return false;checked=true;return true;}
    boolean deliver(UUID id,long now){
        if(!carrying(id)||!checked||now>=deadline||now<0||now/WorkshopLedger.DAY<=lastDeliveryDay)return false;
        lastDeliveryDay=now/WorkshopLedger.DAY;owner=null;deadline=0;prepared=false;checked=false;return true;
    }
    boolean release(UUID id){if(!carrying(id))return false;owner=null;deadline=0;checked=false;return true;}
    boolean expire(long now){return owner!=null&&now>=deadline&&release(owner);}
    String status(WorkshopLedger l){
        if(prepared)return "Exportación · "+PACK+" kits "+(owner==null?"en consignación":"en tránsito")+". "+WAGE+" cr al entregar.";
        if(l.activeTicks()/WorkshopLedger.DAY<=lastDeliveryDay)return "Exportación · contrato externo de hoy liquidado.";
        return "Exportación · "+(canPrepare(l.metroFoundry.kits(),l.activeTicks())?"excedente disponible":"requiere 4 kits, conserva 2 locales")+".";
    }
    CompoundTag save(){
        var t=new CompoundTag();t.putBoolean("Prepared",prepared);t.putBoolean("Checked",checked);
        if(owner!=null)t.putUUID("Owner",owner);t.putLong("Deadline",deadline);t.putLong("LastDeliveryDay",lastDeliveryDay);return t;
    }
    void load(CompoundTag t,long now){
        prepared=t.getBoolean("Prepared");checked=t.getBoolean("Checked");owner=t.hasUUID("Owner")?t.getUUID("Owner"):null;
        deadline=t.getLong("Deadline");lastDeliveryDay=t.contains("LastDeliveryDay")?t.getLong("LastDeliveryDay"):-1;
        if(lastDeliveryDay< -1||lastDeliveryDay>now/WorkshopLedger.DAY||prepared&&lastDeliveryDay==now/WorkshopLedger.DAY||
           owner!=null&&(!prepared||deadline<=0||deadline>now+CUSTODY)||owner==null&&(checked||deadline!=0))
            throw new IllegalStateException("Invalid foundry export custody");
        expire(now);
    }
    void validateParticipants(WorkshopLedger l){
        if(owner!=null&&(!DistrictStory.eligible(l,owner)||!l.specialist(owner,WorkshopLedger.Profession.LOGISTICS)||!l.ordinaryReservationFree(owner)))
            throw new IllegalStateException("Invalid export carrier");
    }
    static LinkMissionGuide.Objective objective(WorkshopLedger l,UUID id){
        var e=l.metroExport;if(!l.metroEnabled()||!l.welcomeEnabled(id)||!e.carrying(id))return null;
        return new LinkMissionGuide.Objective(ID,"Exportación industrial · 2 kits",e.checked?"Entrega a Ciro en Puerto Seco":"Registra el manifiesto en báscula este",e.checked?DEST:SCALE,Math.max(0,(e.deadline-l.activeTicks())/20),"s activos");
    }
    static int execute(ServerPlayer p,String action){
        var l=WorkshopLedger.get(p.serverLevel());var id=p.getUUID();
        if(!l.metroEnabled()||!DistrictTalentRuntime.eligible(p))return msg(p,"Ruta cerrada.",false);
        if(action==null||action.isBlank()||"status".equals(action)){
            var o=objective(l,id);
            return msg(p,o==null?l.metroExport.status(l)+" Bram: /district metro export pickup.":o.action()+" · "+o.target().toShortString()+" · "+o.seconds()+" s activos.",true);
        }
        boolean ok=switch(action){
            case "pickup"->MetroLife.staffed(p,ORIGIN)&&l.pickupFoundryExport(id);
            case "inspect"->MetroLife.at(p,SCALE)&&l.inspectFoundryExport(id);
            case "deliver"->MetroLife.staffed(p,DEST)&&l.deliverFoundryExport(id);
            case "return"->MetroLife.staffed(p,ORIGIN)&&l.returnFoundryExport(id);
            default->false;
        };
        return msg(p,ok?"Exportación · "+action+" confirmado. Consulta District Link.":"Comprueba custodia, destino, horario y estado del manifiesto.",ok);
    }
    private static int msg(ServerPlayer p,String s,boolean ok){p.sendSystemMessage(Component.literal(s));return ok?1:0;}
}
