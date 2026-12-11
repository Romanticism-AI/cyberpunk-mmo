package dev.cyberspace.workshop;

import java.util.HashMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/** Corporate walk-in stabilization; no teleportation, insurance or automatic rescue. */
final class MetroTrauma {
    static final BlockPos DESK=MetroDistrict.p(338,-230),BENCH=MetroDistrict.p(338,-239),ORIGIN=MetroRecovery.ORIGIN,SCALE=MetroRecovery.EAST_SCALE;
    static final int CAPITAL=220,RESERVE=60,CAP=6,PACK=4,IMPORT_UNIT=10,FREIGHT_PAY=32,IMPORT_COST=PACK*IMPORT_UNIT+FREIGHT_PAY,
        PREP_PACK=2,PREP_PAY=12,PRICE=65;
    static final long CUSTODY=2L*WorkshopLedger.DAY;
    static final float HEAL=6f;
    private int funds=CAPITAL,raw,ready;
    private boolean prepared,checked;
    private UUID carrier;
    private long deadline;
    private final HashMap<UUID,Long> treated=new HashMap<>();
    int funds(){return funds;} int raw(){return raw;} int ready(){return ready;}
    boolean prepared(){return prepared;} boolean checked(){return checked;}
    UUID carrier(){return carrier;} long deadline(){return deadline;}
    boolean carrying(UUID id){return id!=null&&id.equals(carrier);}
    boolean needs(){return !prepared&&raw+ready<=CAP-PACK&&funds>=RESERVE+IMPORT_COST+2*PREP_PAY;}
    boolean available(){return carrier==null&&(prepared||needs());}
    boolean pickup(UUID id,long now){
        if(id==null||now<0||now>Long.MAX_VALUE-CUSTODY||!available())return false;
        if(!prepared){funds-=IMPORT_COST;prepared=true;}
        carrier=id;deadline=now+CUSTODY;checked=false;return true;
    }
    boolean weigh(UUID id,long now){if(!carrying(id)||checked||now>=deadline)return false;checked=true;return true;}
    boolean deliver(UUID id,long now){
        if(!carrying(id)||!checked||now>=deadline||raw+ready+PACK>CAP)return false;
        raw+=PACK;prepared=false;checked=false;carrier=null;deadline=0;return true;
    }
    boolean release(UUID id){if(!carrying(id))return false;carrier=null;deadline=0;checked=false;return true;}
    boolean expire(long now){return carrier!=null&&now>=deadline&&release(carrier);}
    boolean canPrepare(){return raw>=PREP_PACK&&funds>=PREP_PAY+RESERVE;}
    boolean prepare(){if(!canPrepare())return false;raw-=PREP_PACK;ready+=PREP_PACK;funds-=PREP_PAY;return true;}
    boolean canTreat(UUID id,long now){return id!=null&&now>=0&&ready>0&&funds<=Integer.MAX_VALUE-PRICE&&treated.getOrDefault(id,-1L)<now/WorkshopLedger.DAY;}
    boolean treat(UUID id,long now){if(!canTreat(id,now))return false;ready--;funds+=PRICE;treated.put(id,now/WorkshopLedger.DAY);return true;}
    boolean prune(long now){return treated.values().removeIf(day->day<now/WorkshopLedger.DAY);}
    String status(){return "Trauma Team · paquetes por preparar "+raw+" · listos "+ready+"/"+CAP+" · "+(prepared?(carrier==null?"lote reservado en Puerto Seco":"lote en tránsito"):"sin consignación")+" · caja corporativa "+funds+" cr. Estabilización "+PRICE+" cr, una por día activo; no incluye rescate.";}
    CompoundTag save(){
        var t=new CompoundTag();t.putInt("Funds",funds);t.putInt("Raw",raw);t.putInt("Ready",ready);
        t.putBoolean("Prepared",prepared);t.putBoolean("Checked",checked);if(carrier!=null)t.putUUID("Carrier",carrier);t.putLong("Deadline",deadline);
        var rows=new CompoundTag();treated.forEach((id,day)->rows.putLong(id.toString(),day));t.put("Treated",rows);return t;
    }
    void load(CompoundTag t,long now){
        funds=t.getInt("Funds");raw=t.getInt("Raw");ready=t.getInt("Ready");prepared=t.getBoolean("Prepared");checked=t.getBoolean("Checked");
        carrier=t.hasUUID("Carrier")?t.getUUID("Carrier"):null;deadline=t.getLong("Deadline");treated.clear();
        if(funds<0||raw<0||ready<0||raw>CAP||ready>CAP||raw+ready+(prepared?PACK:0)>CAP||carrier!=null&&(!prepared||deadline<=0||deadline>now+CUSTODY)||carrier==null&&(deadline!=0||checked))throw new IllegalStateException("Invalid Trauma Team inventory");
        var rows=t.getCompound("Treated");for(String key:rows.getAllKeys()){long day=rows.getLong(key);if(day<0||day>now/WorkshopLedger.DAY)throw new IllegalStateException("Invalid treatment day");if(day==now/WorkshopLedger.DAY)treated.put(UUID.fromString(key),day);}
        expire(now);
    }
    void validateParticipants(WorkshopLedger l){
        if(carrier!=null&&(!DistrictStory.eligible(l,carrier)||!l.specialist(carrier,WorkshopLedger.Profession.LOGISTICS)||l.metroExport.carrying(carrier)||!l.ordinaryReservationFree(carrier)))throw new IllegalStateException("Invalid Trauma Team carrier");
    }
    static LinkMissionGuide.Objective objective(WorkshopLedger l,UUID id){
        var t=l.metroTrauma;if(!l.metroEnabled()||!l.welcomeEnabled(id)||!t.carrying(id))return null;
        return new LinkMissionGuide.Objective("trauma_freight","Trauma Team · suministros",t.checked?"Entrega a Nadia en recepción corporativa":"Registra el lote en báscula este",t.checked?DESK:SCALE,Math.max(0,(t.deadline-l.activeTicks())/20),"s activos");
    }
}
