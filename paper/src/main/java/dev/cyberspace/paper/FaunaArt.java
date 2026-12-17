package dev.cyberspace.paper;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Nonpersistent visual overlays. Native living entities retain AI, collision and authorization.
 * Displays are never loot and never participate in combat or pathfinding. */
final class FaunaArt {
    static final int RAT=722001,MUTANT=722002,DUNG=722003,GUANO=722004,BAT_BODY=722005,MUTANT_BODY=722006,BW_CORE=722007,BW_SHIELDED=722008,BW_WARNING=722009,SPORE_MUTANT=722010;
    private record Projection(LivingEntity actor,ItemDisplay display){}
    private final Map<UUID,Projection> visuals=new HashMap<>();
    private final NamespacedKey key;
    FaunaArt(JavaPlugin plugin){key=new NamespacedKey(plugin,"fauna_projection");}
    static ItemStack model(int id){
        if(id<RAT||id>SPORE_MUTANT)throw new IllegalArgumentException("Fauna model");
        ItemStack item=new ItemStack(Material.PAPER);var meta=item.getItemMeta();
        meta.setCustomModelData(id);item.setItemMeta(meta);return item;
    }
    private boolean loaded(Location at){return at.getWorld().isChunkLoaded(at.getBlockX()>>4,at.getBlockZ()>>4);}
    private Location at(LivingEntity actor,float scale){
        Location pos=actor.getLocation().add(0,scale*.375,0);
        pos.setPitch(0);return pos;
    }
    private void remove(UUID id){
        Projection p=visuals.remove(id);if(p==null)return;
        if(p.display.isValid())p.display.remove();
        if(p.actor.isValid())p.actor.setInvisible(false);
    }
    void close(){for(UUID id:List.copyOf(visuals.keySet()))remove(id);}
    void sync(Collection<? extends LivingEntity> actors,int model,float scale){sync(actors,a->model,scale);}
    void sync(Collection<? extends LivingEntity> actors,java.util.function.ToIntFunction<LivingEntity> models,float scale){
        Set<UUID> alive=new HashSet<>();
        for(LivingEntity a:actors){
            if(!a.isValid()||a.isDead()||!loaded(a.getLocation()))continue;
            int model=models.applyAsInt(a);UUID id=a.getUniqueId();alive.add(id);
            Location pos=at(a,scale);
            Projection old=visuals.get(id);
            if(old!=null&&(!old.display.isValid()||old.display.getWorld()!=a.getWorld())){remove(id);old=null;}
            if(old==null){
                ItemDisplay display=a.getWorld().spawn(pos,ItemDisplay.class,d->{
                    d.setPersistent(false);d.setGravity(false);d.setInvulnerable(true);
                    d.getPersistentDataContainer().set(key,PersistentDataType.STRING,id.toString());
                    d.setItemStack(model(model));d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                    d.setBillboard(Display.Billboard.FIXED);d.setTeleportDuration(2);
                    d.setTransformation(new Transformation(new Vector3f(),new Quaternionf(),new Vector3f(scale),new Quaternionf()));
                });
                old=new Projection(a,display);visuals.put(id,old);
            }
            if(old.display.getItemStack().getItemMeta().getCustomModelData()!=model)old.display.setItemStack(model(model));
            if(!old.display.teleport(pos)){remove(id);continue;}
            a.setInvisible(true);
        }
        for(UUID id:List.copyOf(visuals.keySet()))if(!alive.contains(id))remove(id);
    }
}
