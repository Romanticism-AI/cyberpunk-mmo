package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

/** One exact parcel per seller, eight active listings; expired parcels remain reclaimable. */
final class MetroPlayerMarket {
    static final BlockPos DESK=MetroDistrict.p(-366,150), PICKUP=MetroDistrict.p(-342,150);
    static final int ACTIVE_LIMIT=8,MAX_QUANTITY=3;
    static final long DURATION=2L*WorkshopLedger.DAY;
    record Listing(int id,UUID seller,ItemStack item,int price,long expires){
        boolean active(long now){return now<expires;}
        int fee(){return Math.max(1,(price+19)/20);}
        int proceeds(){return price-fee();}
        String description(){return material(item);}
    }
    record Deposit(ItemStack parcel,ItemStack[] plan){}
    private final HashMap<UUID,Listing> entries=new HashMap<>();
    private int sequence;
    // Families 0/1 are original industrial resources; 2-7 are finished goods; 8-10 are serum tiers.
    // Separate namespace from ResourceQuality.family, which also describes organic raw inputs.
    static int family(ItemStack s){
        if(s.is(WorkshopContent.SCRAP.get()))return 0;
        if(s.is(WorkshopContent.ELECTRONICS.get()))return 1;
        if(s.is(WorkshopContent.RATION.get()))return 2;
        if(s.is(WorkshopContent.BIO_PIZZA.get()))return 3;
        if(s.is(WorkshopContent.FRESH_MEAL.get()))return 4;
        if(s.is(WorkshopContent.REPAIR_KIT.get()))return 5;
        if(s.is(WorkshopContent.RAT_SKEWER.get()))return 6;
        if(s.is(WorkshopContent.BAT_SKEWER.get()))return 7;
        if(s.is(WorkshopContent.GROWTH_SERUM.get()))return 7+ResourceQuality.tier(s);
        if(s.is(WorkshopContent.BAT_GUANO.get()))return 11;
        if(s.is(WorkshopContent.SUBSTRATE.get()))return 12;
        return -1;
    }
    static String label(int family){return switch(family){case 0->"Chatarra";case 1->"Componentes";case 2->"Perrito sintético";case 3->"Pizza recuperada";case 4->"Plato fresco";case 5->"Kit de reparación";case 6->"Brocheta de rata";case 7->"Brocheta de murciélago";case 8->"Suero de cultivo T1";case 9->"Suero de cultivo T2";case 10->"Suero de cultivo T3";case 11->"Guano T2 estándar";case 12->"Sustrato T3 estándar";default->"Mercancía no admitida";};}
    static WorkshopLedger.Profession profession(int family){return switch(family){case 0,1,11,12->WorkshopLedger.Profession.TRADER;case 2,3,4,6,7->WorkshopLedger.Profession.COOK;case 5->WorkshopLedger.Profession.MECHANIC;case 8,9,10->WorkshopLedger.Profession.CHEMIST;default->null;};}
    static boolean supplier(WorkshopLedger l,UUID id,int family){var skill=profession(family);return skill!=null&&l.specialist(id,skill)&&(skill!=WorkshopLedger.Profession.CHEMIST||l.alchemistTrained(id));}
    static int reference(int family,int tier,int grade){return switch(family){case 0,1->DistrictBalance.resourceValue(family,tier,grade);case 2->MenuFood.HOTDOG.price;case 3->MenuFood.PIZZA.price;case 4->MenuFood.FRESH.price;case 5->55;case 6->12;case 7->WorkshopLedger.BAT_MEAL_PRICE;case 8->12;case 9->16;case 10->20;case 11->20;case 12->40;default->0;};}
    static String material(ItemStack s){int f=family(s);return label(f)+(f>=0&&f<=1?" T"+ResourceQuality.tier(s)+" · "+switch(ResourceQuality.grade(s)){case 0->"contaminado";case 2->"seleccionado";case 3->"superior";default->"estándar";}:"")+" ×"+s.getCount();}
    static boolean valid(ItemStack s){
        if(s==null||s.isEmpty()||s.getCount()<1||s.getCount()>MAX_QUANTITY||MetroCrime.stolen(s))return false;
        int f=family(s);
        return f>=0&&(f<=1?ResourceQuality.harvested(s):f>=11?ResourceQuality.harvested(s)&&ResourceQuality.tier(s)==f-9&&ResourceQuality.grade(s)==ResourceQuality.STANDARD:f>=8?canonicalSerum(s,f):ResourceQuality.grade(s)==ResourceQuality.STANDARD);
    }
    static boolean canonicalSerum(ItemStack s,int family){
        if(family<8||family>10||s==null||s.isEmpty()||MetroCrime.stolen(s))return false;
        var item=WorkshopContent.GROWTH_SERUM.get();
        var canonical=family==8?new ItemStack(item):ResourceQuality.harvested(item,1,ResourceQuality.STANDARD,family-7);
        return ItemStack.isSameItemSameComponents(s,canonical);
    }
    static int value(ItemStack s){return valid(s)?reference(family(s),ResourceQuality.tier(s),ResourceQuality.grade(s))*s.getCount():0;}
    static boolean priceValid(ItemStack s,int price){int v=value(s);return v>0&&price>=Math.max(2,(v+1)/2)&&price<=2*v;}
    static Deposit plan(Container inv,int slots,int selected,int count){
        var copy=IndustrialInventory.copy(inv,slots);if(copy==null||selected<0||selected>=copy.getContainerSize()||count<1||count>MAX_QUANTITY)return null;
        var source=copy.getItem(selected);if(source.getCount()<count)return null;
        var parcel=source.copyWithCount(count);if(!valid(parcel))return null;
        var rest=source.copy();rest.shrink(count);copy.setItem(selected,rest.isEmpty()?ItemStack.EMPTY:rest);
        return new Deposit(parcel,IndustrialInventory.snapshot(copy));
    }
    List<Listing> active(long now){return entries.values().stream().filter(x->x.active(now)).sorted(Comparator.comparingInt(Listing::id)).toList();}
    Listing own(UUID id){return entries.get(id);}
    Listing find(int id,long now){return entries.values().stream().filter(x->x.id==id&&x.active(now)).findFirst().orElse(null);}
    boolean canList(UUID seller,long now){return seller!=null&&!entries.containsKey(seller)&&sequence<Integer.MAX_VALUE&&active(now).size()<ACTIVE_LIMIT&&now>=0&&now<=Long.MAX_VALUE-DURATION;}
    boolean list(UUID seller,ItemStack parcel,int price,long now){
        if(!canList(seller,now)||!priceValid(parcel,price))return false;
        entries.put(seller,new Listing(++sequence,seller,parcel.copy(),price,now+DURATION));return true;
    }
    boolean remove(Listing listing){return listing!=null&&entries.remove(listing.seller,listing);}
    CompoundTag save(HolderLookup.Provider reg){
        var t=new CompoundTag();t.putInt("Sequence",sequence);var rows=new CompoundTag();
        entries.forEach((id,x)->{var q=new CompoundTag();q.putInt("Id",x.id);q.putInt("Price",x.price);q.putLong("Expires",x.expires);q.put("Parcel",x.item.save(reg));rows.put(id.toString(),q);});t.put("Entries",rows);return t;
    }
    void load(CompoundTag t,HolderLookup.Provider reg,long now){
        sequence=t.getInt("Sequence");entries.clear();var rows=t.getCompound("Entries");var ids=new HashSet<Integer>();
        if(sequence<0)throw new IllegalStateException("Invalid market sequence");
        for(String key:rows.getAllKeys()){
            UUID seller=UUID.fromString(key);var q=rows.getCompound(key);
            var item=ItemStack.parseOptional(reg,q.getCompound("Parcel"));int id=q.getInt("Id"),price=q.getInt("Price");long expires=q.getLong("Expires");
            if(id<=0||id>sequence||!ids.add(id)||!priceValid(item,price)||expires<DURATION||expires>now+DURATION)throw new IllegalStateException("Invalid player market parcel");
            entries.put(seller,new Listing(id,seller,item,price,expires));
        }
        if(active(now).size()>ACTIVE_LIMIT)throw new IllegalStateException("Too many active player listings");
    }
    void validateParticipants(WorkshopLedger l){
        for(var id:entries.keySet())if(!l.welcomeEnabled(id)||!supplier(l,id,family(entries.get(id).item())))throw new IllegalStateException("Invalid player market seller");
    }
}
