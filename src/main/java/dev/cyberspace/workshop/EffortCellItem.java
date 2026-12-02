package dev.cyberspace.workshop;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Fictional in-game consumable; no effect on vanilla health or actual chemistry. */
final class EffortCellItem extends Item {
    EffortCellItem(){super(new Item.Properties().stacksTo(16));}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        var stack=player.getItemInHand(hand);
        if(hand!=InteractionHand.MAIN_HAND)return InteractionResultHolder.pass(stack);
        if(player instanceof ServerPlayer p){
            if(!DistrictCombat.eligible(p)||stack.isEmpty())return InteractionResultHolder.fail(stack);
            var l=WorkshopLedger.get(p.serverLevel());
            if(!l.combat.restoreEffort(p.getUUID(),l.activeTicks())){
                p.sendSystemMessage(Component.literal("Celda no utilizada: necesitas al menos 30 de esfuerzo gastado y recarga lista."));return InteractionResultHolder.fail(stack);
            }
            stack.shrink(1);p.getInventory().setChanged();l.setDirty();
            p.displayClientMessage(Component.literal("Esfuerzo +30 · recarga de celda 60 s activos"),true);
        }
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide());
    }
    @Override public void appendHoverText(ItemStack s,Item.TooltipContext context,List<Component> lines,TooltipFlag flag){
        lines.add(Component.literal("Restaura 30 de esfuerzo de combate."));
        lines.add(Component.literal("Requiere 30 de esfuerzo gastado · 60 s activos entre usos."));
        lines.add(Component.literal("Producto ficticio de Q01 · sólo dentro del distrito activo."));
    }
}
