package dev.cyberspace.paper;
import java.util.*;
import dev.cyberspace.cyberware.Cyberware;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Exterior attachments only, never replaces skin, armor or item slots.
 * Owner is excluded from third-person overlays to avoid first-person occlusion. */
final class ImplantDisplays {
    private record Key(UUID player,Cyberware.Slot slot){}
    private record Visual(String part,ItemDisplay display){}
    private final Map<Key,Visual> active=new HashMap<>();
    private final JavaPlugin plugin;
    private final NamespacedKey key;
    ImplantDisplays(JavaPlugin plugin){this.plugin=plugin;key=new NamespacedKey(plugin,"implant_projection");}
    private void remove(Key k){Visual v=active.remove(k);if(v!=null&&v.display.isValid())v.display.remove();}
    void clear(UUID p){for(Key k:List.copyOf(active.keySet()))if(k.player.equals(p))remove(k);}
    void close(){for(Key k:List.copyOf(active.keySet()))remove(k);}
    private Location at(Player p,ImplantArt.Mount m){
        Location l=p.getLocation();float yaw=m.head()?p.getEyeLocation().getYaw():l.getYaw();
        double a=Math.toRadians(yaw),x=m.side()*Math.cos(a)-m.forward()*Math.sin(a),z=m.side()*Math.sin(a)+m.forward()*Math.cos(a);
        l.add(x,m.height()-(p.isSneaking()?.18:0),z);l.setYaw(yaw);l.setPitch(0);return l;
    }
    void sync(List<Player> players,Clinic clinic){
        Set<Key> seen=new HashSet<>();
        for(Player p:players){
            if(p.isSwimming()||p.isGliding()||p.isInsideVehicle()||p.isSleeping())continue;
            if(players.stream().noneMatch(other->other!=p&&other.getWorld()==p.getWorld()&&other.getLocation().distanceSquared(p.getLocation())<=24*24))continue;
            for(var row:ImplantArt.exterior(clinic.profile(p.getUniqueId())).entrySet()){
                Key k=new Key(p.getUniqueId(),row.getKey());String part=row.getValue();var mount=ImplantArt.mount(part);
                Location at=at(p,mount);
                if(!p.getWorld().isChunkLoaded(at.getBlockX()>>4,at.getBlockZ()>>4))continue;
                seen.add(k);Visual v=active.get(k);
                if(v!=null&&(!v.display.isValid()||!v.part.equals(part)||v.display.getWorld()!=p.getWorld())){remove(k);v=null;}
                if(v==null){
                    ItemStack item=new ItemStack(Material.PAPER);var meta=item.getItemMeta();meta.setCustomModelData(ImplantArt.model(part));item.setItemMeta(meta);
                    ItemDisplay d=p.getWorld().spawn(at,ItemDisplay.class,e->{
                        e.setPersistent(false);e.setGravity(false);e.setInvulnerable(true);e.getPersistentDataContainer().set(key,PersistentDataType.STRING,p.getUniqueId().toString());
                        e.setItemStack(item);e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);e.setTeleportDuration(2);
                        e.setTransformation(new Transformation(new Vector3f(),new Quaternionf(),new Vector3f(mount.scale()),new Quaternionf()));
                    });
                    p.hideEntity(plugin,d);v=new Visual(part,d);active.put(k,v);
                }
                if(!v.display.teleport(at))remove(k);
            }
        }
        for(Key k:List.copyOf(active.keySet()))if(!seen.contains(k))remove(k);
    }
}
