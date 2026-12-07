package dev.cyberspace.workshop;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** One funded kit moves from Bram to Niko, never a duplicate item stack. */
final class MetroKitFreight {
    static final String ID="pump_kit_freight";
    static final int WAGE=38, LABOR=22, RESERVE=160, MIN_WEAR=6;
    static final long CUSTODY=2L*WorkshopLedger.DAY;
    private boolean prepared,installedStock;
    private UUID owner;
    private long deadline;
    boolean prepared(){return prepared;}
    boolean stocked(){return installedStock;}
    UUID owner(){return owner;}
    boolean carrying(UUID id){return id!=null&&id.equals(owner);}
    boolean needs(MetroUtility pump){return !prepared&&!installedStock&&pump.wear()>=MIN_WEAR;}
    boolean prepare(MetroUtility pump){if(!needs(pump))return false;prepared=true;return true;}
    boolean pickup(UUID id,long now){
        if(!prepared||owner!=null||id==null)return false;owner=id;deadline=now+CUSTODY;return true;
    }
    boolean deliver(UUID id,long now){
        if(!prepared||installedStock||!carrying(id)||now>=deadline)return false;
        prepared=false;owner=null;deadline=0;installedStock=true;return true;
    }
    boolean release(UUID id){if(!carrying(id))return false;owner=null;deadline=0;return true;}
    boolean expire(long now){return owner!=null&&now>=deadline&&release(owner);}
    boolean consume(){if(!installedStock)return false;installedStock=false;return true;}
    String status(MetroUtility pump){
        return "Reserva de bombeo: "+(installedStock?"1 kit listo":prepared?(owner==null?"lote preparado en Fundición":"1 kit en tránsito"):needs(pump)?"solicitud de repuesto":"sin demanda todavía")+".";
    }
    CompoundTag save(){
        var t=new CompoundTag();t.putBoolean("Prepared",prepared);t.putBoolean("Stock",installedStock);
        if(owner!=null)t.putUUID("Owner",owner);t.putLong("Deadline",deadline);return t;
    }
    void load(CompoundTag t,long now){
        prepared=t.getBoolean("Prepared");installedStock=t.getBoolean("Stock");
        owner=t.hasUUID("Owner")?t.getUUID("Owner"):null;deadline=t.getLong("Deadline");
        if(prepared&&installedStock||owner!=null&&(!prepared||deadline<=0||deadline>now+CUSTODY)||owner==null&&deadline!=0)throw new IllegalStateException("Invalid pump kit freight");
        expire(now);
    }
    static LinkMissionGuide.Objective objective(WorkshopLedger l,UUID id){
        var c=l.metroKitFreight;if(!l.metroEnabled()||!l.welcomeEnabled(id)||!c.carrying(id))return null;
        return new LinkMissionGuide.Objective(ID,"Repuesto de bombeo","Entrega el kit sellado a Niko · /district metro kits deliver",MetroUtility.PUMP,Math.max(0,(c.deadline-l.activeTicks())/20),"s activos");
    }
    static int execute(ServerPlayer p,String action){
        var l=WorkshopLedger.get(p.serverLevel());var id=p.getUUID();
        if(!l.metroEnabled()||!DistrictTalentRuntime.eligible(p))return msg(p,"Red cerrada.",false);
        if(action==null||action.isBlank()||action.equals("status"))return msg(p,l.metroKitFreight.status(l.metroUtility)+" · Bram: /district metro kits pickup · Niko: /district metro kits deliver · retorno en Bram.",true);
        boolean ok=switch(action){
            case "pickup"->MetroLife.staffed(p,MetroFoundryService.BENCH)&&l.pickupPumpKit(id);
            case "deliver"->MetroLife.staffed(p,MetroUtility.PUMP)&&l.deliverPumpKit(id);
            case "return"->MetroLife.staffed(p,MetroFoundryService.BENCH)&&l.returnPumpKit(id);
            default->false;
        };
        return msg(p,ok?"Custodia de repuesto confirmada. Consulta District Link.":"No hay operación válida: puesto, turno, demanda, especialidad, caja o cupo.",ok);
    }
    private static int msg(ServerPlayer p,String s,boolean ok){p.sendSystemMessage(Component.literal(s));return ok?1:0;}
}
