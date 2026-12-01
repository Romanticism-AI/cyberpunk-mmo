package dev.cyberspace.workshop;

import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import dev.cyberspace.game.StreetNpc;

/** Offhand pulse barrier: consumes a physical cell and device durability on a valid hit. */
public final class CombatDefense {
    private CombatDefense(){}
    private static final WeakHashMap<ServerPlayer,Long> ready=new WeakHashMap<>();
    public static void damage(LivingIncomingDamageEvent e){
        if(e.isCanceled()||!(e.getEntity() instanceof ServerPlayer p)||!(e.getSource().getEntity() instanceof StreetNpc)||!DistrictCombat.inStreet(p)||e.getAmount()<=0)return;
        var item=p.getOffhandItem();if(!item.is(CombatArsenal.FIELD_GUARD.get()))return;
        long now=p.serverLevel().getGameTime();if(now<ready.getOrDefault(p,0L))return;
        if(InventoryOps.count(p.getInventory(),36,CombatArsenal.CELL.get())<1)return;
        InventoryOps.take(p.getInventory(),36,CombatArsenal.CELL.get(),1);p.getInventory().setChanged();
        item.hurtAndBreak(1,p,EquipmentSlot.OFFHAND);
        ready.put(p,now+100);e.setAmount(e.getAmount()*.55f);
        DistrictCombat.message(p,"Barrera de pulso · celda consumida · 5 s de recarga");
    }
}
