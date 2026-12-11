package dev.cyberspace.workshop;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/** Water stays in one inventory: central reserve, sealed shipment, local shelf or consumption. */
final class MetroNeighborhoodWater {
    static final int CAP=4,PACK=2,WHOLESALE=3,PRICE=8,CENTRAL_RESERVE=6;
    static final long CUSTODY=2L*WorkshopLedger.DAY;
    static final BlockPos ORIGIN=MetroUtility.PUMP;
    static int reserve(WorkshopLedger l){return MetroWalkway.RESERVE+(2-l.metroWalkway.completed())*MetroWalkway.PAY;}
    enum Route {
        BRIDGE("puente","Bajo Puente",MetroDistrict.p(-266,-110),22,"Asha"),
        COURT("ventilacion","Ventilación",MetroDistrict.p(-75,-105),16,"Yun");
        final String key,label,attendant;final BlockPos terminal;final int wage;
        Route(String key,String label,BlockPos terminal,int wage,String attendant){this.key=key;this.label=label;this.terminal=terminal;this.wage=wage;this.attendant=attendant;}
        int cost(){return PACK*WHOLESALE+wage;}
    }
    enum Visit {
        ELOISA("CIV_CLINIC",Route.BRIDGE,7600,MetroDistrict.p(-266,-109)),
        NEREA("TRIAGE_CIVIL",Route.BRIDGE,10800,MetroDistrict.p(-266,-109)),
        MAEL("CIV_COURT",Route.COURT,8400,MetroDistrict.p(-75,-104));
        final String employee;final Route route;final int start;final BlockPos queue;
        Visit(String employee,Route route,int start,BlockPos queue){this.employee=employee;this.route=route;this.start=start;this.queue=queue;}
    }
    record Shipment(UUID owner,long deadline){}
    private final int[] stock=new int[Route.values().length];
    private final Shipment[] lots=new Shipment[Route.values().length];
    private long day=-1;
    private int served,shortage,previousServed,previousShortage;
    int stock(Route r){return stock[r.ordinal()];}
    Shipment shipment(Route r){return lots[r.ordinal()];}
    boolean needs(Route r){return shipment(r)==null&&stock(r)<=CAP-PACK;}
    Route custody(UUID id){if(id!=null)for(var r:Route.values()){var s=shipment(r);if(s!=null&&id.equals(s.owner()))return r;}return null;}
    boolean carrying(UUID id){return custody(id)!=null;}
    boolean prepare(Route r){if(!needs(r))return false;lots[r.ordinal()]=new Shipment(null,0);return true;}
    boolean pickup(Route r,UUID id,long now){
        var s=shipment(r);if(id==null||s==null||s.owner()!=null||carrying(id)||now<0||now>Long.MAX_VALUE-CUSTODY)return false;
        lots[r.ordinal()]=new Shipment(id,now+CUSTODY);return true;
    }
    boolean deliver(Route r,UUID id,long now){
        if(r==null||id==null||custody(id)!=r||now>=shipment(r).deadline()||stock(r)+PACK>CAP)return false;
        stock[r.ordinal()]+=PACK;lots[r.ordinal()]=null;return true;
    }
    boolean release(UUID id){var r=custody(id);if(r==null)return false;lots[r.ordinal()]=new Shipment(null,0);return true;}
    boolean expire(long now){boolean changed=false;for(var r:Route.values()){var s=shipment(r);if(s!=null&&s.owner()!=null&&now>=s.deadline())changed|=release(s.owner());}return changed;}
    boolean consume(Route r){if(stock(r)==0)return false;stock[r.ordinal()]--;return true;}
    boolean beginDay(long n){if(n==day)return false;if(n<day)throw new IllegalStateException("Invalid neighborhood day");previousServed=served;previousShortage=shortage;served=shortage=0;day=n;return true;}
    private static int bit(Visit v){return 1<<v.ordinal();}
    Visit due(String employee,long now){
        if(day!=now/WorkshopLedger.DAY)return null;long t=now%WorkshopLedger.DAY;
        for(var v:Visit.values())if(v.employee.equals(employee)&&(served&bit(v))==0&&t>=v.start&&t<v.start+1200)return v;
        return null;
    }
    /** Only a resident actually at the staffed kiosk can register demand; an unloaded NPC is not a shortage. */
    boolean observe(Visit v,long now){
        if(v==null||due(v.employee,now)!=v)return false;
        int b=bit(v);
        if(!consume(v.route)){if((shortage&b)!=0)return false;shortage|=b;return true;}
        served|=b;shortage&=~b;return true;
    }
    int count(Route r,int mask){int n=0;for(var v:Visit.values())if(v.route==r&&(mask&bit(v))!=0)n++;return n;}
    int served(Route r){return count(r,served);}
    int shortage(Route r){return count(r,shortage);}
    int previousShortage(Route r){return count(r,previousShortage);}
    int previousServed(Route r){return count(r,previousServed);}
    String residentStatus(String employee,long now){
        if(day!=now/WorkshopLedger.DAY)return "";
        for(var v:Visit.values())if(v.employee.equals(employee)){
            int b=bit(v);
            if((served&b)!=0)return "Hoy conseguí agua con "+v.route.attendant+".";
            if((shortage&b)!=0)return "Fui al puesto de "+v.route.attendant+", pero no quedaba agua. "+(due(employee,now)==v?"Aún puedo esperar un reparto.":"Volveré en el próximo turno.");
            if(due(employee,now)==v)return "Voy a buscar agua al puesto de "+v.route.attendant+".";
        }
        return "";
    }
    String status(Route r){
        var s=shipment(r);
        return r.label+" · agua "+stock(r)+"/"+CAP+" · atendidos hoy "+served(r)+" · espera observada "+shortage(r)+" · ayer "+previousServed(r)+" atendidos / "+previousShortage(r)+" sin agua · "+(s==null?"sin lote":s.owner()==null?"lote preparado":"lote en tránsito")+" · venta "+PRICE+" cr.";
    }
    CompoundTag save(){
        var t=new CompoundTag();t.putIntArray("Stock",stock);t.putLong("Day",day);t.putInt("Served",served);t.putInt("Shortage",shortage);t.putInt("PreviousServed",previousServed);t.putInt("PreviousShortage",previousShortage);
        var rows=new CompoundTag();for(var r:Route.values()){var s=shipment(r);if(s!=null){var row=new CompoundTag();if(s.owner()!=null)row.putUUID("Owner",s.owner());row.putLong("Deadline",s.deadline());rows.put(r.name(),row);}}t.put("Lots",rows);return t;
    }
    void load(CompoundTag t,long now){
        var a=t.getIntArray("Stock");if(a.length!=stock.length||java.util.Arrays.stream(a).anyMatch(x->x<0||x>CAP))throw new IllegalStateException("Invalid neighborhood stock");System.arraycopy(a,0,stock,0,a.length);
        day=t.getLong("Day");served=t.getInt("Served");shortage=t.getInt("Shortage");previousServed=t.getInt("PreviousServed");previousShortage=t.getInt("PreviousShortage");int mask=(1<<Visit.values().length)-1;
        if(day< -1||day>now/WorkshopLedger.DAY||((served|shortage|previousServed|previousShortage)&~mask)!=0||(served&shortage)!=0||(previousServed&previousShortage)!=0||day<0&&(served|shortage|previousServed|previousShortage)!=0)throw new IllegalStateException("Invalid neighborhood visits");
        java.util.Arrays.fill(lots,null);var rows=t.getCompound("Lots");var owners=new java.util.HashSet<UUID>();
        for(String key:rows.getAllKeys()){var r=Route.valueOf(key);var row=rows.getCompound(key);UUID id=row.hasUUID("Owner")?row.getUUID("Owner"):null;long deadline=row.getLong("Deadline");if(stock(r)+PACK>CAP||id==null&&deadline!=0||id!=null&&(!owners.add(id)||deadline<=0||deadline>now+CUSTODY))throw new IllegalStateException("Invalid neighborhood shipment");lots[r.ordinal()]=new Shipment(id,deadline);}
        expire(now);
    }
    void validateParticipants(WorkshopLedger l){
        for(var r:Route.values()){var s=shipment(r);if(s!=null&&s.owner()!=null&&(!DistrictStory.eligible(l,s.owner())||!l.specialist(s.owner(),WorkshopLedger.Profession.LOGISTICS)||l.metroExport.carrying(s.owner())||l.metroTrauma.carrying(s.owner())||!l.ordinaryReservationFree(s.owner())))throw new IllegalStateException("Invalid neighborhood carrier");}
    }
    static LinkMissionGuide.Objective objective(WorkshopLedger l,UUID id){
        var w=l.metroNeighborhoodWater;var r=w.custody(id);if(!l.metroEnabled()||!l.welcomeEnabled(id)||r==null)return null;
        return new LinkMissionGuide.Objective("neighborhood_water","Agua vecinal · "+r.label,"Entrega dos botellas selladas con "+r.attendant,r.terminal,Math.max(0,(w.shipment(r).deadline()-l.activeTicks())/20),"s activos");
    }
}
