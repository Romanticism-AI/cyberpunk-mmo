package dev.cyberspace.paper;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
/** Cosmetic native menu art; these paper carriers are never spendable inventory. */
final class DistrictArt {
    static final int CUTTING_BOARD=720001,COOKING_POT=720002;
    private DistrictArt(){}
    static ItemStack apply(ItemStack item,int model){
        if(model!=CUTTING_BOARD&&model!=COOKING_POT)throw new IllegalArgumentException("Model ID");
        ItemMeta original=item.getItemMeta();
        ItemStack carrier=new ItemStack(Material.PAPER);
        ItemMeta meta=carrier.getItemMeta();
        meta.displayName(original.displayName());meta.lore(original.lore());meta.setCustomModelData(model);
        carrier.setItemMeta(meta);return carrier;
    }
}
