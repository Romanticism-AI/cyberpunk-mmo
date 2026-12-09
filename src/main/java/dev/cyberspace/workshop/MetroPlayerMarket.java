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
        String description(){return (item.is(WorkshopContent.SCRAP.get())?"Chatarra":"Componentes")+" ×"+item.getCount()+" · T"+ResourceQuality.tier(item)+" · calidad "+switch(ResourceQuality.grade(item)){case 0->"contaminada";case 2->"seleccionada";case 3->"superior";default->"estándar";};}
    }
    record Deposit(ItemStack parcel,ItemStack[] plan){}
    private final HashMap<UUID,Listing> entries=new HashMap<>();
    private int sequence;
    static boolean valid(ItemStack s){
        return s!=null&&!s.isEmpty()&&s.getCount()>=1&&s.getCount()<=MAX_QUANTITY&&
            (s.is(WorkshopContent.SCRAP.get())||s.is(WorkshopContent.ELECTRONICS.get()))&&ResourceQuality.harvested(s)&&!MetroCrime.stolen(s);
    }
    static int value(ItemStack s){return valid(s)?DistrictBalance.resourceValue(ResourceQuality.family(s.getItem()),ResourceQuality.tier(s),ResourceQuality.grade(s))*s.getCount():0;}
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
        for(var id:entries.keySet())if(!l.welcomeEnabled(id)||!l.specialist(id,WorkshopLedger.Profession.TRADER))throw new IllegalStateException("Invalid player market seller");
    }
}
