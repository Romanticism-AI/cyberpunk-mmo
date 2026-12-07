package dev.cyberspace.workshop;

import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Main inventory only. Plan on copies, commit only a complete operation; server thread. */
final class InventoryOps {
    private InventoryOps(){}
    static int count(Container inv,int slots,Item item){
        slots=DistrictInventory.usable(inv,slots);int n=0;
        for(int i=0;i<slots;i++)if(inv.getItem(i).is(item))n+=inv.getItem(i).getCount();
        return n;
    }
    static ItemStack[] planAdd(Container inv,int slots,Item item,int quantity){
        return planAdd(inv,slots,new ItemStack(item),quantity);
    }
    static ItemStack[] planAdd(Container inv,int slots,ItemStack sample,int quantity){
        slots=DistrictInventory.usable(inv,slots);if(sample.isEmpty()||quantity<0)return null;
        ItemStack[] plan=new ItemStack[slots];
        for(int i=0;i<slots;i++)plan[i]=inv.getItem(i).copy();
        int left=quantity;
        for(ItemStack s:plan){
            if(left==0)break;
            if(!s.isEmpty()&&ItemStack.isSameItemSameComponents(s,sample)){
                int add=Math.min(left,Math.max(0,Math.min(s.getMaxStackSize(),inv.getMaxStackSize())-s.getCount()));
                s.grow(add);left-=add;
            }
        }
        for(int i=0;i<slots&&left>0;i++)if(plan[i].isEmpty()){
            int add=Math.min(left,Math.min(sample.getMaxStackSize(),inv.getMaxStackSize()));
            plan[i]=sample.copyWithCount(add);left-=add;
        }
        return left==0?plan:null;
    }
    static void apply(Container inv,ItemStack[] plan){
        for(int i=0;i<plan.length;i++)if(!ItemStack.matches(inv.getItem(i),plan[i]))inv.setItem(i,plan[i]);
        inv.setChanged();
    }
    /** Read-only preview uses exactly the same accessible slots and exchange rules as settlement. */
    static ItemStack[] planExchange(Container inv,int slots,ItemStack[] inputs,ItemStack[] outputs){
        if(inv==null||slots<1||slots>inv.getContainerSize())return null;
        slots=DistrictInventory.usable(inv,slots);
        var copy=new net.minecraft.world.SimpleContainer(slots);
        for(int i=0;i<slots;i++)copy.setItem(i,inv.getItem(i).copy());
        for(var s:inputs){
            if(s.isEmpty()||count(copy,slots,s.getItem())<s.getCount())return null;
            take(copy,slots,s.getItem(),s.getCount());
        }
        for(var s:outputs){var plan=planAdd(copy,slots,s,s.getCount());if(plan==null)return null;apply(copy,plan);}
        ItemStack[] plan=new ItemStack[slots];for(int i=0;i<slots;i++)plan[i]=copy.getItem(i).copy();
        return plan;
    }
    /** Consume the selected physical stack, not the first matching item elsewhere in the bag. */
    static ItemStack[] planConsumeSlot(Container inv,int slots,int selected,ItemStack expected,ItemStack output){
        if(inv==null||slots<1||slots>inv.getContainerSize()||expected==null||expected.isEmpty()||output==null||output.isEmpty())return null;
        slots=DistrictInventory.usable(inv,slots);
        if(selected<0||selected>=slots||!ItemStack.matches(inv.getItem(selected),expected))return null;
        var copy=new net.minecraft.world.SimpleContainer(slots);
        for(int i=0;i<slots;i++)copy.setItem(i,inv.getItem(i).copy());
        var remaining=copy.getItem(selected);remaining.shrink(1);
        copy.setItem(selected,remaining.isEmpty()?ItemStack.EMPTY:remaining);
        return planAdd(copy,slots,output,output.getCount());
    }
    static boolean exchange(Container inv,int slots,ItemStack[] inputs,ItemStack[] outputs){
        var plan=planExchange(inv,slots,inputs,outputs);if(plan==null)return false;
        apply(inv,plan);return true;
    }
    static boolean takeDelivery(Container inv,int slots){
        Item ch=WorkshopContent.SCRAP.get(),el=WorkshopContent.ELECTRONICS.get();
        if(count(inv,slots,ch)<3||count(inv,slots,el)<1)return false;
        take(inv,slots,ch,3);take(inv,slots,el,1);inv.setChanged();return true;
    }
    static void take(Container inv,int slots,Item item,int remaining){
        slots=DistrictInventory.usable(inv,slots);
        for(int i=0;i<slots&&remaining>0;i++)if(inv.getItem(i).is(item)){
            ItemStack s=inv.getItem(i).copy();
            int n=Math.min(remaining,s.getCount());s.shrink(n);
            inv.setItem(i,s.isEmpty()?ItemStack.EMPTY:s);remaining-=n;
        }
    }
}
