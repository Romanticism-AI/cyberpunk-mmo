package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;

/** Loaded, bounded local route fallback for metro workers; actual path navigation owns movement. */
final class MetroLocalRoutes {
    private static final int MARGIN=10,MAX_AXIS=64,RETRY=40;
    private record State(BlockPos target,long retry){}
    private static final WeakHashMap<PathfinderMob,State> state=new WeakHashMap<>();
    private MetroLocalRoutes(){}
    static void stop(PathfinderMob n){n.getNavigation().stop();state.remove(n);}
    static void go(ServerLevel level,PathfinderMob n,BlockPos target){
        if(!level.isPositionEntityTicking(target)||!DistrictMap.walkable(level,target)){stop(n);return;}
        var nav=n.getNavigation();long now=level.getGameTime();var old=state.get(n);
        if(old!=null&&!old.target.equals(target)){nav.stop();old=null;state.remove(n);}
        if(!nav.isDone()||old!=null&&now<old.retry)return;
        state.put(n,new State(target,now+RETRY));
        var path=nav.createPath(target,0);
        if(path!=null&&path.canReach()&&nav.moveTo(path,.8))return;
        var start=BlockPos.containing(n.getX(),65,n.getZ());
        if(Math.abs(n.getY()-65)>1.1)return;
        var route=route(level,start,target);
        for(int steps:new int[]{8,4,2,1}){
            int i=Math.min(steps,route.size()-1);if(i<1)continue;
            nav.stop();var segment=nav.createPath(route.get(i),0);
            if(segment!=null&&segment.canReach()&&nav.moveTo(segment,.8))return;
        }
    }
    private static boolean usable(ServerLevel level,BlockPos p){
        return p.getY()==65&&MetroDistrict.protectedBlock(p)&&level.isPositionEntityTicking(p)&&DistrictMap.walkable(level,p);
    }
    static List<BlockPos> route(ServerLevel level,BlockPos start,BlockPos target){
        if(!usable(level,start)||!usable(level,target))return List.of();
        int minX=Math.min(start.getX(),target.getX())-MARGIN,minZ=Math.min(start.getZ(),target.getZ())-MARGIN;
        int w=Math.abs(start.getX()-target.getX())+1+2*MARGIN,h=Math.abs(start.getZ()-target.getZ())+1+2*MARGIN;
        if(w>MAX_AXIS||h>MAX_AXIS)return List.of();
        int size=w*h;int[] parent=new int[size],queue=new int[size];Arrays.fill(parent,-1);
        int from=(start.getZ()-minZ)*w+start.getX()-minX,to=(target.getZ()-minZ)*w+target.getX()-minX;
        parent[from]=from;queue[0]=from;int read=0,write=1;
        while(read<write){
            int cur=queue[read++];
            if(cur==to){
                var result=new ArrayList<BlockPos>();
                for(int q=to;;q=parent[q]){result.add(new BlockPos(minX+q%w,65,minZ+q/w));if(q==from)break;}
                Collections.reverse(result);return List.copyOf(result);
            }
            var p=new BlockPos(minX+cur%w,65,minZ+cur/w);
            for(var d:Direction.Plane.HORIZONTAL){
                var n=p.relative(d);int x=n.getX()-minX,z=n.getZ()-minZ;
                if(x<0||x>=w||z<0||z>=h)continue;int ix=z*w+x;
                if(parent[ix]!=-1)continue;
                if(!usable(level,n)){parent[ix]=-2;continue;}
                parent[ix]=cur;queue[write++]=ix;
            }
        }
        return List.of();
    }
}
