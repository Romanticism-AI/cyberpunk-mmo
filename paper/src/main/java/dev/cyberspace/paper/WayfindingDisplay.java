package dev.cyberspace.paper;
import java.util.*;
import java.util.function.Predicate;
import org.bukkit.*;
import org.bukkit.boss.*;
import org.bukkit.entity.Player;

/** One private boss bar per tracked resident. Never teleports or reveals a
 * private dwelling or locked frontier destination. Session-only. */
final class WayfindingDisplay {
    private record Tracking(DistrictWayfinding.Destination destination,BossBar bar){}
    private final Map<UUID,Tracking> active=new HashMap<>();
    void select(Player p,DistrictWayfinding.Destination dest){
        clear(p.getUniqueId());
        BossBar bar=Bukkit.createBossBar(dest.label,BarColor.BLUE,BarStyle.SOLID);
        bar.setProgress(1);bar.addPlayer(p);active.put(p.getUniqueId(),new Tracking(dest,bar));update(p,active.get(p.getUniqueId()));
    }
    private void update(Player p,Tracking t){
        var l=p.getLocation();var hint=DistrictWayfinding.hint(t.destination,l.getX(),l.getY(),l.getZ());
        t.bar.setColor(hint.arrival()?BarColor.GREEN:BarColor.BLUE);
        t.bar.setTitle(hint.arrival()?t.destination.label+" · DESTINO CERCANO":hint.instruction()+" · "+hint.bearing()+" · "+hint.metres()+" bloques en línea recta");
    }
    void tick(Predicate<Player> admitted){
        for(UUID id:List.copyOf(active.keySet())){
            Player p=Bukkit.getPlayer(id);if(p==null||!admitted.test(p)){clear(id);continue;}update(p,active.get(id));
        }
    }
    void clear(UUID id){Tracking t=active.remove(id);if(t!=null)t.bar.removeAll();}
    void close(){for(UUID id:List.copyOf(active.keySet()))clear(id);}
}
