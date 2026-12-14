package dev.cyberspace.paper;

import java.io.IOException;
import java.util.*;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Native rabbit stand-ins and physical droppings; no client mods, no chunk tickets.
 * Persistent slot generations and pile serials are ledger authority, not entity NBT. */
final class SewerActors {
    private static final int[][] HOMES={{76,58,112},{80,58,112},{83,58,113},{86,58,114},{88,58,115},{86,58,117},{89,58,113},{87,58,119},{89,58,117},{89,58,122}};
    private final World w;private final SewerFood food;private final NamespacedKey key;
    private final Map<Integer,Rabbit> rats=new HashMap<>();
    private final FaunaArt fauna;
    private final Map<Integer,Integer> generations=new HashMap<>();
    private final Map<Integer,Interaction> piles=new HashMap<>();
    private final Map<Integer,ItemDisplay> visuals=new HashMap<>();
    private int nextSpawn;
    SewerActors(JavaPlugin plugin,World world,SewerFood food){w=world;this.food=food;key=new NamespacedKey(plugin,"sewer_actor");fauna=new FaunaArt(plugin);}
    static boolean habitat(Location p){return p.getX()>=70&&p.getX()<92&&p.getY()>=57&&p.getY()<64&&p.getZ()>=110&&p.getZ()<125;}
    boolean tagged(Entity e){return e.getPersistentDataContainer().has(key,PersistentDataType.INTEGER);}
    private void tag(Entity e,int slot){e.getPersistentDataContainer().set(key,PersistentDataType.INTEGER,slot);e.setPersistent(false);}
    private boolean loaded(int x,int z){return w.isChunkLoaded(x>>4,z>>4);}
    private boolean safe(int x,int y,int z){
        return loaded(x,z)&&habitat(new Location(w,x+.5,y,z+.5))&&w.getBlockAt(x,y,z).isEmpty()&&w.getBlockAt(x,y+1,z).isEmpty()&&w.getBlockAt(x,y-1,z).getType().isSolid();
    }
    private static int cell(int x,int y,int z){return 1+(x-70)*128+(z-110)*8+(y-57);}
    private Location location(int cell){int n=cell-1;return new Location(w,70+n/128+.5,57+n%8,110+(n%128)/8+.5);}
    private boolean near(Player p,Entity e){return p.getWorld()==w&&habitat(p.getLocation())&&habitat(e.getLocation())&&p.getEyeLocation().distanceSquared(e.getLocation())<=25&&p.hasLineOfSight(e);}
    private void removeRat(int slot){Rabbit r=rats.remove(slot);generations.remove(slot);if(r!=null&&r.isValid())r.remove();}
    private void removePile(int slot){Interaction a=piles.remove(slot);ItemDisplay d=visuals.remove(slot);if(a!=null&&a.isValid())a.remove();if(d!=null&&d.isValid())d.remove();}
    void visualTick(){fauna.sync(rats.values(),FaunaArt.RAT,.62f);}
    void close(){fauna.close();for(int i=0;i<HOMES.length;i++){removeRat(i);removePile(i);}}
    void tick(int tick,Predicate<Player> admitted)throws IOException{
        List<Player> players=w.getPlayers().stream().filter(p->admitted.test(p)&&habitat(p.getLocation())).toList();
        for(int i=0;i<HOMES.length;i++){
            food.clearExpired(i,tick);
            Rabbit rat=rats.get(i);
            if(rat!=null&&(!rat.isValid()||!habitat(rat.getLocation())||players.isEmpty())){removeRat(i);rat=null;}
            if(rat!=null&&tick>=food.due(i)&&food.due(i)>0&&food.pile(i)==null&&food.organic()>0){
                Location p=rat.getLocation();int x=p.getBlockX(),y=p.getBlockY(),z=p.getBlockZ();
                if(safe(x,y,z))food.drop(i,generations.get(i),tick,cell(x,y,z),java.util.concurrent.ThreadLocalRandom.current().nextInt(1001));
            }
            SewerFood.Pile pile=food.pile(i);Interaction hit=piles.get(i);ItemDisplay display=visuals.get(i);
            if(pile==null||players.isEmpty()){removePile(i);continue;}
            Location at=location(pile.cell());
            if(!safe(at.getBlockX(),at.getBlockY(),at.getBlockZ())){removePile(i);continue;}
            if(hit==null||display==null||!hit.isValid()||!display.isValid()){
                removePile(i);final int slot=i;
                piles.put(i,w.spawn(at,Interaction.class,e->{e.setInteractionWidth(.65f);e.setInteractionHeight(.35f);e.setResponsive(true);tag(e,slot);}));
                visuals.put(i,w.spawn(at.clone().add(0,.12,0),ItemDisplay.class,e->{e.setItemStack(FaunaArt.model(FaunaArt.DUNG));e.setTransformation(new Transformation(new Vector3f(),new Quaternionf(),new Vector3f(.45f),new Quaternionf()));tag(e,slot);}));
            }
        }
        if(players.isEmpty()||tick<nextSpawn)return;
        for(int i=0;i<HOMES.length;i++){
            int[] h=HOMES[i];final int slot=i;Location at=new Location(w,h[0]+.5,h[1],h[2]+.5);
            if(rats.containsKey(i)||tick<food.respawn(i)||!safe(h[0],h[1],h[2])||players.stream().anyMatch(p->p.getLocation().distanceSquared(at)<9))continue;
            if(rats.values().stream().anyMatch(r->r.getLocation().distanceSquared(at)<1))continue;
            if(!food.admit(i,tick,java.util.concurrent.ThreadLocalRandom.current().nextInt(1001)))continue;
            Rabbit r=w.spawn(at,Rabbit.class,a->{
                a.setRabbitType(Rabbit.Type.BROWN);a.customName(Component.text("Rata U01"));a.setCustomNameVisible(false);
                a.setRemoveWhenFarAway(false);a.setAdult();a.setAgeLock(true);a.setCanPickupItems(false);a.setSilent(true);
                var health=a.getAttribute(Attribute.GENERIC_MAX_HEALTH);if(health!=null)health.setBaseValue(5);
                a.setHealth(5);tag(a,slot);
            });
            rats.put(i,r);generations.put(i,food.generation(i));nextSpawn=tick+200;return;
        }
    }
    /** Return true for a managed entity (including stale entities): caller cancels vanilla drops/combat. */
    boolean nearPlot(Location plot){return rats.values().stream().anyMatch(r->r.isValid()&&r.getLocation().distanceSquared(plot)<=4);}
    boolean target(Player p,Entity target,double range){
        if(!(target instanceof Rabbit r)||!tagged(r)||!r.isValid()||p.getWorld()!=w||!habitat(p.getLocation())||!habitat(r.getLocation())||p.getEyeLocation().distanceSquared(r.getLocation().add(0,.3,0))>range*range||!p.hasLineOfSight(r))return false;
        int slot=r.getPersistentDataContainer().getOrDefault(key,PersistentDataType.INTEGER,-1);
        return rats.get(slot)==r&&generations.containsKey(slot);
    }
    boolean hit(Player p,Entity target,double damage,double range,int tick,int day,Predicate<Player> admitted)throws IOException{
        if(!tagged(target))return false;
        if(!(target instanceof Rabbit r)||!admitted.test(p)||!target(p,r,range)||!Double.isFinite(damage)||damage<=0)return true;
        int slot=r.getPersistentDataContainer().getOrDefault(key,PersistentDataType.INTEGER,-1);
        if(rats.get(slot)!=r||!generations.containsKey(slot))return true;
        if(r.getNoDamageTicks()>0)return true;
        double remaining=r.getHealth()-Math.min(5,damage);
        if(remaining>0){r.setHealth(remaining);r.setNoDamageTicks(10);return true;}
        if(food.hunt(p.getUniqueId(),slot,generations.get(slot),tick,day)){
            removeRat(slot);nextSpawn=Math.max(nextSpawn,tick+200);p.sendActionBar(Component.text("Cuerpo de rata recuperado"));
        }else p.sendActionBar(Component.text("Sin espacio o captura no disponible"));
        return true;
    }
    boolean interact(Player p,Entity target,int tick,int day,Predicate<Player> admitted)throws IOException{
        if(!tagged(target))return false;
        if(!(target instanceof Interaction)||!admitted.test(p)||!near(p,target)||!p.getInventory().getItemInMainHand().getType().isAir())return true;
        int slot=target.getPersistentDataContainer().getOrDefault(key,PersistentDataType.INTEGER,-1);
        if(piles.get(slot)!=target)return true;
        SewerFood.Pile pile=food.pile(slot);
        if(food.gather(p.getUniqueId(),slot,pile,tick,day)){removePile(slot);p.sendActionBar(Component.text("Heces de rata ×1 · sustrato T1"));}
        return true;
    }
}
