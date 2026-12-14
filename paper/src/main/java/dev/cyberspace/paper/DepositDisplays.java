package dev.cyberspace.paper;

import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Bounded read-only visuals above actual resource markers. No collision or loot. */
final class DepositDisplays {
    static final int SCRAP1=724001,SCRAP2=724002,SCRAP3=724003,EL1=724004,EL2=724005,EL3=724006,SUB3=724007,EMPTY=724008;
    record Entry(String key,Location at,String title,int model,DepositState.View state,int stock){}
    private record Visual(ItemDisplay model,TextDisplay text,int modelId,Component label){}
    private final NamespacedKey key;
    private final Map<String,Visual> active=new HashMap<>();
    DepositDisplays(JavaPlugin plugin){key=new NamespacedKey(plugin,"deposit_visual");}
    private void mark(Entity e,String id){e.setPersistent(false);e.setGravity(false);e.setInvulnerable(true);e.getPersistentDataContainer().set(key,PersistentDataType.STRING,id);}
    private ItemStack item(int model){ItemStack item=new ItemStack(Material.PAPER);var m=item.getItemMeta();m.setCustomModelData(model);item.setItemMeta(m);return item;}
    private void remove(String id){Visual v=active.remove(id);if(v!=null){if(v.model.isValid())v.model.remove();if(v.text.isValid())v.text.remove();}}
    void close(){for(String id:List.copyOf(active.keySet()))remove(id);}
    void sync(List<Entry> entries,List<Player> players){
        Set<String> visible=new HashSet<>();
        for(Entry e:entries){
            Location at=e.at;
            if(!at.getWorld().isChunkLoaded(at.getBlockX()>>4,at.getBlockZ()>>4)||!at.clone().add(0,1,0).getBlock().isPassable()||
                players.stream().noneMatch(p->p.getLocation().distanceSquared(at)<=24*24))continue;
            visible.add(e.key);
            var state=e.state.status();
            int mid=state==DepositState.Status.AVAILABLE||state==DepositState.Status.RESERVED?e.model:EMPTY;
            Component line=switch(state){
                case AVAILABLE->Component.text("DISPONIBLE"+(e.stock>=0?" · "+e.stock+" u.":""),NamedTextColor.GREEN);
                case RESERVED->Component.text("EN EXTRACCIÓN",NamedTextColor.YELLOW);
                case RECOVERING->Component.text("REGENERACIÓN · "+e.state.seconds()+" s",NamedTextColor.GOLD);
                case DEPLETED->Component.text("SIN EXISTENCIAS",NamedTextColor.RED);
            };
            Component label=Component.text(e.title,NamedTextColor.WHITE).append(Component.newline()).append(line);
            Visual v=active.get(e.key);
            if(v!=null&&(!v.model.isValid()||!v.text.isValid())){remove(e.key);v=null;}
            if(v==null){
                ItemDisplay model=at.getWorld().spawn(at.clone().add(0,.80,0),ItemDisplay.class,d->{mark(d,e.key);d.setItemStack(item(mid));d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);d.setTransformation(new Transformation(new Vector3f(),new Quaternionf(),new Vector3f(.65f),new Quaternionf()));});
                TextDisplay text;
                try{text=at.getWorld().spawn(at.clone().add(0,1.13,0),TextDisplay.class,d->{mark(d,e.key);d.setBillboard(Display.Billboard.CENTER);d.setSeeThrough(false);d.setViewRange(.4f);d.text(label);});}
                catch(RuntimeException ex){model.remove();continue;}
                active.put(e.key,new Visual(model,text,mid,label));
            }else{
                if(mid!=v.modelId)v.model.setItemStack(item(mid));
                if(!label.equals(v.label))v.text.text(label);
                active.put(e.key,new Visual(v.model,v.text,mid,label));
            }
        }
        for(String id:List.copyOf(active.keySet()))if(!visible.contains(id))remove(id);
    }
}
