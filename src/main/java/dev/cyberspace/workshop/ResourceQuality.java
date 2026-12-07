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
    static int tier(ItemStack s){var data=s.get(DataComponents.CUSTOM_DATA);var t=data==null?new CompoundTag():data.copyTag();return t.contains("NdHarvestTier")?Math.clamp(t.getInt("NdHarvestTier"),1,3):s.is(WorkshopContent.SUBSTRATE.get())?2:s.is(WorkshopContent.MUTANT_MEAT.get())?3:s.is(WorkshopContent.BAT_GUANO.get())||s.is(WorkshopContent.BAT_CARCASS.get())||s.is(WorkshopContent.BAT_MEAT.get())?2:1;}
    static boolean harvested(ItemStack s){var data=s.get(DataComponents.CUSTOM_DATA);return data!=null&&data.copyTag().contains("NdHarvestTier")&&!data.copyTag().getBoolean("NdResold");}
    static ItemStack harvested(Item item,int count,int grade,int tier){var s=stack(item,count,grade);var d=s.get(DataComponents.CUSTOM_DATA);var tag=d==null?new CompoundTag():d.copyTag();tag.putInt("NdHarvestTier",Math.clamp(tier,1,3));s.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));s.set(DataComponents.LORE,new ItemLore(List.of(Component.literal("T"+tier+" · "+switch(grade){case 0->"Contaminado";case 2->"Seleccionado";case 3->"Superior";default->"Estándar";}))));return s;}
    static ItemStack retail(Item item,int count,int grade,int tier){var s=harvested(item,count,grade,tier);var tag=s.get(DataComponents.CUSTOM_DATA).copyTag();tag.putBoolean("NdResold",true);s.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));return s;}
    static int family(Item item){if(item==WorkshopContent.SCRAP.get())return 0;if(item==WorkshopContent.ELECTRONICS.get())return 1;if(item==WorkshopContent.SUBSTRATE.get()||item==WorkshopContent.RAT_DUNG.get()||item==WorkshopContent.BAT_GUANO.get())return 2;if(item==WorkshopContent.MUTANT_MEAT.get()||item==WorkshopContent.RAT_CARCASS.get()||item==WorkshopContent.SEWER_MEAT.get()||item==WorkshopContent.BAT_CARCASS.get()||item==WorkshopContent.BAT_MEAT.get())return 3;return -1;}
    static boolean firstHarvested(Container inv,int slots,Item item){
        for(int i=0;i<DistrictInventory.usable(inv,slots);i++)if(inv.getItem(i).is(item))return harvested(inv.getItem(i));
        return false;
    }
    static int firstGrade(Container inv,int slots,Item item){for(int i=0;i<DistrictInventory.usable(inv,slots);i++)if(inv.getItem(i).is(item))return grade(inv.getItem(i));return STANDARD;}
    static int firstTier(Container inv,int slots,Item item){for(int i=0;i<DistrictInventory.usable(inv,slots);i++)if(inv.getItem(i).is(item))return tier(inv.getItem(i));return 1;}
    static int quote(Container inv,int slots,Item item,int quantity,int fallback){int family=family(item),left=quantity,total=0;slots=DistrictInventory.usable(inv,slots);for(int i=0;i<slots&&left>0;i++){var s=inv.getItem(i);if(!s.is(item))continue;int n=Math.min(left,s.getCount()),t=item==WorkshopContent.MUTANT_MEAT.get()?3:item==WorkshopContent.RAT_DUNG.get()?1:tier(s);int v=family<0?fallback:DistrictBalance.resourceValue(family,t,grade(s));if(item==WorkshopContent.BAT_CARCASS.get()||item==WorkshopContent.RAT_CARCASS.get()||item==WorkshopContent.SEWER_MEAT.get())v=DistrictBalance.qualityValue(item==WorkshopContent.SEWER_MEAT.get()?ResourceAccess.meatValue(1):ResourceAccess.carcassValue(t),grade(s));total+=n*v;left-=n;}return total+left*fallback;}
    static int harvestedUnits(Container inv,int slots,Item item,int quantity){int left=quantity,total=0;slots=DistrictInventory.usable(inv,slots);for(int i=0;i<slots&&left>0;i++){var s=inv.getItem(i);if(!s.is(item))continue;int n=Math.min(left,s.getCount());if(harvested(s))total+=n;left-=n;}return total;}
    static ItemStack stack(Item item,int count,int grade){
        var s=new ItemStack(item,count);
        if(grade!=STANDARD){var data=s.get(DataComponents.CUSTOM_DATA);var tag=data==null?new CompoundTag():data.copyTag();tag.putInt("NdResourceGrade",grade);s.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
            s.set(DataComponents.LORE,new ItemLore(List.of(Component.literal(switch(grade){case 0->"Contaminado · no apto para cocina";case 2->"★★ Seleccionado";default->"★★★ Superior";}))));}
        return s;
    }
    // Select the same slots for quote and settlement; consume exactly the quoted grades.
    static int bonus(Container inv,int slots,Item item,int quantity){
        int left=quantity,bonus=0;slots=DistrictInventory.usable(inv,slots);for(int i=0;i<slots&&left>0;i++){var s=inv.getItem(i);if(!s.is(item))continue;int n=Math.min(left,s.getCount());bonus+=n*Math.max(0,grade(s)-1);left-=n;}return bonus;
    }
    static int millGrade(Container inv,int slots,Item item,int quantity){
        int left=quantity,min=PREMIUM;slots=DistrictInventory.usable(inv,slots);for(int i=0;i<slots&&left>0;i++){var s=inv.getItem(i);if(!s.is(item))continue;int n=Math.min(left,s.getCount());min=Math.min(min,grade(s));left-=n;}return left==0?min:-1;
    }
}
