package dev.cyberspace.paper;
import java.util.*;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Cosmetic projections, never authoritative entities. Original two faction
 * agents have distinct silhouettes; native combat actor remains the hitbox. */
final class CombatantArt {
    static final int ENFORCER=726001,PULSE=726004;
    private final NamespacedKey key;
    private LivingEntity actor;private ItemDisplay body,weapon;private TextDisplay label;
    private Location last;private int phase,base,model;
    CombatantArt(JavaPlugin plugin){key=new NamespacedKey(plugin,"combatant_projection");}
    static ItemStack item(int id){ItemStack stack=new ItemStack(Material.PAPER);var m=stack.getItemMeta();m.setCustomModelData(id);stack.setItemMeta(m);return stack;}
    private void mark(Entity e){e.setPersistent(false);e.setGravity(false);e.setInvulnerable(true);e.getPersistentDataContainer().set(key,org.bukkit.persistence.PersistentDataType.BYTE,(byte)1);}
    static Location heldAt(Location source,boolean raised){
        double yaw=Math.toRadians(source.getYaw());double rightX=-Math.cos(yaw),rightZ=-Math.sin(yaw),forwardX=-Math.sin(yaw),forwardZ=Math.cos(yaw);
        Location p=source.clone().add(rightX*.35+forwardX*(raised?.45:.12),raised?1.17:.85,rightZ*.35+forwardZ*(raised?.45:.12));
        p.setPitch(0);p.setYaw(source.getYaw()+90);return p;
    }
    static ItemDisplay held(JavaPlugin plugin,Location loc,ItemStack item){
        return loc.getWorld().spawn(loc,ItemDisplay.class,d->{d.setPersistent(false);d.setGravity(false);d.setInvulnerable(true);d.getPersistentDataContainer().set(new NamespacedKey(plugin,"patrol_weapon_projection"),org.bukkit.persistence.PersistentDataType.BYTE,(byte)1);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);d.setBillboard(Display.Billboard.FIXED);d.setTeleportDuration(2);d.setItemStack(item);d.setTransformation(new Transformation(new Vector3f(),new Quaternionf(),new Vector3f(.7f),new Quaternionf()));});
    }
    void close(){if(body!=null&&body.isValid())body.remove();if(weapon!=null&&weapon.isValid())weapon.remove();if(label!=null&&label.isValid())label.remove();if(actor!=null&&actor.isValid()){actor.setInvisible(false);actor.setCustomNameVisible(true);}body=null;weapon=null;label=null;actor=null;last=null;}
    void sync(LivingEntity a,int baseModel,int weaponModel,boolean warning){
        if(a==null||!a.isValid()||a.isDead()){close();return;}
        Location loc=a.getLocation();if(!loc.getWorld().isChunkLoaded(loc.getBlockX()>>4,loc.getBlockZ()>>4)){close();return;}
        if(actor!=a||body==null||!body.isValid()||weapon==null||!weapon.isValid()||label==null||!label.isValid()||base!=baseModel||model!=weaponModel){
            close();actor=a;base=baseModel;model=weaponModel;phase=0;last=loc.clone();
            try{
                body=a.getWorld().spawn(loc.clone().add(0,.5,0),ItemDisplay.class,d->{mark(d);d.setBillboard(Display.Billboard.FIXED);d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);d.setItemStack(item(base));d.setTeleportDuration(2);});
                weapon=a.getWorld().spawn(heldAt(loc,false),ItemDisplay.class,d->{mark(d);d.setBillboard(Display.Billboard.FIXED);d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);d.setItemStack(item(model));d.setTeleportDuration(2);d.setTransformation(new Transformation(new Vector3f(),new Quaternionf(),new Vector3f(.7f),new Quaternionf()));});
                label=a.getWorld().spawn(loc.clone().add(0,2.1,0),TextDisplay.class,d->{mark(d);d.setBillboard(Display.Billboard.CENTER);d.setSeeThrough(false);d.setTeleportDuration(2);d.setViewRange(.5f);});
            }catch(RuntimeException ex){close();return;}
        }
        int next=warning?2:loc.distanceSquared(last)>.001?(phase==1?0:1):0;
        if(next!=phase){body.setItemStack(item(base+next));phase=next;}
        if(!body.teleport(loc.clone().add(0,.5,0))||!weapon.teleport(heldAt(loc,warning))||!label.teleport(loc.clone().add(0,2.1,0))){close();return;}
        Component title=a.customName();if(title!=null&&!Objects.equals(label.text(),title))label.text(title);
        a.setInvisible(true);a.setCustomNameVisible(false);last=loc.clone();
    }
}
