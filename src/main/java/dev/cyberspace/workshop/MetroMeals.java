package dev.cyberspace.workshop;
import java.util.UUID;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/** Rations physically purchased at the central kitchen and distributed to industrial canteens. */
final class MetroMeals {
    static final int CAP=6,PACK=4,WHOLESALE=3;
    static final long CUSTODY=2L*WorkshopLedger.DAY;
    enum Route {
        FOUNDRY("fundicion","Comedor de Fundición",new BlockPos(352,65,312),22),
        DOCK("puerto","Comedor de Puerto Seco",new BlockPos(480,65,112),26),
        CALDERAS("calderas","Comedor de Calderas",new BlockPos(-369,65,110),24);
        final String key,label;final BlockPos terminal;final int wage;
        Route(String key,String label,BlockPos terminal,int wage){this.key=key;this.label=label;this.terminal=terminal;this.wage=wage;}
    }
    /** Independent specialty shelf. It never reserves or displaces a four-ration shipment. */
    static final int SPECIAL_CAP=2, SPECIAL_RESERVE=60;
    enum Specialty {
        RAT("Brocheta de rata",9,12), BAT("Brocheta de murciélago",32,42);
        final String label;final int purchase,retail;
        Specialty(String label,int purchase,int retail){this.label=label;this.purchase=purchase;this.retail=retail;}
        net.minecraft.world.item.Item item(){return this==RAT?WorkshopContent.RAT_SKEWER.get():WorkshopContent.BAT_SKEWER.get();}
    }
    static Specialty specialty(Route r){return r==Route.DOCK?Specialty.BAT:Specialty.RAT;}
    static String attendant(Route r){return switch(r){case FOUNDRY->"Eda";case DOCK->"Milo";case CALDERAS->"Luma";};}
    private final int[] specialtyStock=new int[Route.values().length];
    int specialtyStock(Route r){return specialtyStock[r.ordinal()];}
    boolean stockSpecialty(Route r){if(r==null||specialtyStock(r)>=SPECIAL_CAP)return false;specialtyStock[r.ordinal()]++;return true;}
    boolean consumeSpecialty(Route r){if(r==null||specialtyStock(r)<=0)return false;specialtyStock[r.ordinal()]--;return true;}
    String specialtyStatus(Route r){var s=specialty(r);return s.label+" "+specialtyStock(r)+"/"+SPECIAL_CAP+" · compra al cocinero "+s.purchase+" cr · venta "+s.retail+" cr";}
    enum Break {
        RHEA("FOUNDRY_SHIFT",Route.FOUNDRY,8000),BRAM("FOUNDRY_BENCH",Route.FOUNDRY,10600),
        CIRO("IMPORT_DISPATCH",Route.DOCK,8200),LEON("WORKS_EAST",Route.DOCK,11000),
        TESS("CAL_TRADE",Route.CALDERAS,8000),SIMON("CAL_PORTER",Route.CALDERAS,10600),BASTIAN("CIV_CAL",Route.CALDERAS,13200);
        final String employee;final Route route;final int start;
        Break(String employee,Route route,int start){this.employee=employee;this.route=route;this.start=start;}
        BlockPos seat(){return route.terminal.south();}
    }
    record Shipment(UUID owner,long deadline){}
    private final int[] stock=new int[Route.values().length];
    private final Shipment[] shipments=new Shipment[Route.values().length];
    private long mealDay=-1;
    private int servedMask,missedMask,observedMask;
    int stock(Route r){return stock[r.ordinal()];}
    Shipment shipment(Route r){return shipments[r.ordinal()];}
    boolean needs(Route r){return stock(r)<=CAP-PACK&&shipment(r)==null;}
    boolean procure(Route r){if(!needs(r))return false;shipments[r.ordinal()]=new Shipment(null,0);return true;}
    Route custody(UUID id){if(id!=null)for(var r:Route.values()){var s=shipment(r);if(s!=null&&id.equals(s.owner))return r;}return null;}
    boolean carrying(UUID id){return custody(id)!=null;}
    boolean pickup(Route r,UUID id,long now){
        var s=shipment(r);if(id==null||s==null||s.owner!=null||carrying(id))return false;
        shipments[r.ordinal()]=new Shipment(id,now+CUSTODY);return true;
    }
    boolean deliver(Route r,UUID id,long now){
        if(custody(id)!=r)return false;var s=shipment(r);
        if(now>=s.deadline||stock(r)+PACK>CAP)return false;
        stock[r.ordinal()]+=PACK;shipments[r.ordinal()]=null;return true;
    }
    boolean release(UUID id){var r=custody(id);if(r==null)return false;shipments[r.ordinal()]=new Shipment(null,0);return true;}
    boolean expire(long now){boolean changed=false;for(var r:Route.values()){var s=shipment(r);if(s!=null&&s.owner!=null&&now>=s.deadline)changed|=release(s.owner);}return changed;}
    int restitutionRoom(Route r){return Math.max(0,CAP-stock(r)-(shipment(r)==null?0:PACK));}
    boolean restitute(Route r,int n){if(n<1||n>restitutionRoom(r))return false;stock[r.ordinal()]+=n;return true;}
    boolean consume(Route r){return consume(r,1);}
    boolean consume(Route r,int quantity){if(r==null||quantity<1||stock(r)<quantity)return false;stock[r.ordinal()]-=quantity;return true;}
    private static int mask(){return (1<<Break.values().length)-1;}
    static long diners(Route r){return Arrays.stream(Break.values()).filter(b->b.route==r).count();}
    boolean marketShortage(long now){long t=now%WorkshopLedger.DAY;return t>=6000&&t<15000&&stock(Route.CALDERAS)<=1;}
    boolean beginDay(long day){
        if(day==mealDay)return false;
        if(day<mealDay)throw new IllegalStateException("Invalid meal clock");
        missedMask=mealDay<0?0:observedMask&~servedMask;servedMask=observedMask=0;mealDay=day;return true;
    }
    Break due(String employee,long now){
        if(mealDay!=now/WorkshopLedger.DAY)return null;long t=now%WorkshopLedger.DAY;
        for(var b:Break.values())if(b.employee.equals(employee)&&(servedMask&(1<<b.ordinal()))==0&&t>=b.start&&t<b.start+1200)return b;
        return null;
    }
    boolean observe(Break b,long now){if(b==null||due(b.employee,now)!=b)return false;int bit=1<<b.ordinal();if((observedMask&bit)!=0)return false;observedMask|=bit;return true;}
    boolean serve(Break b,long now){if(b==null||due(b.employee,now)!=b||!consume(b.route)&&!consumeSpecialty(b.route))return false;int bit=1<<b.ordinal();servedMask|=bit;observedMask|=bit;return true;}
    int served(Route r){int n=0;for(var b:Break.values())if(b.route==r&&(servedMask&(1<<b.ordinal()))!=0)n++;return n;}
    int missed(Route r){int n=0;for(var b:Break.values())if(b.route==r&&(missedMask&(1<<b.ordinal()))!=0)n++;return n;}
    String status(Route r){
        var s=shipment(r);return r.label+" · "+stock(r)+"/"+CAP+" raciones · turno servido "+served(r)+"/"+diners(r)+" · sin comida al llegar ayer "+missed(r)+"/"+diners(r)+" · "+(s==null?(needs(r)?"demanda de reparto":"almacén suficiente"):s.owner==null?"lote preparado":"lote en tránsito")+". Ración 5 cr. "+specialtyStatus(r)+". ";
    }
    CompoundTag save(){
        var t=new CompoundTag();t.putIntArray("Stock",stock);t.putIntArray("SpecialtyStock",specialtyStock);t.putLong("Day",mealDay);t.putInt("Served",servedMask);t.putInt("Missed",missedMask);t.putInt("Observed",observedMask);
        var rows=new CompoundTag();for(var r:Route.values()){var s=shipment(r);if(s==null)continue;var row=new CompoundTag();if(s.owner!=null)row.putUUID("Owner",s.owner);row.putLong("Deadline",s.deadline);rows.put(r.name(),row);}t.put("Shipments",rows);return t;
    }
    void load(CompoundTag t,long now){
        var a=t.getIntArray("Stock");if((a.length!=stock.length&&a.length!=2)||Arrays.stream(a).anyMatch(x->x<0||x>CAP))throw new IllegalStateException("Invalid regional meals");
        var special=t.getIntArray("SpecialtyStock");
        if(t.contains("SpecialtyStock")&&(special.length!=specialtyStock.length||Arrays.stream(special).anyMatch(x->x<0||x>SPECIAL_CAP)))throw new IllegalStateException("Invalid specialty inventory");
        Arrays.fill(specialtyStock,0);if(special.length==specialtyStock.length)System.arraycopy(special,0,specialtyStock,0,special.length);
        Arrays.fill(stock,0);System.arraycopy(a,0,stock,0,a.length);mealDay=t.getLong("Day");servedMask=t.getInt("Served");missedMask=t.contains("Observed")?t.getInt("Missed"):0;observedMask=t.contains("Observed")?t.getInt("Observed"):servedMask;Arrays.fill(shipments,null);
        if(mealDay< -1||mealDay>now/WorkshopLedger.DAY||servedMask<0||servedMask>mask()||missedMask<0||missedMask>mask()||observedMask<0||observedMask>mask()||(servedMask&~observedMask)!=0||mealDay<0&&(servedMask!=0||missedMask!=0||observedMask!=0))throw new IllegalStateException("Invalid meal history");
        var rows=t.getCompound("Shipments");var owners=new java.util.HashSet<UUID>();
        for(String key:rows.getAllKeys()){
            var r=Route.valueOf(key);var row=rows.getCompound(key);var owner=row.hasUUID("Owner")?row.getUUID("Owner"):null;long deadline=row.getLong("Deadline");
            if(stock(r)+PACK>CAP||owner==null&&deadline!=0||owner!=null&&(!owners.add(owner)||deadline<=0||deadline>now+CUSTODY))throw new IllegalStateException("Invalid meal shipment");
            shipments[r.ordinal()]=new Shipment(owner,deadline);
        }
        expire(now);
    }
}
