package dev.cyberspace.paper;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
/** Cosmetic native menu art; these paper carriers are never spendable inventory. */
final class DistrictArt {
    static final int CUTTING_BOARD=720001,COOKING_POT=720002;
    static int weapon(dev.cyberspace.core.CombatRules.Weapon w){return switch(w){
        case BATON -> 721001;
        case CUTTER -> 721002;
        case SIDEARM -> 721003;
        case REPEATER -> 721004;
        case SCATTER -> 721005;
        case TECH -> 721006;
        case SMART -> 721007;
        case INDUSTRIAL_RAM -> 721008;
        case ION_DRIVER -> 721009;
        case SHOCK -> 721010;
        case MONO -> 721011;
        case COMPACT -> 721012;
        case PRECISION -> 721013;
    };}
    private enum Basic {WRENCH}
    static int wrench(){return switch(Basic.WRENCH){case WRENCH -> 721014;};}
    static int tool(AdvancedRecovery.Tool t){return switch(t){
        case HAMMER -> 721015;
        case DRILL -> 721016;
        case CIRCUIT -> 721017;
        case CORER -> 721018;
        case SCOOP -> 721019;
        case SAMPLER -> 721020;
    };}
    private DistrictArt(){}
    static ItemStack apply(ItemStack item,int model){
        if(model!=CUTTING_BOARD&&model!=COOKING_POT&&(model<721001||model>721020)&&(model<725001||model>725012)&&(model<MaterialArt.FIRST||model>MaterialArt.LAST))throw new IllegalArgumentException("Model ID");
        ItemMeta original=item.getItemMeta();
        ItemStack carrier=new ItemStack(Material.PAPER);
        ItemMeta meta=carrier.getItemMeta();
        meta.displayName(original.displayName());meta.lore(original.lore());meta.setCustomModelData(model);
        carrier.setItemMeta(meta);return carrier;
    }
}
