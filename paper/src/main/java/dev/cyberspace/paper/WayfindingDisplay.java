package dev.cyberspace.paper;
import java.util.*;
import java.util.function.*;
import org.bukkit.*;
import org.bukkit.boss.*;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** Private routes over the most recent audited geometry. One bounded search
 * at a time; actual access checks remain authoritative at each service. */
final class WayfindingDisplay {
    private static final int BUDGET=180000;
    private static final class Tracking {
        final DistrictWayfinding.Destination destination;final BossBar bar;
        WalkGraph graph;PublicRoutePolicy policy;List<WalkGraph.Point> path=List.of();int cursor;
        long retry;boolean pending,attempted;
        Tracking(DistrictWayfinding.Destination d,BossBar b){destination=d;bar=b;}
    }
    private final Map<UUID,Tracking> active=new LinkedHashMap<>();
    private JavaPlugin plugin;private Supplier<WalkGraph> graphSource=()->null;
    private Function<Player,PublicRoutePolicy> policySource=p->new PublicRoutePolicy(false,false,0);
    private Predicate<Player> admission=p->false;
    private boolean worker;private long tick;
    void configure(JavaPlugin p,Supplier<WalkGraph> g,Function<Player,PublicRoutePolicy> policy,Predicate<Player> admitted){
        plugin=p;graphSource=g;policySource=policy;admission=admitted;
    }
    void select(Player p,DistrictWayfinding.Destination dest){
        clear(p.getUniqueId());
        BossBar bar=Bukkit.createBossBar(dest.label,BarColor.BLUE,BarStyle.SOLID);
        bar.setProgress(1);bar.addPlayer(p);Tracking t=new Tracking(dest,bar);active.put(p.getUniqueId(),t);update(p,t);
    }
    private static WalkGraph.Point at(Location l){return new WalkGraph.Point(l.getBlockX(),l.getBlockY(),l.getBlockZ());}
    private static int distance(WalkGraph.Point a,WalkGraph.Point b){return Math.abs(a.x()-b.x())+Math.abs(a.y()-b.y())+Math.abs(a.z()-b.z());}
    private static WalkGraph.Point destination(DistrictWayfinding.Destination d){var p=d.point;return new WalkGraph.Point(p.x(),p.y(),p.z());}
    private void reset(Tracking t,WalkGraph g,PublicRoutePolicy policy){
        t.graph=g;t.policy=policy;t.path=List.of();t.cursor=0;t.attempted=false;t.retry=tick;
    }
    private void schedule(Player p,Tracking t,WalkGraph g,PublicRoutePolicy policy){
        if(worker||plugin==null||t.pending||tick<t.retry||g==null)return;
        worker=true;t.pending=true;t.attempted=true;t.retry=tick+6;UUID id=p.getUniqueId();
        WalkGraph.Point start=at(p.getLocation()),goal=destination(t.destination);
        Bukkit.getScheduler().runTaskAsynchronously(plugin,()->{
            List<WalkGraph.Point> path;
            try{path=g.route(start,goal,policy::allowed,BUDGET);}catch(RuntimeException ex){path=List.of();}
            List<WalkGraph.Point> result=path;
            Bukkit.getScheduler().runTask(plugin,()->{
                worker=false;t.pending=false;Player now=Bukkit.getPlayer(id);
                if(active.get(id)!=t||now==null||!admission.test(now)||graphSource.get()!=g||!policy.equals(policySource.apply(now)))return;
                t.graph=g;t.policy=policy;t.path=result;t.cursor=0;t.retry=tick+6;
            });
        });
    }
    private void update(Player p,Tracking t){
        var l=p.getLocation();WalkGraph g=graphSource.get();PublicRoutePolicy policy=policySource.apply(p);
        if(t.graph!=g||!Objects.equals(t.policy,policy))reset(t,g,policy);
        if(!policy.allowed(destination(t.destination))){
            t.bar.setColor(BarColor.RED);t.bar.setTitle(t.destination.label+" · ACCESO RESTRINGIDO");return;
        }
        WalkGraph.Point here=at(l);
        if(!t.path.isEmpty()){
            int nearest=t.cursor,best=Integer.MAX_VALUE;
            for(int i=Math.max(0,t.cursor-4);i<t.path.size();i++){
                int d=distance(here,t.path.get(i));if(d<best){best=d;nearest=i;if(d==0)break;}
            }
            if(best<=2){
                t.cursor=nearest;int last=t.path.size()-1;
                if(nearest==last&&best<=1){t.bar.setColor(BarColor.GREEN);t.bar.setTitle(t.destination.label+" · DESTINO CERCANO");return;}
                int next=Math.min(last,best==0?nearest+1:nearest);
                WalkGraph.Point point=t.path.get(next);
                // Keep every turn; coalesce only collinear cells so no corner is cut.
                if(best==0&&next<last){
                    var prior=t.path.get(nearest);int dx=point.x()-prior.x(),dy=point.y()-prior.y(),dz=point.z()-prior.z();
                    for(int i=next+1;i<=Math.min(last,nearest+5);i++){
                        var a=t.path.get(i-1);var b=t.path.get(i);
                        if(b.x()-a.x()!=dx||b.y()-a.y()!=dy||b.z()-a.z()!=dz)break;
                        point=b;
                    }
                }
                String bearing=DistrictWayfinding.bearing(point.x()+.5-l.getX(),point.y()-l.getY(),point.z()+.5-l.getZ());
                t.bar.setColor(BarColor.BLUE);t.bar.setTitle(t.destination.label+" · "+bearing+" · "+(last-nearest+best)+" pasos de ruta");return;
            }
            t.path=List.of();t.cursor=0;
        }
        schedule(p,t,g,policy);
        var hint=DistrictWayfinding.hint(t.destination,l.getX(),l.getY(),l.getZ());
        t.bar.setColor(BarColor.YELLOW);t.bar.setTitle(t.destination.label+" · "+(t.pending?"Calculando ruta":t.attempted?"Sin ruta certificada":"Rumbo aproximado")+" · "+hint.bearing());
    }
    void tick(Predicate<Player> admitted){
        tick++;
        for(UUID id:List.copyOf(active.keySet())){
            Player p=Bukkit.getPlayer(id);if(p==null||!admitted.test(p)){clear(id);continue;}update(p,active.get(id));
        }
    }
    void clear(UUID id){Tracking t=active.remove(id);if(t!=null)t.bar.removeAll();}
    void close(){for(UUID id:List.copyOf(active.keySet()))clear(id);}
}
