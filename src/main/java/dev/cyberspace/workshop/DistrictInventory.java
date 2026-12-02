package dev.cyberspace.workshop;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Server-owned capacity. One bag in hotbar grants six slots; no nested expansion. */
public final class DistrictInventory {
    public static final int BASE=9, WITH_BAG=15;
    private DistrictInventory(){}
    public static boolean enabled(Inventory inv){
        if(!(inv.player instanceof ServerPlayer p)||p.isCreative()||p.isSpectator())return false;
        var w=WorkshopLedger.get(p.serverLevel().getServer().overworld());return w.mapBound()&&w.inventoryLimited();
    }
    public static int capacity(Inventory inv){
        if(!enabled(inv))return 36;
        for(int i=0;i<BASE;i++)if(inv.getItem(i).is(WorkshopContent.BACKPACK.get()))return WITH_BAG;
        return BASE;
    }
    static int usable(Container inv,int slots){return inv instanceof Inventory i?Math.min(slots,capacity(i)):slots;}
    public static boolean locked(Inventory inv,int slot){return slot>=capacity(inv)&&slot<36;}
    public static int free(Inventory inv){for(int i=0;i<capacity(inv);i++)if(inv.getItem(i).isEmpty())return i;return -1;}
    public static int merge(Inventory inv,ItemStack stack){
        int selected=inv.selected;if(selected>=0&&selected<capacity(inv)&&mergeable(inv,selected,stack))return selected;
        for(int i=0;i<capacity(inv);i++)if(mergeable(inv,i,stack))return i;return -1;
    }
    private static boolean mergeable(Inventory inv,int i,ItemStack stack){var s=inv.getItem(i);return !s.isEmpty()&&ItemStack.isSameItemSameComponents(s,stack)&&s.getCount()<Math.min(s.getMaxStackSize(),inv.getMaxStackSize());}
    /** Fallback for external mods, direct slot writes and removing a filled bag. No deletion. */
    static void reconcile(ServerPlayer p){
        var inv=p.getInventory();if(!enabled(inv)||!p.isAlive())return;
        for(int i=capacity(inv);i<36;i++){
            var original=inv.getItem(i);if(original.isEmpty())continue;
            var moving=original.copy();inv.setItem(i,ItemStack.EMPTY);
            inv.add(moving);
            if(!moving.isEmpty()&&p.drop(moving,false)==null)inv.setItem(i,moving);
            inv.setChanged();p.displayClientMessage(net.minecraft.network.chat.Component.literal("Inventario limitado · objetos excedentes recolocados o soltados."),true);
        }
    }
}
