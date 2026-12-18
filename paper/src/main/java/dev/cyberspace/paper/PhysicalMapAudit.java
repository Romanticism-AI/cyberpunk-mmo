package dev.cyberspace.paper;
import java.util.*;
import java.util.function.Consumer;
import org.bukkit.*;
import org.bukkit.plugin.java.JavaPlugin;
/** Captures immutable snapshots only for already loaded chunks on the main
 * thread. Graph computation runs off the server tick; never forces chunks. */
final class PhysicalMapAudit {
    static final int X=-64,Y=46,Z=0,W=256,H=64,D=224;
    record Result(boolean pass,int cells,int surface,List<String> missing,WalkGraph graph){}
    private final JavaPlugin plugin;private final World world;private long epoch;private boolean busy;private Result result;
    PhysicalMapAudit(JavaPlugin plugin,World world){this.plugin=plugin;this.world=world;}
    void invalidate(){epoch++;result=null;busy=false;}
    boolean passed(){return result!=null&&result.pass();}
    WalkGraph graph(){return passed()?result.graph:null;}
    String status(){return busy?"RUNNING":result==null?"NOT_RUN":result.pass()?"PASS":"FAIL";}
    private static byte classify(Material m){
        String n=m.name();
        if(m==Material.LADDER)return WalkGraph.LADDER;
        if(m.isAir()||n.equals("TORCH")||n.endsWith("_CARPET")||n.endsWith("_SIGN")||n.endsWith("_TORCH")||n.endsWith("RAIL")||n.endsWith("BUTTON")||n.endsWith("PRESSURE_PLATE"))return WalkGraph.FREE;
        if(m.isSolid()&&!n.equals("IRON_BARS")&&!n.equals("CHAIN")&&!n.contains("FENCE")&&!n.endsWith("_WALL")&&!n.endsWith("_DOOR")&&!n.endsWith("_TRAPDOOR"))return WalkGraph.FLOOR;
        return WalkGraph.BLOCKED;
    }
    boolean allLoaded(){
        for(int cx=0;cx<W/16;cx++)for(int cz=0;cz<D/16;cz++)
            if(!world.isChunkLoaded(X/16+cx,Z/16+cz))return false;
        return true;
    }
    String start(Consumer<String> report){
        if(busy)return "Physical audit already running";
        // Even a refused fresh audit must revoke the old certification.
        invalidate();
        int nx=W/16,nz=D/16;
        if(!allLoaded())return "Audit refused: load all 224 district chunks";
        ChunkSnapshot[] chunks=new ChunkSnapshot[nx*nz];
        for(int cx=0;cx<nx;cx++)for(int cz=0;cz<nz;cz++)chunks[cz*nx+cx]=world.getChunkAt(X/16+cx,Z/16+cz).getChunkSnapshot(false,false,false);
        byte[] material=new byte[Material.values().length];for(Material m:Material.values())if(!m.isLegacy())material[m.ordinal()]=classify(m);
        long run=++epoch;busy=true;result=null;
        Bukkit.getScheduler().runTaskAsynchronously(plugin,()->{
            Result r;
            try{r=compute(chunks,material);}catch(RuntimeException ex){r=new Result(false,0,0,List.of("Snapshot analysis: "+ex.getClass().getSimpleName()),null);}
            Result finalResult=r;
            Bukkit.getScheduler().runTask(plugin,()->{
                if(epoch!=run)return;
                result=finalResult;busy=false;
                String line=(result.pass?"ND_PAPER_PHYSICAL_AUDIT_PASS":"ND_PAPER_PHYSICAL_AUDIT_FAIL")+" cells="+result.cells+" surface="+result.surface+" missing="+result.missing;
                plugin.getLogger().info(line);report.accept(line);
            });
        });
        return "Physical audit started (snapshot geometry only)";
    }
    private static Result compute(ChunkSnapshot[] chunks,byte[] material){
        byte[] cells=new byte[W*H*D];
        for(int y=0;y<H;y++)for(int z=0;z<D;z++)for(int x=0;x<W;x++)
            cells[(y*D+z)*W+x]=material[chunks[(z/16)*(W/16)+x/16].getBlockType(x%16,y+Y,z%16).ordinal()];
        WalkGraph g=new WalkGraph(X,Y,Z,W,H,D,cells);g.explore(new WalkGraph.Point(48,65,96),65);
        List<String> missing=new ArrayList<>();
        if(g.surface()<30000)missing.add("surface>=30000");
        Set<WalkGraph.Point> street=ResidentRoute.connected(g,new WalkGraph.Point(48,65,96));
        if(street.size()<30000)missing.add("public_street>=30000");
        for(var role:ResidentRoutine.Role.values())for(var point:List.of(role.home,role.work)){
            var p=ResidentRoute.point(point);
            if(!g.reached(p))missing.add(role.name()+":"+point);
            if(point.y()==65&&!street.contains(p))missing.add("public_route:"+role.name()+":"+point);
        }
        for(var p:List.of(new WalkGraph.Point(84,65,160),new WalkGraph.Point(48,65,109),new WalkGraph.Point(43,65,77),new WalkGraph.Point(50,65,109),new WalkGraph.Point(59,65,77),new WalkGraph.Point(54,65,78)))
            if(!street.contains(p))missing.add("public_custody:"+p);
        for(int i=Housing.FIRST;i<=Housing.LAST;i++){var p=Housing.unit(i).entrance();if(!g.reached(new WalkGraph.Point(p.x(),p.y(),p.z())))missing.add("home:"+i);}
        for(var landmark:DistrictDiscovery.Landmark.values())if(!g.reached(new WalkGraph.Point(landmark.x,landmark.y,landmark.z)))missing.add("discovery:"+landmark.name());
        for(var p:List.of(new WalkGraph.Point(-9,65,54),new WalkGraph.Point(-7,65,54),new WalkGraph.Point(-10,65,58)))if(!street.contains(p))missing.add("fosa_cooperative:"+p);
        if(!street.contains(new WalkGraph.Point(NightSupply.APPROACH[0],NightSupply.APPROACH[1],NightSupply.APPROACH[2])))missing.add("night_supply:public_receiver");
        if(!street.contains(new WalkGraph.Point(NightLocker.APPROACH[0],NightLocker.APPROACH[1],NightLocker.APPROACH[2])))missing.add("night_locker:public_approach");
        if(!street.contains(new WalkGraph.Point(SouthIntake.APPROACH[0],SouthIntake.APPROACH[1],SouthIntake.APPROACH[2])))missing.add("south_intake:public_approach");
        for(var dest:DistrictWayfinding.Destination.values()){var p=dest.point;if(!g.near(new WalkGraph.Point(p.x(),p.y(),p.z())))missing.add("landmark:"+dest.name());}
        for(var p:List.of(new WalkGraph.Point(79,50,116),new WalkGraph.Point(89,58,120),new WalkGraph.Point(48,65,109),new WalkGraph.Point(84,65,160),new WalkGraph.Point(139,65,129),new WalkGraph.Point(50,65,27),new WalkGraph.Point(-12,65,74),new WalkGraph.Point(46,70,27),new WalkGraph.Point(46,75,27),new WalkGraph.Point(46,80,27),new WalkGraph.Point(89,50,116),new WalkGraph.Point(96,50,116),new WalkGraph.Point(102,50,119),new WalkGraph.Point(107,50,114),new WalkGraph.Point(112,50,116),new WalkGraph.Point(118,50,119),new WalkGraph.Point(119,50,118),new WalkGraph.Point(116,50,117),new WalkGraph.Point(113,50,114),new WalkGraph.Point(119,50,119),new WalkGraph.Point(103,65,35),new WalkGraph.Point(103,65,49),new WalkGraph.Point(120,65,41),new WalkGraph.Point(93,65,61),new WalkGraph.Point(91,70,53),new WalkGraph.Point(91,75,53),new WalkGraph.Point(94,80,54),new WalkGraph.Point(106,65,55)))
            if(!g.reached(p))missing.add("route:"+p);
        return new Result(missing.isEmpty(),g.count(),g.surface(),List.copyOf(missing),missing.isEmpty()?g:null);
    }
}
