package dev.cyberspace.workshop;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Inventory copy only until both material families and output fit. */
final class IndustrialInventory {
    private IndustrialInventory(){}
    static SimpleContainer copy(Container inv,int slots){
        if(inv==null||slots<1||slots>inv.getContainerSize())return null;
        slots=DistrictInventory.usable(inv,slots);var out=new SimpleContainer(slots);
        for(int i=0;i<slots;i++)out.setItem(i,inv.getItem(i).copy());return out;
    }
    static boolean take(SimpleContainer inv,Item item,IndustrialInputs.Need need){return take(inv,item,need,false);}
    static boolean takeClean(SimpleContainer inv,Item item,IndustrialInputs.Need need){return take(inv,item,need,true);}
    private static boolean take(SimpleContainer inv,Item item,IndustrialInputs.Need need,boolean legalOnly){
        int slots=inv.getContainerSize();int[] tier=new int[slots],grade=new int[slots],stock=new int[slots];
        for(int i=0;i<slots;i++){var s=inv.getItem(i);if(s.is(item)&&(!legalOnly||!MetroCrime.stolen(s))){tier[i]=ResourceQuality.tier(s);grade[i]=ResourceQuality.grade(s);stock[i]=s.getCount();}}
        int[] selected=IndustrialInputs.plan(tier,grade,stock,need);if(selected==null)return false;
        for(int i=0;i<slots;i++)if(selected[i]>0){var s=inv.getItem(i).copy();s.shrink(selected[i]);inv.setItem(i,s.isEmpty()?ItemStack.EMPTY:s);}
        return true;
    }
    static ItemStack[] snapshot(SimpleContainer inv){var result=new ItemStack[inv.getContainerSize()];for(int i=0;i<result.length;i++)result[i]=inv.getItem(i).copy();return result;}
}
