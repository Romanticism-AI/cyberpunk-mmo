package dev.cyberspace.paper;
import java.util.*;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import static dev.cyberspace.paper.ResidentRoutine.*;
/** One asynchronous route search at a time, cached by actual role and
 * destination. All Bukkit entity/pathfinder interaction stays on main thread. */
final class ResidentPathing{
    private final JavaPlugin plugin;
    private Supplier<WalkGraph> source=()->null;
    private final Map<Role,Request> requests=new EnumMap<>(Role.class);
    private boolean worker;
    private static final class Request{
        final WalkGraph graph;final Point goal;final int retry;
        List<WalkGraph.Point> path;
        Request(WalkGraph graph,Point goal,int retry){this.graph=graph;this.goal=goal;this.retry=retry;}
    }
    ResidentPathing(JavaPlugin plugin){this.plugin=plugin;}
    void configure(Supplier<WalkGraph> source){this.source=Objects.requireNonNull(source);clear();}
    void remove(Role role){requests.remove(role);}
    void clear(){requests.clear();}
    Point target(Role role,Point here,Point goal,int tick){
        WalkGraph graph=source.get();
        if(graph==null||here.y()!=65||goal.y()!=65||!ResidentRoute.allowed(ResidentRoute.point(here))||!ResidentRoute.allowed(ResidentRoute.point(goal))){remove(role);return goal;}
        Request r=requests.get(role);
        if(r!=null&&(r.graph!=graph||!r.goal.equals(goal))){remove(role);r=null;}
        if(r!=null&&r.path!=null&&!r.path.isEmpty()){
            var next=ResidentRoute.next(r.path,ResidentRoute.point(here));
            if(next!=null)return ResidentRoute.point(next);
            remove(role);r=null;
        }
        if(r!=null&&(r.path==null||tick<r.retry))return goal;
        if(worker||ResidentRoute.distance(ResidentRoute.point(here),ResidentRoute.point(goal))<=4)return goal;
        Request request=new Request(graph,goal,tick>Integer.MAX_VALUE-200?Integer.MAX_VALUE:tick+200);
        requests.put(role,request);worker=true;
        Bukkit.getScheduler().runTaskAsynchronously(plugin,()->{
            List<WalkGraph.Point> route;
            try{route=ResidentRoute.search(graph,here,goal);}catch(RuntimeException ex){route=List.of();}
            List<WalkGraph.Point> result=route;
            if(!plugin.isEnabled())return;
            Bukkit.getScheduler().runTask(plugin,()->{
                worker=false;
                if(requests.get(role)==request&&source.get()==graph)request.path=result;
            });
        });
        return goal;
    }
}
