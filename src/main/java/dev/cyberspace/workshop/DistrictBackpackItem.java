package dev.cyberspace.workshop;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.TooltipFlag;
import java.util.List;

final class DistrictBackpackItem extends Item {
    DistrictBackpackItem(){super(new Properties().stacksTo(1));}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        var item=player.getItemInHand(hand);
        if(hand!=InteractionHand.MAIN_HAND)return InteractionResultHolder.pass(item);
        if(player instanceof ServerPlayer p)return BackpackService.equip(p)==1?InteractionResultHolder.consume(ItemStack.EMPTY):InteractionResultHolder.fail(item);
        return InteractionResultHolder.success(item);
    }
    @Override public boolean canFitInsideContainerItems(){return false;}
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flags){
        lines.add(Component.literal("9 espacios · clic derecho para equipar"));
    }
}
