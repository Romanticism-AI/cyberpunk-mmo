package dev.cyberspace.workshop;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

/** Quality is rolled server-side once, stored in the item components, and affects real settlement. */
final class ResourceQuality {
    static final int CONTAMINATED=0, STANDARD=1, SELECT=2, PREMIUM=3;
    private ResourceQuality(){}
    static int roll(boolean clean,boolean protectedPlot,boolean nutrient,int rank,int roll){
        if(!clean)return CONTAMINATED;
        int bonus=(protectedPlot?15:0)+(nutrient?20:0)+Math.max(0,rank-1)*5;
        return roll<Math.min(30,2+bonus/3)?PREMIUM:roll<Math.min(80,15+bonus)?SELECT:STANDARD;
    }
    static int grade(ItemStack s){
        var data=s.get(DataComponents.CUSTOM_DATA);var tag=data==null?new CompoundTag():data.copyTag();
        return tag.contains("NdResourceGrade")?Math.max(0,Math.min(3,tag.getInt("NdResourceGrade"))):STANDARD;
    }
    static ItemStack stack(Item item,int count,int grade){
        var s=new ItemStack(item,count);
        if(grade!=STANDARD){var data=s.get(DataComponents.CUSTOM_DATA);var tag=data==null?new CompoundTag():data.copyTag();tag.putInt("NdResourceGrade",grade);s.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
            s.set(DataComponents.LORE,new ItemLore(List.of(Component.literal(switch(grade){case 0->"Contaminado · no apto para cocina";case 2->"★★ Seleccionado";default->"★★★ Superior";}))));}
        return s;
    }
    // Select the same slots for quote and settlement; consume exactly the quoted grades.
    static int bonus(Container inv,int slots,Item item,int quantity){
        int left=quantity,bonus=0;for(int i=0;i<slots&&left>0;i++){var s=inv.getItem(i);if(!s.is(item))continue;int n=Math.min(left,s.getCount());bonus+=n*Math.max(0,grade(s)-1);left-=n;}return bonus;
    }
    static int millGrade(Container inv,int slots,Item item,int quantity){
        int left=quantity,min=PREMIUM;for(int i=0;i<slots&&left>0;i++){var s=inv.getItem(i);if(!s.is(item))continue;int n=Math.min(left,s.getCount());min=Math.min(min,grade(s));left-=n;}return left==0?min:-1;
    }
}
