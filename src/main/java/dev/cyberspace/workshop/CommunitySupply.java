package dev.cyberspace.workshop;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;

/** Paid raw imports wait at Nela's store, then move through Rook's finite cargo. */
final class CommunitySupply {
    static final int DEPOT_CAP=24, CARGO_CAP=6, GRACE=6000, ORDER_QTY=4, ORDER_PAY=54, EMERGENCY_PAY=92;
    record Order(UUID id,UUID owner,long deadline,boolean emergency,int pay){
        Order{if(id==null||owner==null||deadline<0||pay<=0||pay>EMERGENCY_PAY)throw new IllegalArgumentException("Invalid food order");}
    }
    private int depot,cargo;
    private final java.util.Set<UUID> interested=new java.util.HashSet<>();
    boolean interested(UUID id){return interested.contains(id);}
    boolean interest(UUID id,boolean yes){return yes?interested.add(id):interested.remove(id);}
    private long shortage=-1,ordinarySince=-1,completedDay=-1;
    private Order order;
    int depot(){return depot;}int cargo(){return cargo;}long shortage(){return shortage;}Order order(){return order;}
    void monitor(WorkshopLedger l){
        if(!l.agriculture.enabled())return;
        boolean lacking=l.rations()<8&&l.protein()<6;
        if(lacking&&shortage<0)shortage=l.activeTicks();
        else if(!lacking){shortage=-1;ordinarySince=-1;}
        if(lacking&&ordinarySince<0&&l.workHours()&&l.foodBudget()>=ORDER_PAY&&completedDay!=l.activeTicks()/WorkshopLedger.DAY&&l.protein()+ORDER_QTY<=WorkshopLedger.PROTEIN_CAP&&l.freeRawFoodRoom()>=ORDER_QTY)ordinarySince=l.activeTicks();
        if(order!=null&&l.activeTicks()>=order.deadline())l.expireCommunityOrder();
    }
    boolean emergency(WorkshopLedger l){return shortage>=0&&ordinarySince>=0&&l.activeTicks()-ordinarySince>=GRACE&&l.rations()<=4;}
    boolean offer(WorkshopLedger l){return l.agriculture.enabled()&&l.workHours()&&shortage>=0&&order==null&&completedDay!=l.activeTicks()/WorkshopLedger.DAY&&l.foodBudget()>=quote(l)&&l.protein()+ORDER_QTY<=WorkshopLedger.PROTEIN_CAP&&l.freeRawFoodRoom()>=ORDER_QTY;}
    int quote(WorkshopLedger l){return emergency(l)?EMERGENCY_PAY:ORDER_PAY;}
    boolean reserve(WorkshopLedger l,UUID id,boolean publicOrder){
        if(id==null||!offer(l)||publicOrder!=emergency(l))return false;
        order=new Order(UUID.randomUUID(),id,l.activeTicks()+WorkshopLedger.DAY,publicOrder,quote(l));return true;
    }
    void finish(long day){order=null;completedDay=day;}
    void release(){order=null;}
    int escrow(){return order==null?0:order.pay();}
    static final int RAW_TARGET=18, RAW_DAILY_MAX=12;
    int room(){return DEPOT_CAP-depot-cargo;}
    /** Budget imports against the entire physical chain, including freight in transit. */
    int rawImportNeed(WorkshopLedger l){
        return Math.max(0,Math.min(RAW_DAILY_MAX,Math.min(room(),RAW_TARGET-l.ingredients()-depot-cargo)));
    }
    void importRaw(int n){if(n<0||n>room())throw new IllegalArgumentException("Raw import");depot+=n;}
    boolean wantsCargo(WorkshopLedger l){return l.agriculture.enabled()&&l.workHours()&&cargo==0&&depot>0&&l.ingredients()<8&&l.protein()<12&&(l.rations()<12||l.ingredients()<2);}
    boolean loadCargo(WorkshopLedger l){
        if(!wantsCargo(l))return false;int n=Math.min(CARGO_CAP,Math.min(depot,WorkshopLedger.INGREDIENT_CAP-l.ingredients()));if(n<=0)return false;
        depot-=n;cargo=n;return true;
    }
    int unloadCargo(WorkshopLedger l){if(cargo==0||!l.workHours())return 0;int n=Math.min(cargo,WorkshopLedger.INGREDIENT_CAP-l.ingredients());cargo-=n;return n;}
    /** Return the remaining physical load to its reserved depot capacity. */
    boolean returnCargo(WorkshopLedger l){
        if(cargo==0||!l.workHours())return false;
        depot+=cargo;cargo=0;return true;
    }
    CompoundTag save(){var t=new CompoundTag();var list=new CompoundTag();for(var id:interested)list.putBoolean(id.toString(),true);t.put("Interested",list);t.putInt("Depot",depot);t.putInt("Cargo",cargo);t.putLong("Shortage",shortage);t.putLong("OrdinarySince",ordinarySince);t.putLong("CompletedDay",completedDay);if(order!=null){var j=new CompoundTag();j.putUUID("Id",order.id());j.putUUID("Owner",order.owner());j.putLong("Deadline",order.deadline());j.putBoolean("Emergency",order.emergency());j.putInt("Pay",order.pay());t.put("Order",j);}return t;}
    void load(CompoundTag t,long now){
        interested.clear();var list=t.getCompound("Interested");for(String key:list.getAllKeys())try{if(list.getBoolean(key))interested.add(UUID.fromString(key));}catch(IllegalArgumentException ignored){}
        depot=t.getInt("Depot");cargo=t.getInt("Cargo");shortage=t.contains("Shortage")?t.getLong("Shortage"):-1;ordinarySince=t.contains("OrdinarySince")?t.getLong("OrdinarySince"):-1;completedDay=t.contains("CompletedDay")?t.getLong("CompletedDay"):-1;
        if(depot<0||cargo<0||cargo>CARGO_CAP||depot+cargo>DEPOT_CAP||shortage< -1||shortage>now||ordinarySince< -1||ordinarySince>now||completedDay< -1||completedDay>now/WorkshopLedger.DAY)throw new IllegalStateException("Invalid community supply");
        if(t.contains("Order")){var j=t.getCompound("Order");order=new Order(j.getUUID("Id"),j.getUUID("Owner"),j.getLong("Deadline"),j.getBoolean("Emergency"),j.contains("Pay")?j.getInt("Pay"):10);if(order.deadline()>now+WorkshopLedger.DAY)throw new IllegalStateException("Invalid food order deadline");}
    }
}
