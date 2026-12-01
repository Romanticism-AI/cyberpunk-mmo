package dev.cyberspace.workshop;
import dev.cyberspace.core.WeaponProgression;
import dev.cyberspace.core.CombatRules.Weapon;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.Container;

final class WeaponQuality {
    private WeaponQuality(){}
    static int tier(ItemStack s,Weapon w){
        var data=s.get(DataComponents.CUSTOM_DATA);
        return WeaponProgression.validated(w,data==null?0:data.copyTag().getInt("NdTier")).number;
    }
    static void write(ItemStack s,Weapon w,int value){
        var data=s.get(DataComponents.CUSTOM_DATA);var tag=data==null?new CompoundTag():data.copyTag();
        tag.putInt("NdTier",WeaponProgression.validated(w,value).number);s.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
    }
    static boolean upgrade(Container inv,int slots,ItemStack s,int level,int rank,boolean blueprint,int familiarity){
        var w=CombatArsenal.weapon(s);if(w==null||s.getCount()!=1||!WeaponProgression.mayUpgrade(w,tier(s,w),level,rank,blueprint,familiarity))return false;
        boolean owned=false;for(int i=0;i<slots;i++)if(inv.getItem(i)==s){owned=true;break;}if(!owned)return false;
        var scrap=WorkshopContent.SCRAP.get();var el=WorkshopContent.ELECTRONICS.get();
        int a=WeaponProgression.upgradeScrap(w),b=WeaponProgression.upgradeElectronics(w);
        if(InventoryOps.count(inv,slots,scrap)<a||InventoryOps.count(inv,slots,el)<b)return false;
        InventoryOps.take(inv,slots,scrap,a);InventoryOps.take(inv,slots,el,b);write(s,w,tier(s,w)+1);inv.setChanged();return true;
    }
}
