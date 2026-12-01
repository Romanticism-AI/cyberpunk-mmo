package dev.cyberspace.workshop;

import java.util.EnumSet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import static dev.cyberspace.workshop.DistrictTalents.Talent;

/** Material-backed repairs and fabrication. No kit or armor is created by a cooldown alone. */
final class RpgFieldEngineering {
    private RpgFieldEngineering(){}
    static int repairCost(EnumSet<Talent> perks){return perks.contains(Talent.MATERIAL_EFFICIENCY)?1:2;}
    static int repairPercent(EnumSet<Talent> perks){return perks.contains(Talent.FIELD_ENGINEER)?25:perks.contains(Talent.FIELD_TECH)?15:10;}
    static boolean repair(ServerPlayer p,EnumSet<Talent> perks){
        if(!perks.contains(Talent.TOOL_PATCH))return false;
        for(var slot:java.util.List.of(EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.HEAD,EquipmentSlot.FEET)){
            var item=p.getItemBySlot(slot);
            if(item.isDamageableItem()&&item.getDamageValue()>0)return repair(p.getInventory(),36,item,perks);
        }return false;
    }
    static boolean repair(Container inv,int slots,ItemStack item,EnumSet<Talent> perks){
        if(!perks.contains(Talent.TOOL_PATCH)||!item.isDamageableItem()||item.getDamageValue()<=0)return false;
        int cost=repairCost(perks);
        if(InventoryOps.count(inv,slots,WorkshopContent.SCRAP.get())<cost)return false;
        InventoryOps.take(inv,slots,WorkshopContent.SCRAP.get(),cost);inv.setChanged();
        item.setDamageValue(Math.max(0,item.getDamageValue()-Math.max(1,item.getMaxDamage()*repairPercent(perks)/100)));return true;
    }
    static boolean craft(Container inv,int slots){
        var scrap=WorkshopContent.SCRAP.get();var electronics=WorkshopContent.ELECTRONICS.get();
        if(InventoryOps.count(inv,slots,scrap)<3||InventoryOps.count(inv,slots,electronics)<1)return false;
        var copy=new SimpleContainer(slots);
        for(int i=0;i<slots;i++)copy.setItem(i,inv.getItem(i).copy());
        InventoryOps.take(copy,slots,scrap,3);InventoryOps.take(copy,slots,electronics,1);
        var plan=InventoryOps.planAdd(copy,slots,WorkshopContent.REPAIR_KIT.get(),1);
        if(plan==null)return false;InventoryOps.apply(inv,plan);return true;
    }
    static boolean craft(ServerPlayer p,WorkshopLedger l,EnumSet<Talent> perks){
        return perks.contains(Talent.KIT_FABRICATION)&&MechanicService.accessible(p,l)&&craft(p.getInventory(),36);
    }
}
