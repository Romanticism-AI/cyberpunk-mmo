package dev.cyberspace.paper;

import java.util.*;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.persistence.PersistentDataType;
import static dev.cyberspace.paper.ResidentRoutine.Role;

/** Native actors retain hitboxes, routing, interaction and economy. Original
 * display models are transient presentation only, with a native fallback. */
final class ResidentArt {
    static int base(Role role){return switch(role){
        case MARA -> 723001;
        case NELA -> 723004;
        case IVO -> 723007;
        case TARO -> 723010;
        case VERA -> 723013;
        case CLINIC -> 723016;
        case SIMA -> 723019;
        case LIO -> 723022;
        case ROOK -> 723025;
        case ADA -> 723028;
        case INES -> 723031;
        case RUI -> 723034;
        case NIKA -> 723037;
        case DANTE -> 723040;
        case GUARD_NORTH -> 723043;
        case GUARD_SOUTH -> 723046;
        case GUARD_EAST -> 723049;
        case GUARD_WEST -> 723052;
        case BRONCE -> 723055;
        case DRAZIC -> 723058;
        case COBRE -> 723061;
        case TIZA -> 723064;
        case SELENE -> 723067;
        case MORROW -> 723070;
        case AGUJA -> 723073;
        case VELO -> 723076;
        case TRAUMA -> 723079;
        case WATER_CLERK -> 723082;
        case DISPATCHER -> 723085;
        case NIGHT_COOK -> 723088;
        case CUSTOMS_CLERK -> 723091;
    };}
    private static ItemStack model(Role role,int phase){
        ItemStack item=new ItemStack(Material.PAPER);var m=item.getItemMeta();
        m.setCustomModelData(base(role)+phase);item.setItemMeta(m);return item;
    }
    private record Visual(Villager actor,ItemDisplay body,TextDisplay label,Location last,int phase,int gait){}
    private final Map<Role,Visual> visuals=new EnumMap<>(Role.class);
    private final NamespacedKey key;private final JavaPlugin plugin;private final Map<Role,ItemDisplay> weapons=new EnumMap<>(Role.class);
    ResidentArt(JavaPlugin plugin){this.plugin=plugin;key=new NamespacedKey(plugin,"resident_projection");}
    private void mark(Entity e,Role role){e.setPersistent(false);e.setGravity(false);e.setInvulnerable(true);e.getPersistentDataContainer().set(key,PersistentDataType.STRING,role.name());}
    private Location bodyAt(Location at){Location p=at.clone().add(0,.5,0);p.setPitch(0);return p;}
    private Location labelAt(Location at){Location p=at.clone().add(0,2.08,0);p.setPitch(0);return p;}
    private void removeWeapon(Role role){ItemDisplay w=weapons.remove(role);if(w!=null&&w.isValid())w.remove();}
    void remove(Role role){
        removeWeapon(role);Visual v=visuals.remove(role);if(v==null)return;
        if(v.body.isValid())v.body.remove();if(v.label.isValid())v.label.remove();
        if(v.actor.isValid()){v.actor.setInvisible(false);v.actor.setCustomNameVisible(true);}
    }
    void close(){for(Role role:List.copyOf(visuals.keySet()))remove(role);}
    void sync(Map<Role,Villager> actors){
        for(Role role:List.copyOf(visuals.keySet()))if(!actors.containsKey(role))remove(role);
        for(var row:actors.entrySet()){
            Role role=row.getKey();Villager a=row.getValue();
            if(!a.isValid()||a.isDead()||!a.getWorld().isChunkLoaded(a.getLocation().getBlockX()>>4,a.getLocation().getBlockZ()>>4)){remove(role);continue;}
            Location loc=a.getLocation();Visual v=visuals.get(role);
            if(v!=null&&(v.actor!=a||!v.body.isValid()||!v.label.isValid())){remove(role);v=null;}
            if(v==null){
                ItemDisplay body=a.getWorld().spawn(bodyAt(loc),ItemDisplay.class,e->{mark(e,role);e.setBillboard(Display.Billboard.FIXED);e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);e.setItemStack(model(role,0));e.setTeleportDuration(2);});
                TextDisplay label;
                try{label=a.getWorld().spawn(labelAt(loc),TextDisplay.class,e->{mark(e,role);e.setBillboard(Display.Billboard.CENTER);e.setSeeThrough(false);e.setViewRange(.5f);e.setTeleportDuration(2);});}
                catch(RuntimeException ex){body.remove();continue;}
                v=new Visual(a,body,label,loc.clone(),0,0);visuals.put(role,v);
            }
            boolean moved=v.last.distanceSquared(loc)>.0004;
            int gait=moved?(v.gait+1)%6:0,phase=moved?(gait<3?1:2):0;
            if(phase!=v.phase)v.body.setItemStack(model(role,phase));
            if(moved||Math.abs(loc.getYaw()-v.last.getYaw())>1){
                if(!v.body.teleport(bodyAt(loc))||!v.label.teleport(labelAt(loc))){remove(role);continue;}
            }
            Component title=a.customName()==null?Component.text(role.label):a.customName();
            if(!Objects.equals(v.label.text(),title))v.label.text(title);
            ItemStack held=a.getEquipment().getItemInMainHand();var meta=held.getItemMeta();
            if(held.getType()==Material.PAPER&&meta!=null&&meta.hasCustomModelData()&&meta.getCustomModelData()>=721001&&meta.getCustomModelData()<=721013){
                ItemDisplay w=weapons.get(role);Location weaponAt=CombatantArt.heldAt(loc,true);
                try{if(w==null||!w.isValid()){removeWeapon(role);w=CombatantArt.held(plugin,weaponAt,held);weapons.put(role,w);}else if(!held.equals(w.getItemStack()))w.setItemStack(held);
                    if(!w.teleport(weaponAt))removeWeapon(role);
                }catch(RuntimeException ex){removeWeapon(role);}
            }else removeWeapon(role);
            a.setInvisible(true);a.setCustomNameVisible(false);
            visuals.put(role,new Visual(a,v.body,v.label,loc.clone(),phase,gait));
        }
    }
}
