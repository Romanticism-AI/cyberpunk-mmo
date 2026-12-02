package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.pathfinder.Path;

/**
 * Bounded street-level itinerary for the independent district map.
 * Minecraft still computes and executes each actual movement segment.
 * No teleportation, block breaking, chunk forcing, or traversal of blocked cells.
 */
final class DistrictRoutes {
    private DistrictRoutes(){}
    private static final int WIDTH=96, DEPTH=64, Z_MIN=64, CELLS=WIDTH*DEPTH;
    private static final int UNSEEN=-1, BLOCKED=-2;
    private static int index(BlockPos p){return (p.getZ()-Z_MIN)*WIDTH+p.getX();}
    private static BlockPos position(int i){return new BlockPos(i%WIDTH,65,Z_MIN+i/WIDTH);}
    private static boolean inside(BlockPos p){
        return p.getY()==65&&p.getX()>=0&&p.getX()<96&&p.getZ()>=64&&p.getZ()<128;
    }
    static Path nextPath(net.minecraft.world.entity.PathfinderMob worker,BlockPos target){
        var nav=worker.getNavigation();
        Path direct=nav.createPath(target,0);
        if(direct!=null&&direct.canReach())return direct;
        if(!(worker.level() instanceof ServerLevel level)||!inside(target))return null;
        BlockPos start=BlockPos.containing(worker.getX(),65,worker.getZ());
        if(!inside(start)||Math.abs(worker.getY()-65)>1.1)return null;
        List<BlockPos> route=streetRoute(level,start,target);
        // Short local segments reduce the native search budget required for long, obstructed trips.
        for(int length:new int[]{8,4,2,1}){
            int index=Math.min(length,route.size()-1);
            if(index<1)continue;
            nav.stop();
            Path segment=nav.createPath(route.get(index),0);
            if(segment!=null&&segment.canReach())return segment;
        }
        return null;
    }
    static List<BlockPos> streetRoute(ServerLevel level,BlockPos start,BlockPos target){
        if(!inside(start)||!inside(target)||!DistrictMap.walkable(level,start)||!DistrictMap.walkable(level,target))return List.of();
        // Each cell enters the bounded queue at most once. Blocked cells are
        // remembered only for this search, never cached across world edits.
        int[] parent=new int[CELLS],queue=new int[CELLS];
        java.util.Arrays.fill(parent,UNSEEN);
        int from=index(start),to=index(target),read=0,write=0;
        parent[from]=from;queue[write++]=from;
        while(read<write){
            int current=queue[read++];
            if(current==to){
                ArrayList<BlockPos> result=new ArrayList<>();
                for(int q=to;;q=parent[q]){
                    result.add(position(q));if(q==from)break;
                }
                java.util.Collections.reverse(result);return result;
            }
            BlockPos p=position(current);
            for(Direction d:Direction.Plane.HORIZONTAL){
                BlockPos next=p.relative(d);
                if(!inside(next))continue;
                int n=index(next);
                if(parent[n]!=UNSEEN)continue;
                if(!DistrictMap.walkable(level,next)){parent[n]=BLOCKED;continue;}
                parent[n]=current;queue[write++]=n;
            }
        }
        return List.of();
    }
}
