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
    private final boolean dirty;
    FilteredWaterItem(){this(false);}
    FilteredWaterItem(boolean dirty){super(new Item.Properties().stacksTo(16));this.dirty=dirty;}
    @Override public void appendHoverText(ItemStack s,Item.TooltipContext c,java.util.List<net.minecraft.network.chat.Component> lines,net.minecraft.world.item.TooltipFlag f){lines.add(net.minecraft.network.chat.Component.literal(dirty?"Agua contaminada · +3 hidratación o -1; riesgo de hambre, náuseas y veneno.":"Agua potable · +8 hidratación; devuelve la botella."));}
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
        var plan=InventoryOps.planConsumeSlot(p.getInventory(),36,p.getInventory().selected,s,new ItemStack(Items.GLASS_BOTTLE));
        if(plan==null){p.displayClientMessage(net.minecraft.network.chat.Component.literal("Necesitas espacio para la botella vacía."),true);return s;}
        InventoryOps.apply(p.getInventory(),plan);
        if(dirty){boolean sick=p.getRandom().nextInt(100)<65;ledger.hydration.dirtyDrink(id,sick);if(sick){p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.HUNGER,400,0));p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.CONFUSION,200,0));}if(p.getRandom().nextInt(100)<25)p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON,120,0));}else ledger.hydration.drink(id,HydrationLedger.WATER);ledger.setDirty();DistrictHydration.update(p);
        return p.getMainHandItem();
    }
}
