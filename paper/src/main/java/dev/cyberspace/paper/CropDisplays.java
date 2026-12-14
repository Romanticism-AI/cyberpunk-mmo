package dev.cyberspace.paper;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.persistence.PersistentDataType;

/** Native block displays, never crop blocks. The ledger alone owns harvests. */
final class CropDisplays{
    private final World world;private final UtilityService utility;private final CivicGarden civic;
    private final NamespacedKey key;
    private final int[][] plots;
    private final Map<Integer,BlockDisplay> displays=new HashMap<>();
    private final Map<Integer,String> states=new HashMap<>();
    CropDisplays(JavaPlugin plugin,World world,UtilityService utility,CivicGarden civic,int[][] plots){this.world=world;this.utility=utility;this.civic=civic;this.plots=plots;key=new NamespacedKey(plugin,"crop_display");}
    private void remove(int i){BlockDisplay d=displays.remove(i);states.remove(i);if(d!=null&&d.isValid())d.remove();}
    void close(){for(int i:List.copyOf(displays.keySet()))remove(i);}
    boolean tagged(Entity e){return e.getPersistentDataContainer().has(key,PersistentDataType.INTEGER);}
    void tick(int tick,List<Player> present){
        for(int i=0;i<=plots.length;i++){
            int[] p=i<plots.length?plots[i]:new int[]{CivicGarden.PLOT.x(),CivicGarden.PLOT.y(),CivicGarden.PLOT.z()};
            if(!world.isChunkLoaded(p[0]>>4,p[2]>>4)){remove(i);continue;}
            Location loc=new Location(world,p[0],p[1]+1,p[2]);
            if(world.getBlockAt(p[0],p[1],p[2]).getType()!=Material.COMPOSTER||!loc.getBlock().isPassable()||present.stream().noneMatch(x->x.getLocation().distanceSquared(loc)<=1600)){remove(i);continue;}
            int started,ready;boolean grain;
            if(i<plots.length){var plot=utility.plot(i);if(plot==null){remove(i);continue;}started=utility.started(i);ready=plot.ready();grain=plot.grain();}
            else{var plot=civic.crop();if(plot==null){remove(i);continue;}started=plot.started();ready=plot.ready();grain=false;}
            Ageable data=(Ageable)(grain?Material.WHEAT:Material.BEETROOTS).createBlockData();
            data.setAge(UtilityService.cropAge(started,ready,tick,data.getMaximumAge()));String state=data.getAsString();
            BlockDisplay old=displays.get(i);
            if(old==null||!old.isValid()){remove(i);final int slot=i;old=world.spawn(loc,BlockDisplay.class,e->{e.setPersistent(false);e.setInvulnerable(true);e.getPersistentDataContainer().set(key,PersistentDataType.INTEGER,slot);e.setBlock(data);});displays.put(i,old);}
            else if(!state.equals(states.get(i)))old.setBlock(data);
            states.put(i,state);
        }
    }
}
