package dev.cyberspace.paper;

import java.util.UUID;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/** Inert paper carriers, scoped to the resident and slot. The ledger remains authoritative.
 * No ordinary inventory item is ever replaced, even in an occupied hotbar slot. */
final class EquipmentPresentation implements Listener {
    private final NamespacedKey key;
    private final Predicate<Player> admitted;
    private final ResidentEconomy economy;
    private final StreetEquipment equipment;
    private final AdvancedRecovery advanced;
    EquipmentPresentation(JavaPlugin plugin,Predicate<Player> admitted,ResidentEconomy economy,StreetEquipment equipment,AdvancedRecovery advanced){
        this.key=new NamespacedKey(plugin,"equipment_projection");
        this.admitted=admitted;this.economy=economy;this.equipment=equipment;this.advanced=advanced;
    }
    private boolean tagged(ItemStack item){
        return item!=null&&item.hasItemMeta()&&item.getItemMeta().getPersistentDataContainer().has(key,PersistentDataType.STRING);
    }
    private String signature(Player p,int slot,int model){return p.getUniqueId()+":"+slot+":"+model;}
    private boolean exact(Player p,ItemStack item,int slot,int model){
        if(!PresentationPolicy.valid(slot,model)||!tagged(item)||item.getType()!=Material.PAPER||item.getAmount()!=1)return false;
        var meta=item.getItemMeta();
        return meta.hasCustomModelData()&&meta.getCustomModelData()==model&&signature(p,slot,model).equals(meta.getPersistentDataContainer().get(key,PersistentDataType.STRING));
    }
    private record Visual(int model,String label,String detail){}
    private Visual desired(Player p,int slot){
        UUID id=p.getUniqueId();
        if(slot==PresentationPolicy.WEAPON){
            var w=equipment.equipped(id);return w==null?null:new Visual(DistrictArt.weapon(w),w.label+" · T"+equipment.tier(id,w)+" · "+equipment.finish(id,w).label,"Equipo registrado · F: activar / agachado+F: recargar");
        }
        if(slot==PresentationPolicy.BASIC)return economy.wrenchEquipped(id)&&economy.wrenchOwned(id)&&economy.wrenchDurability(id)>0?new Visual(DistrictArt.wrench(),"Llave de desmontaje","Herramienta registrada · recuperación T1"):null;
        if(slot==PresentationPolicy.ADVANCED){
            var t=advanced.equipped(id);return t!=null&&advanced.owns(id,t)&&advanced.durability(id,t)>0?new Visual(DistrictArt.tool(t),t.label,"Herramienta registrada · recuperación avanzada"):null;
        }
        return null;
    }
    private ItemStack carrier(Player p,int slot,Visual visual){
        ItemStack item=new ItemStack(Material.PAPER);
        var meta=item.getItemMeta();
        meta.displayName(Component.text(visual.label));meta.lore(java.util.List.of(Component.text(visual.detail),Component.text("Proyección · no transferible")));
        meta.setCustomModelData(visual.model);meta.getPersistentDataContainer().set(key,PersistentDataType.STRING,signature(p,slot,visual.model));item.setItemMeta(meta);return item;
    }
    void clear(Player p){
        var inv=p.getInventory();
        for(int i=0;i<inv.getSize();i++)if(tagged(inv.getItem(i)))inv.setItem(i,null);
        if(tagged(p.getItemOnCursor()))p.setItemOnCursor(null);
    }
    void sync(Player p){
        if(!admitted.test(p)){clear(p);return;}
        var inv=p.getInventory();
        for(int slot=0;slot<inv.getSize();slot++){
            ItemStack item=inv.getItem(slot);
            Visual wanted=slot<=2?desired(p,slot):null;
            int model=wanted==null?0:wanted.model;
            var action=PresentationPolicy.reconcile(slot,item==null||item.getType().isAir(),tagged(item),exact(p,item,slot,model),model);
            switch(action){case REMOVE->inv.setItem(slot,null);case PLACE,REPLACE->inv.setItem(slot,carrier(p,slot,wanted));case KEEP->{}}
        }
        if(tagged(p.getItemOnCursor()))p.setItemOnCursor(null);
    }
    boolean hand(Player p,int slot){
        ItemStack item=p.getInventory().getItemInMainHand();
        if(item.getType().isAir())return true; // existing command and empty-hand fallback
        if(p.getInventory().getHeldItemSlot()!=slot||!admitted.test(p))return false;
        Visual wanted=desired(p,slot);
        return wanted!=null&&exact(p,item,slot,wanted.model);
    }
    boolean visibleWeapon(Player p){return tagged(p.getInventory().getItemInMainHand())&&hand(p,PresentationPolicy.WEAPON);}
    @EventHandler(priority=EventPriority.HIGHEST) public void click(InventoryClickEvent e){
        if(!(e.getWhoClicked() instanceof Player p))return;
        int hot=e.getHotbarButton();
        if(tagged(e.getCurrentItem())||tagged(e.getCursor())||hot>=0&&tagged(p.getInventory().getItem(hot))||e.getClick()==ClickType.SWAP_OFFHAND&&tagged(p.getInventory().getItemInOffHand()))e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGHEST) public void drag(InventoryDragEvent e){if(tagged(e.getOldCursor())||e.getNewItems().values().stream().anyMatch(this::tagged))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void swap(PlayerSwapHandItemsEvent e){if(tagged(e.getMainHandItem())||tagged(e.getOffHandItem()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void drop(PlayerDropItemEvent e){if(tagged(e.getItemDrop().getItemStack()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void pickup(EntityPickupItemEvent e){if(tagged(e.getItem().getItemStack())){e.setCancelled(true);e.getItem().remove();}}
    @EventHandler(priority=EventPriority.HIGHEST) public void spawn(ItemSpawnEvent e){if(tagged(e.getEntity().getItemStack()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void move(InventoryMoveItemEvent e){if(tagged(e.getItem()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void craft(PrepareItemCraftEvent e){for(ItemStack item:e.getInventory().getMatrix())if(tagged(item)){e.getInventory().setResult(null);return;}}
    @EventHandler(priority=EventPriority.MONITOR) public void join(PlayerJoinEvent e){clear(e.getPlayer());}
    @EventHandler(priority=EventPriority.MONITOR) public void quit(PlayerQuitEvent e){clear(e.getPlayer());}
    @EventHandler(priority=EventPriority.MONITOR) public void world(PlayerChangedWorldEvent e){clear(e.getPlayer());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void mode(PlayerGameModeChangeEvent e){clear(e.getPlayer());}
    @EventHandler(priority=EventPriority.HIGHEST) public void death(PlayerDeathEvent e){e.getDrops().removeIf(this::tagged);clear(e.getEntity());}
}
