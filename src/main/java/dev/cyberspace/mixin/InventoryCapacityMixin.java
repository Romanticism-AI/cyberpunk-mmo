package dev.cyberspace.mixin;
import dev.cyberspace.workshop.DistrictInventory;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Inventory.class)
abstract class InventoryCapacityMixin {
    @Inject(method="getFreeSlot",at=@At("HEAD"),cancellable=true)
    private void ndFree(CallbackInfoReturnable<Integer> ci){var i=(Inventory)(Object)this;if(DistrictInventory.enabled(i))ci.setReturnValue(DistrictInventory.free(i));}
    @Inject(method="getSlotWithRemainingSpace",at=@At("HEAD"),cancellable=true)
    private void ndMerge(ItemStack stack,CallbackInfoReturnable<Integer> ci){var i=(Inventory)(Object)this;if(DistrictInventory.enabled(i))ci.setReturnValue(DistrictInventory.merge(i,stack));}
    @Inject(method="add(ILnet/minecraft/world/item/ItemStack;)Z",at=@At("HEAD"),cancellable=true)
    private void ndAdd(int slot,ItemStack stack,CallbackInfoReturnable<Boolean> ci){var i=(Inventory)(Object)this;if(DistrictInventory.locked(i,slot))ci.setReturnValue(false);}
}
