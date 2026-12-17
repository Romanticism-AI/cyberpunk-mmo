package dev.cyberspace.paper;
import org.bukkit.World;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.hanging.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;

/** Dedicated district protection: native resources are not ledger resources.
 * Do not cancel arbitrary physics or affect other worlds. */
final class WorldProtection implements Listener{
    private final World world;
    WorldProtection(World world){this.world=world;}
    private boolean resident(org.bukkit.entity.Player p){return p.getWorld()==world&&!p.hasPermission("district.admin");}
    @EventHandler public void protect0(BlockIgniteEvent e){if(e.getBlock().getWorld()==world)e.setCancelled(true);}
    @EventHandler public void protect1(BlockBurnEvent e){if(e.getBlock().getWorld()==world)e.setCancelled(true);}
    @EventHandler public void protect2(BlockSpreadEvent e){if(e.getBlock().getWorld()==world)e.setCancelled(true);}
    @EventHandler public void protect3(BlockFormEvent e){if(e.getBlock().getWorld()==world)e.setCancelled(true);}
    @EventHandler public void protect4(BlockFadeEvent e){if(e.getBlock().getWorld()==world)e.setCancelled(true);}
    @EventHandler public void protect5(BlockGrowEvent e){if(e.getBlock().getWorld()==world)e.setCancelled(true);}
    @EventHandler public void protect6(BlockFertilizeEvent e){if(e.getBlock().getWorld()==world)e.setCancelled(true);}
    @EventHandler public void protect7(LeavesDecayEvent e){if(e.getBlock().getWorld()==world)e.setCancelled(true);}
    @EventHandler public void protect8(BlockFromToEvent e){if(e.getBlock().getWorld()==world)e.setCancelled(true);}
    @EventHandler public void protect9(BlockPistonExtendEvent e){if(e.getBlock().getWorld()==world)e.setCancelled(true);}
    @EventHandler public void protect10(BlockPistonRetractEvent e){if(e.getBlock().getWorld()==world)e.setCancelled(true);}
    @EventHandler public void protect11(EntityChangeBlockEvent e){if(e.getBlock().getWorld()==world)e.setCancelled(true);}
    @EventHandler public void protect12(HangingBreakEvent e){if(e.getEntity().getWorld()==world)e.setCancelled(true);}
    @EventHandler public void protect13(EntityPickupItemEvent e){if(e.getEntity().getWorld()==world)e.setCancelled(true);}
    @EventHandler public void protect14(ItemSpawnEvent e){if(e.getLocation().getWorld()==world)e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void residentUse0(PlayerBucketEmptyEvent e){if(resident(e.getPlayer()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void residentUse1(PlayerBucketFillEvent e){if(resident(e.getPlayer()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void residentUse2(PlayerArmorStandManipulateEvent e){if(resident(e.getPlayer()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void residentUse3(PlayerItemConsumeEvent e){if(resident(e.getPlayer()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void residentUse4(PlayerFishEvent e){if(resident(e.getPlayer()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void residentUse5(PlayerInteractEntityEvent e){if(resident(e.getPlayer()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void residentUse6(PlayerInteractAtEntityEvent e){if(resident(e.getPlayer()))e.setCancelled(true);}
    @EventHandler public void tree(org.bukkit.event.world.StructureGrowEvent e){if(e.getWorld()==world)e.setCancelled(true);}
    @EventHandler public void blockExplosion(BlockExplodeEvent e){if(e.getBlock().getWorld()==world){e.blockList().clear();e.setCancelled(true);}}
    @EventHandler public void explosion(EntityExplodeEvent e){if(e.getLocation().getWorld()==world){e.blockList().clear();e.setCancelled(true);}}
    @EventHandler public void hangPlace(HangingPlaceEvent e){if(e.getEntity().getWorld()==world&&e.getPlayer()!=null&&resident(e.getPlayer()))e.setCancelled(true);}
    @EventHandler public void hopper(InventoryMoveItemEvent e){var a=e.getSource().getLocation();var b=e.getDestination().getLocation();if(a!=null&&a.getWorld()==world||b!=null&&b.getWorld()==world)e.setCancelled(true);}
    @EventHandler public void spawn(CreatureSpawnEvent e){
        if(e.getLocation().getWorld()==world&&e.getSpawnReason()!=CreatureSpawnEvent.SpawnReason.CUSTOM&&e.getSpawnReason()!=CreatureSpawnEvent.SpawnReason.COMMAND)e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGHEST) public void nativeExperience(PlayerExpChangeEvent e){if(resident(e.getPlayer()))e.setAmount(0);}
    @EventHandler(priority=EventPriority.HIGHEST) public void nativeUse(PlayerInteractEvent e){
        if(resident(e.getPlayer())&&(e.getAction()==Action.RIGHT_CLICK_BLOCK||e.getAction()==Action.RIGHT_CLICK_AIR||e.getAction()==Action.PHYSICAL))e.setCancelled(true);
    }
}
