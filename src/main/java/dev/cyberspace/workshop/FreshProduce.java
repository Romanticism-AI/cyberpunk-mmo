package dev.cyberspace.workshop;

import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Quote and exact consumption share one copied inventory plan; contaminated produce is never selected. */
final class FreshProduce {
    private FreshProduce(){}
    record Quote(int pay,ItemStack[] plan){}
    static Quote quote(Container inv,int slots){
        if(inv==null||slots<1||slots>inv.getContainerSize())return null;
        slots=DistrictInventory.usable(inv,slots);
        var plan=new ItemStack[slots];for(int i=0;i<slots;i++)plan[i]=inv.getItem(i).copy();
        int remaining=FreshProduceBalance.LOT,pay=0;
        for(int i=0;i<slots&&remaining>0;i++){
            var item=plan[i];if(!item.is(Items.BEETROOT))continue;
            int price=FreshProduceBalance.bid(ResourceQuality.grade(item));if(price==0)continue;
            int amount=Math.min(remaining,item.getCount());remaining-=amount;pay+=price*amount;item.shrink(amount);
            if(item.isEmpty())plan[i]=ItemStack.EMPTY;
        }
        return remaining==0?new Quote(pay,plan):null;
    }
}
