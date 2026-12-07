package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Immediate professional procurement from real standard stock shortages; no reservation or new money. */
final class MarketProcurement {
    enum Kind {
        SCRAP("chatarra",8,3,6), ELECTRONICS("componentes",4,2,18);
        final String label;final int target,max,unit;
        Kind(String label,int target,int max,int unit){this.label=label;this.target=target;this.max=max;this.unit=unit;}
        Item item(){return this==SCRAP?WorkshopContent.SCRAP.get():WorkshopContent.ELECTRONICS.get();}
        String id(){return "procure_"+name().toLowerCase(java.util.Locale.ROOT);}
        static Kind parse(String id){if(id==null)return null;for(var k:values())if(k.id().equals(id))return k;return null;}
    }
    record Offer(Kind kind,long day,int current,int quantity,int pay){
        String key(){return "procure:"+kind.name()+":"+day+":"+current+":"+quantity+":"+pay;}
    }
    private final long[] last={-1,-1};
    Offer offer(WorkshopLedger l,UUID id,Kind k){
        if(k==null||!l.alphaInstalled()||!l.specialist(id,WorkshopLedger.Profession.TRADER)||!l.workHours()||!l.canAcceptJob(id,false))return null;
        long day=l.activeTicks()/WorkshopLedger.DAY;if(last[k.ordinal()]>=day)return null;
        // Use physical stock, not a low free-stock value created by someone else's reservation.
        int current=k==Kind.SCRAP?l.merchantScrap():l.merchantElectronics();
        int quantity=Math.min(k.max,Math.min(k.target-current,l.tradeRoom(k.item())));
        if(quantity<=0)return null;
        int pay=k.unit*quantity+2;
        if(l.merchantBudget()<pay||l.credits(id)>Integer.MAX_VALUE-pay)return null;
        return new Offer(k,day,current,quantity,pay);
    }
    static ItemStack[] plan(Container inv,int slots,Offer offer){
        var copy=IndustrialInventory.copy(inv,slots);if(copy==null||offer==null)return null;int left=offer.quantity();
        for(int i=0;i<copy.getContainerSize()&&left>0;i++){
            var stack=copy.getItem(i);
            if(!stack.is(offer.kind().item())||!ResourceQuality.harvested(stack)||ResourceQuality.tier(stack)!=1||ResourceQuality.grade(stack)!=ResourceQuality.STANDARD)continue;
            int n=Math.min(left,stack.getCount());left-=n;var remaining=stack.copy();remaining.shrink(n);copy.setItem(i,remaining.isEmpty()?ItemStack.EMPTY:remaining);
        }
        return left==0?IndustrialInventory.snapshot(copy):null;
    }
    boolean settle(Offer offer){
        if(offer==null||last[offer.kind().ordinal()]>=offer.day())return false;
        last[offer.kind().ordinal()]=offer.day();return true;
    }
    static List<FixerNet.Row> rows(WorkshopLedger l,UUID id,Container inv,int slots){
        var out=new ArrayList<FixerNet.Row>();
        for(var kind:Kind.values()){
            var offer=l.procurement.offer(l,id,kind);if(offer==null)continue;
            boolean ready=plan(inv,slots,offer)!=null;
            out.add(FixerDesk.row(kind.id(),offer.key(),"Pedido comercial · "+kind.label,
                "Nela necesita "+offer.quantity()+" "+kind.label+" T1 estándar de extracción original. Pago "+offer.pay()+" cr desde su caja. Stock actual "+offer.current()+"/"+kind.target+". Consume un cupo ordinario; un pedido de este material por día del distrito. "+(ready?"Lote completo.":"Falta material válido; no se admiten reventas ni calidades superiores."),"Entregar",ready));
        }
        return List.copyOf(out);
    }
    CompoundTag save(){var tag=new CompoundTag();for(var k:Kind.values())tag.putLong(k.name(),last[k.ordinal()]);return tag;}
    void load(CompoundTag tag){for(var k:Kind.values()){long day=tag.contains(k.name())?tag.getLong(k.name()):-1;if(day< -1)throw new IllegalStateException("Invalid procurement settlement");last[k.ordinal()]=day;}}
}
