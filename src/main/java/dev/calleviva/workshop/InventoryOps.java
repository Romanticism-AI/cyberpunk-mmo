package dev.calleviva.workshop;

import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Main inventory only. Plan on copies, commit only a complete operation; server thread. */
final class InventoryOps {
    private InventoryOps(){}
    static int count(Container inv,int slots,Item item){
        int n=0;
        for(int i=0;i<slots;i++)if(inv.getItem(i).is(item))n+=inv.getItem(i).getCount();
        return n;
    }
    static ItemStack[] planAdd(Container inv,int slots,Item item,int quantity){
        ItemStack[] plan=new ItemStack[slots];
        for(int i=0;i<slots;i++)plan[i]=inv.getItem(i).copy();
        ItemStack sample=new ItemStack(item);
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
            plan[i]=new ItemStack(item,add);left-=add;
        }
        return left==0?plan:null;
    }
    static void apply(Container inv,ItemStack[] plan){
        for(int i=0;i<plan.length;i++)if(!ItemStack.matches(inv.getItem(i),plan[i]))inv.setItem(i,plan[i]);
        inv.setChanged();
    }
    static boolean takeDelivery(Container inv,int slots){
        Item ch=WorkshopContent.SCRAP.get(),el=WorkshopContent.ELECTRONICS.get();
        if(count(inv,slots,ch)<3||count(inv,slots,el)<1)return false;
        take(inv,slots,ch,3);take(inv,slots,el,1);inv.setChanged();return true;
    }
    private static void take(Container inv,int slots,Item item,int remaining){
        for(int i=0;i<slots&&remaining>0;i++)if(inv.getItem(i).is(item)){
            ItemStack s=inv.getItem(i).copy();
            int n=Math.min(remaining,s.getCount());s.shrink(n);
            inv.setItem(i,s.isEmpty()?ItemStack.EMPTY:s);remaining-=n;
        }
    }
}
