package dev.calleviva.workshop;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
        Map<BlockPos,BlockPos> parent=new HashMap<>();
        ArrayDeque<BlockPos> queue=new ArrayDeque<>();
        parent.put(start,start);queue.add(start);
        while(!queue.isEmpty()){
            BlockPos p=queue.remove();
            if(p.equals(target)){
                ArrayList<BlockPos> result=new ArrayList<>();
                for(BlockPos q=target;;q=parent.get(q)){
                    result.add(q);if(q.equals(start))break;
                }
                java.util.Collections.reverse(result);return result;
            }
            for(Direction d:Direction.Plane.HORIZONTAL){
                BlockPos next=p.relative(d);
                if(inside(next)&&!parent.containsKey(next)&&DistrictMap.walkable(level,next)){
                    parent.put(next,p);queue.add(next);
                }
            }
        }
        return List.of();
    }
}
