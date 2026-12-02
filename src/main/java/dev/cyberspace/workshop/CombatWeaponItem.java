package dev.cyberspace.workshop;

import dev.cyberspace.core.CombatRules.Weapon;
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

final class CombatWeaponItem extends Item {
    final Weapon weapon;
    CombatWeaponItem(Weapon weapon){super(new Item.Properties().stacksTo(1));this.weapon=weapon;}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        var stack=player.getItemInHand(hand);if(hand!=InteractionHand.MAIN_HAND)return InteractionResultHolder.pass(stack);
        if(player instanceof ServerPlayer p){
            if(p.isShiftKeyDown())DistrictCombat.reload(p);else DistrictCombat.fire(p);
        }
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide());
    }
    @Override public void appendHoverText(ItemStack s,Item.TooltipContext context,List<Component> lines,TooltipFlag flag){
        lines.add(Component.literal(weapon.technology()+" / "+weapon.family.name()+" · T"+WeaponQuality.tier(s,weapon)+" · "+weapon.damage+" daño base · "+weapon.range+" alcance"));
        if(!weapon.melee())lines.add(Component.literal("Cargador "+CombatArsenal.magazine(s,weapon)+"/"+weapon.capacity+" · Mayús + clic derecho: recarga"));
        var module=WeaponFirmware.installed(s,weapon);if(module!=null)lines.add(Component.literal("Módulo: "+module.label));
        lines.add(Component.literal("Clic derecho: usar · sólo contrato de combate en calle pública"));
        if(weapon.charge>0)lines.add(Component.literal("Primer clic carga el pulso; segundo clic al estar preparado"));
    }
}
