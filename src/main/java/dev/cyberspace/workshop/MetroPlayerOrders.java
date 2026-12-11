package dev.cyberspace.workshop;

import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.Container;

/** Requests escrow buyer credits, then exact seller goods. Never synthesize either side. */
final class MetroPlayerOrders {
    static final int LIMIT=8;
    record Order(int id,UUID buyer,int family,int tier,int grade,int count,int price,long expires,ItemStack parcel){
        boolean filled(){return !parcel.isEmpty();}
        boolean active(long now){return !filled()&&now<expires;}
        int fee(){return Math.max(1,(price+19)/20);}
        int proceeds(){return price-fee();}
        String label(){return MetroPlayerMarket.label(family)+(family<=1?" T"+tier+" · "+(grade==2?"seleccionado":"estándar"):"")+" ×"+count;}
        boolean matches(ItemStack s){return MetroPlayerMarket.valid(s)&&MetroPlayerMarket.family(s)==family&&(family>1||ResourceQuality.tier(s)==tier&&ResourceQuality.grade(s)==grade)&&s.getCount()==count;}
    }
    private final Map<UUID,Order> orders=new HashMap<>();
    private int sequence;
    static boolean valid(int family,int tier,int grade,int count,int price){
        if(family<0||family>12||tier<1||tier>3||grade<1||grade>2||count<1||count>3||family>1&&(tier!=1||grade!=1))return false;
        int v=MetroPlayerMarket.reference(family,tier,grade)*count;
        return price>=Math.max(2,(v+1)/2)&&price<=2*v;
    }
    List<Order> active(long now){return orders.values().stream().filter(o->o.active(now)).sorted(Comparator.comparingInt(Order::id)).toList();}
    Order own(UUID id){return orders.get(id);}
    Order find(int id,long now){return active(now).stream().filter(o->o.id==id).findFirst().orElse(null);}
    boolean canPost(UUID id,long now){return id!=null&&!orders.containsKey(id)&&sequence<Integer.MAX_VALUE&&active(now).size()<LIMIT&&now>=0&&now<=Long.MAX_VALUE-MetroPlayerMarket.DURATION;}
    boolean post(UUID id,int family,int tier,int grade,int count,int price,long now){
        if(!canPost(id,now)||!valid(family,tier,grade,count,price))return false;
        orders.put(id,new Order(++sequence,id,family,tier,grade,count,price,now+MetroPlayerMarket.DURATION,ItemStack.EMPTY));return true;
    }
    static MetroPlayerMarket.Deposit plan(Order o,Container inv,int slots,int selected){
        if(o==null)return null;var p=MetroPlayerMarket.plan(inv,slots,selected,o.count);return p!=null&&o.matches(p.parcel())?p:null;
    }
    boolean fill(Order o,ItemStack parcel,long now){
        if(o==null||!o.active(now)||!o.matches(parcel))return false;
        return orders.replace(o.buyer,o,new Order(o.id,o.buyer,o.family,o.tier,o.grade,o.count,o.price,o.expires,parcel.copy()));
    }
    boolean remove(Order o){return o!=null&&orders.remove(o.buyer,o);}
    static LinkMissionGuide.Objective objective(WorkshopLedger l,UUID id){
        if(!l.metroEnabled()||!DistrictStory.eligible(l,id))return null;
        var own=l.metroPlayerOrders.own(id);
        if(own==null)return null;
        if(own.filled())return new LinkMissionGuide.Objective("player_order","Lonja · pedido listo","Recoge "+own.label()+" con Eren. Ya está pagado.",MetroPlayerMarket.PICKUP,-1,"");
        if(!own.active(l.activeTicks()))return new LinkMissionGuide.Objective("player_order","Lonja · pedido vencido","Recupera "+own.price()+" cr con Alma.",MetroPlayerMarket.DESK,-1,"");
        return new LinkMissionGuide.Objective("player_order","Lonja · pedido financiado","En espera de proveedor: "+own.label()+". Puedes cancelar con Alma.",MetroPlayerMarket.DESK,Math.max(0,(own.expires()-l.activeTicks())/20),"s activos");
    }
    // Wholesale is a restricted channel: a collector may fill raw industrial orders
    // funded by a merchant, but cannot operate the public listing business.
    static boolean wholesale(WorkshopLedger l,Order o){return o!=null&&(o.family()<=1&&l.specialist(o.buyer(),WorkshopLedger.Profession.TRADER)||o.family()>=11&&(l.specialist(o.buyer(),WorkshopLedger.Profession.TRADER)||l.alchemistTrained(o.buyer())));}
    static WorkshopLedger.Profession supplierSkill(WorkshopLedger l,UUID id,Order o){
        if(o==null||id==null)return null;
        if(wholesale(l,o)&&l.specialist(id,WorkshopLedger.Profession.RECOVERY))return WorkshopLedger.Profession.RECOVERY;
        return MetroPlayerMarket.supplier(l,id,o.family())?MetroPlayerMarket.profession(o.family()):null;
    }
    static boolean supplier(WorkshopLedger l,UUID id,Order o){return supplierSkill(l,id,o)!=null;}
    static Order bestSupply(WorkshopLedger l,UUID id,Container inv,int slots){
        if(!l.playerMarketEligible(id)||inv==null||slots<1||slots>inv.getContainerSize())return null;
        return l.metroPlayerOrders.active(l.activeTicks()).stream().filter(o->supplier(l,id,o)&&!id.equals(o.buyer())&&l.canPayWorks(id,o.proceeds())&&l.merchantBudget()<=Integer.MAX_VALUE-o.fee()).filter(o->{
            for(int i=0;i<DistrictInventory.usable(inv,slots);i++){var s=inv.getItem(i);if(s.getCount()>=o.count()&&o.matches(s.copyWithCount(o.count())))return true;}return false;
        }).max(Comparator.comparingInt(Order::proceeds).thenComparingInt(o->-o.id())).orElse(null);
    }
    /** Suggest a single-unit private recipe only for a real funded request and available inputs.
     * It does not reserve the order or create a new contract. */
    static Order bestCraft(WorkshopLedger l,UUID id,Container inv,int slots){
        if(!l.playerMarketEligible(id)||inv==null||slots<1||slots>inv.getContainerSize())return null;
        return l.metroPlayerOrders.active(l.activeTicks()).stream()
            .filter(o->(o.count()==1||o.family()>=9&&o.family()<=10)&&!id.equals(o.buyer())&&MetroPlayerMarket.supplier(l,id,o.family())&&l.canPayWorks(id,o.proceeds())&&l.merchantBudget()<=Integer.MAX_VALUE-o.fee())
            .filter(o->switch(o.family()){
                case 5->o.proceeds()>WorkshopLedger.PRIVATE_KIT_FEE&&l.privateKitPlan(id,inv,slots)!=null;
                case 6->l.canPersonalFood(id,inv,slots,WorkshopLedger.PersonalFood.RAT_SKEWER);
                case 7->l.canPersonalFood(id,inv,slots,WorkshopLedger.PersonalFood.BAT_SKEWER);
                case 8,9,10->l.agriculture.canFulfillSerumOrder(l,id,inv,slots,o.family(),o.count());
                default->false;
            })
            .max(Comparator.comparingInt(Order::proceeds).thenComparingInt(o->-o.id())).orElse(null);
    }
    CompoundTag save(HolderLookup.Provider reg){
        var t=new CompoundTag();t.putInt("Sequence",sequence);var rows=new CompoundTag();
        orders.forEach((id,o)->{var q=new CompoundTag();q.putInt("Id",o.id);q.putInt("Family",o.family);q.putInt("Tier",o.tier);q.putInt("Grade",o.grade);q.putInt("Count",o.count);q.putInt("Price",o.price);q.putLong("Expires",o.expires);if(o.filled())q.put("Parcel",o.parcel.save(reg));rows.put(id.toString(),q);});t.put("Entries",rows);return t;
    }
    void load(CompoundTag t,HolderLookup.Provider reg,long now){
        sequence=t.getInt("Sequence");orders.clear();var ids=new HashSet<Integer>();var rows=t.getCompound("Entries");
        if(sequence<0)throw new IllegalStateException("Invalid order sequence");
        for(String key:rows.getAllKeys()){
            UUID buyer=UUID.fromString(key);var q=rows.getCompound(key);
            var parcel=ItemStack.parseOptional(reg,q.getCompound("Parcel"));
            var o=new Order(q.getInt("Id"),buyer,q.getInt("Family"),q.getInt("Tier"),q.getInt("Grade"),q.getInt("Count"),q.getInt("Price"),q.getLong("Expires"),parcel);
            if(o.id<=0||o.id>sequence||!ids.add(o.id)||!valid(o.family,o.tier,o.grade,o.count,o.price)||o.expires<MetroPlayerMarket.DURATION||o.expires>now+MetroPlayerMarket.DURATION||q.contains("Parcel")&&(!o.filled()||!o.matches(parcel)))throw new IllegalStateException("Invalid player procurement");
            orders.put(buyer,o);
        }
        if(active(now).size()>LIMIT)throw new IllegalStateException("Too many active orders");
    }
    void validateParticipants(WorkshopLedger l){for(var id:orders.keySet())if(!DistrictStory.eligible(l,id))throw new IllegalStateException("Invalid procurement buyer");}
}
