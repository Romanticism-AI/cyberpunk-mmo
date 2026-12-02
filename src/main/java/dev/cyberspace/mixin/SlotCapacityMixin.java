package dev.cyberspace.mixin;
import dev.cyberspace.workshop.DistrictInventory;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Slot.class)
abstract class SlotCapacityMixin {
    @Inject(method="mayPlace",at=@At("HEAD"),cancellable=true)
    private void ndPlace(ItemStack stack,CallbackInfoReturnable<Boolean> ci){var s=(Slot)(Object)this;if(s.container instanceof Inventory i&&DistrictInventory.locked(i,s.getSlotIndex())||s.container instanceof dev.cyberspace.workshop.BackpackStorage b&&!b.canPlaceItem(s.getSlotIndex(),stack))ci.setReturnValue(false);}
}
