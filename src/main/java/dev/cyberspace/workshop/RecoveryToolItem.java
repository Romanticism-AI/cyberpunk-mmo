package dev.cyberspace.workshop;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
/** Native durability and a readable profession/power requirement. Not a weapon or vanilla mining tool. */
final class RecoveryToolItem extends Item {
    private final RecoveryTiers.Tool tool;
    RecoveryToolItem(RecoveryTiers.Tool t){super(new Properties().durability(t.durability));tool=t;}
    @Override public void appendHoverText(ItemStack s,Item.TooltipContext ctx,List<Component> lines,TooltipFlag flag){
        lines.add(Component.literal("Poder de extracción "+tool.power+" · Recolector N"+tool.rank));
        lines.add(Component.literal("Integridad: "+(s.getMaxDamage()-s.getDamageValue())+"/"+s.getMaxDamage()+" usos"));
        lines.add(Component.literal("Desmontaje de nodos · mantenimiento en W01 (Taro)"));
    }
}
