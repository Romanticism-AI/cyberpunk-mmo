package dev.cyberspace.workshop;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/** Real drinking animation and a returned bottle; only server can settle. */
final class FilteredWaterItem extends Item {
    FilteredWaterItem(){super(new Item.Properties().stacksTo(16));}
    @Override public UseAnim getUseAnimation(ItemStack s){return UseAnim.DRINK;}
    @Override public int getUseDuration(ItemStack s,LivingEntity e){return 24;}
    @Override public InteractionResultHolder<ItemStack> use(Level l,Player p,InteractionHand hand){
        var s=p.getItemInHand(hand);if(hand!=InteractionHand.MAIN_HAND)return InteractionResultHolder.pass(s);
        if(p instanceof ServerPlayer sp&&(!DistrictHydration.eligible(sp)||WorkshopLedger.get(sp.serverLevel()).hydration.water(sp.getUUID())==HydrationLedger.MAX))return InteractionResultHolder.fail(s);
        p.startUsingItem(hand);return InteractionResultHolder.consume(s);
    }
    @Override public ItemStack finishUsingItem(ItemStack s,Level l,LivingEntity e){
        if(!(e instanceof ServerPlayer p)||!DistrictHydration.eligible(p)||p.getMainHandItem()!=s)return s;
        var ledger=WorkshopLedger.get(p.serverLevel());var id=p.getUUID();
        if(ledger.hydration.water(id)==HydrationLedger.MAX)return s;
        if(!InventoryOps.exchange(p.getInventory(),36,new ItemStack[]{new ItemStack(this)},new ItemStack[]{new ItemStack(Items.GLASS_BOTTLE)}))return s;
        ledger.hydration.drink(id,HydrationLedger.WATER);ledger.setDirty();DistrictHydration.update(p);
        return p.getMainHandItem();
    }
}
