package dev.cyberspace.workshop;

import dev.cyberspace.core.CombatRules.Weapon;
import dev.cyberspace.core.WeaponProgression;
import dev.cyberspace.core.CombatRules.Technology;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** A permanent district module slot, independent from TaCZ cosmetic attachments. */
final class WeaponFirmware {
    private WeaponFirmware(){}
    enum Module {
        RECOVERY("recovery", "Recuperador cinético", Technology.POWER,3,3,2,2),
        REGULATOR("regulator","Regulador de ciclo",Technology.POWER,6,5,3,3),
        CAPACITOR("capacitor", "Condensador de pulso",Technology.TECH,4,4,3,3),
        BUFFER("buffer","Acumulador aislado",Technology.TECH,8,6,4,4),
        COPROCESSOR("coprocessor", "Coprocesador neural",Technology.SMART,3,5,3,3),
        INTERFACE("interface","Interfaz de bajo consumo",Technology.SMART,7,7,4,4);
        final String id,label; final Technology type;final int scrap,electronics,rank,minTier;
        Module(String id,String label,Technology type,int scrap,int electronics,int rank,int minTier){this.id=id;this.label=label;this.type=type;this.scrap=scrap;this.electronics=electronics;this.rank=rank;this.minTier=minTier;}
        static Module parse(String id){for(var m:values())if(m.id.equals(id))return m;return null;}
    }
    static Module installed(ItemStack stack,Weapon w){
        var data=stack.get(DataComponents.CUSTOM_DATA);if(data==null||w==null)return null;
        var m=Module.parse(data.copyTag().getString("NdModule"));return m!=null&&m.type==w.technology()&&WeaponProgression.socket(w,WeaponQuality.tier(stack,w))&&WeaponQuality.tier(stack,w)>=m.minTier?m:null;
    }
    static void write(ItemStack stack,Module m){
        if(m==null)return;var data=stack.get(DataComponents.CUSTOM_DATA);var tag=data==null?new CompoundTag():data.copyTag();
        tag.putString("NdModule",m.id);stack.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
    }
    static boolean install(Container inv,int slots,ItemStack stack,Module m,int rank){
        var w=CombatArsenal.weapon(stack);
        if(w==null||m==null||w.technology()!=m.type||rank<m.rank||WeaponQuality.tier(stack,w)<m.minTier||!WeaponProgression.socket(w,WeaponQuality.tier(stack,w))||stack.getCount()!=1||installed(stack,w)!=null)return false;
        // Must be the exact item in inventory. No component duplication or detached writes.
        boolean held=false;for(int i=0;i<slots;i++)if(inv.getItem(i)==stack){held=true;break;}
        if(!held)return false;
        var scrap=WorkshopContent.SCRAP.get();var electronics=WorkshopContent.ELECTRONICS.get();
        if(InventoryOps.count(inv,slots,scrap)<m.scrap||InventoryOps.count(inv,slots,electronics)<m.electronics)return false;
        InventoryOps.take(inv,slots,scrap,m.scrap);InventoryOps.take(inv,slots,electronics,m.electronics);write(stack,m);inv.setChanged();return true;
    }
    static int stamina(Module m,int base){return m==Module.RECOVERY||m==Module.BUFFER?Math.max(5,base-3):m==Module.CAPACITOR||m==Module.REGULATOR?base+3:m==Module.INTERFACE?Math.max(5,base-2):base;}
    static int interval(Module m,int base){return m==Module.RECOVERY||m==Module.INTERFACE?base+4:m==Module.COPROCESSOR||m==Module.REGULATOR?Math.max(10,base-4):base;}
    static int charge(Module m,int base){return m==Module.CAPACITOR?Math.max(8,base-4):m==Module.BUFFER?base+6:base;}
    static int ram(Module m){return m==Module.COPROCESSOR?2:1;}
}
