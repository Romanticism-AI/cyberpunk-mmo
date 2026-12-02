package dev.cyberspace.workshop;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import dev.cyberspace.game.StreetNpc;

/** Offhand pulse barrier: consumes a physical cell and device durability on a valid hit. */
public final class CombatDefense {
    private CombatDefense(){}
    static int delay(java.util.EnumSet<DistrictTalents.Talent> perks){return perks.contains(DistrictTalents.Talent.BARRIER_CAPACITOR)?60:100;}
    static float factor(java.util.EnumSet<DistrictTalents.Talent> perks){return perks.contains(DistrictTalents.Talent.BARRIER_TUNING)?.40f:.55f;}
    public static void damage(LivingIncomingDamageEvent e){
        if(!TaczCompatibility.lab()||e.isCanceled()||!(e.getEntity() instanceof ServerPlayer p)||!(e.getSource().getEntity() instanceof StreetNpc)||!DistrictCombat.inStreet(p)||e.getAmount()<=0)return;
        var item=p.getOffhandItem();if(!item.is(CombatArsenal.FIELD_GUARD.get()))return;
        var l=WorkshopLedger.get(p.serverLevel());long now=l.activeTicks();var id=p.getUUID();var perks=DistrictTalentRuntime.active(p);if(!l.combat.defenseReady(id,now))return;
        if(InventoryOps.count(p.getInventory(),36,CombatArsenal.CELL.get())<1)return;
        if(!l.combat.defend(id,now,delay(perks)))return;l.setDirty();
        InventoryOps.take(p.getInventory(),36,CombatArsenal.CELL.get(),1);p.getInventory().setChanged();
        item.hurtAndBreak(1,p,EquipmentSlot.OFFHAND);
        e.setAmount(e.getAmount()*factor(perks));
        DistrictCombat.message(p,"Barrera de pulso · celda consumida · "+delay(perks)/20+" s de recarga");
    }
}
