package dev.cyberspace.paper;
import java.util.*;
/** Surface-only public paths for native walking actors. The graph never
 * moves an entity, opens a door or certifies native collision. */
final class ResidentRoute{
    static final int MAX_SEGMENT=8;
    static WalkGraph.Point point(ResidentRoutine.Point p){return new WalkGraph.Point(p.x(),p.y(),p.z());}
    static ResidentRoutine.Point point(WalkGraph.Point p){return new ResidentRoutine.Point(p.x(),p.y(),p.z());}
    static int distance(WalkGraph.Point a,WalkGraph.Point b){return Math.abs(a.x()-b.x())+Math.abs(a.y()-b.y())+Math.abs(a.z()-b.z());}
    static boolean allowed(WalkGraph.Point p){return p.y()==65&&Housing.roomAt(p.x()+.5,p.y(),p.z()+.5)==0&&DistrictCampaign.zone(p.x()+.5,p.y(),p.z()+.5)==null;}
    static List<WalkGraph.Point> search(WalkGraph graph,ResidentRoutine.Point start,ResidentRoutine.Point destination){
        return graph.route(point(start),point(destination),ResidentRoute::allowed,90000);
    }
    /** One shared public-floor component for the map binding audit. */
    static Set<WalkGraph.Point> connected(WalkGraph g,WalkGraph.Point start){
        if(!allowed(start)||!g.walk(start.x(),start.y(),start.z()))return Set.of();
        Set<WalkGraph.Point> reached=new HashSet<>();ArrayDeque<WalkGraph.Point> queue=new ArrayDeque<>();
        reached.add(start);queue.add(start);
        int[] dx={1,-1,0,0},dz={0,0,1,-1};
        while(!queue.isEmpty()){
            var p=queue.removeFirst();
            for(int i=0;i<4;i++){
                var q=new WalkGraph.Point(p.x()+dx[i],65,p.z()+dz[i]);
                if(g.walk(q.x(),q.y(),q.z())&&allowed(q)&&reached.add(q))queue.addLast(q);
            }
        }
        return Collections.unmodifiableSet(reached);
    }
    static WalkGraph.Point next(List<WalkGraph.Point> route,WalkGraph.Point current){
        if(route.isEmpty())return null;
        int best=Integer.MAX_VALUE,index=0;
        for(int i=0;i<route.size();i++){int d=distance(route.get(i),current);if(d<best){best=d;index=i;if(d==0)break;}}
        if(best>2)return null;
        if(best>0||index==route.size()-1)return route.get(index);
        WalkGraph.Point a=route.get(index),b=route.get(index+1);
        int dx=b.x()-a.x(),dy=b.y()-a.y(),dz=b.z()-a.z(),end=index+1;
        while(end+1<route.size()&&end-index<MAX_SEGMENT){
            var before=route.get(end);var after=route.get(end+1);
            if(after.x()-before.x()!=dx||after.y()-before.y()!=dy||after.z()-before.z()!=dz)break;
            end++;
        }
        return route.get(end);
    }
    private ResidentRoute(){}
}
