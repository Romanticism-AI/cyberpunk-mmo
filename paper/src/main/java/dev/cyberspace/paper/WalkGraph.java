package dev.cyberspace.paper;
import java.util.*;
/** Conservative one-block step and ladder graph for physical map snapshots.
 * Geometry only: no assertion about native AI, exact collision boxes or clients. */
final class WalkGraph {
    static final byte BLOCKED=0,FREE=1,FLOOR=2,LADDER=3;
    record Point(int x,int y,int z){}
    private final int x0,y0,z0,w,h,d;
    private final byte[] cells;
    private final BitSet visited=new BitSet();
    private int count,surface;
    WalkGraph(int x0,int y0,int z0,int w,int h,int d,byte[] cells){
        if(w<=0||h<3||d<=0||cells.length!=(long)w*h*d)throw new IllegalArgumentException("Graph dimensions");
        this.x0=x0;this.y0=y0;this.z0=z0;this.w=w;this.h=h;this.d=d;this.cells=cells;
    }
    private int index(int x,int y,int z){return ((y-y0)*d+z-z0)*w+x-x0;}
    private boolean inside(int x,int y,int z){return x>=x0&&x<x0+w&&y>=y0&&y<y0+h&&z>=z0&&z<z0+d;}
    private byte cell(int x,int y,int z){return inside(x,y,z)?cells[index(x,y,z)]:BLOCKED;}
    private boolean free(int x,int y,int z){byte b=cell(x,y,z);return b==FREE||b==LADDER;}
    boolean walk(int x,int y,int z){return inside(x,y-1,z)&&inside(x,y+1,z)&&free(x,y,z)&&free(x,y+1,z)&&(cell(x,y,z)==LADDER||cell(x,y-1,z)==FLOOR);}
    private int add(int[] queue,int tail,int x,int y,int z){
        if(!walk(x,y,z))return tail;int i=index(x,y,z);
        if(!visited.get(i)){visited.set(i);queue[tail++]=i;}return tail;
    }
    void explore(Point origin,int surfaceY){
        visited.clear();count=surface=0;int[] queue=new int[cells.length];
        int head=0,tail=add(queue,0,origin.x,origin.y,origin.z);
        int[] dx={1,-1,0,0},dz={0,0,1,-1};
        while(head<tail){
            int i=queue[head++],x=i%w+x0,z=i/w%d+z0,y=i/(w*d)+y0;
            count++;if(y==surfaceY)surface++;
            for(int dir=0;dir<4;dir++)for(int dy=-1;dy<=1;dy++){
                int a=x+dx[dir],b=y+dy,c=z+dz[dir];
                if(dy==1&&!free(x,y+2,z)||dy==-1&&!free(a,b+2,c))continue;
                tail=add(queue,tail,a,b,c);
            }
            for(int dy:new int[]{-1,1})if(cell(x,y,z)==LADDER||cell(x,y+dy,z)==LADDER)tail=add(queue,tail,x,y+dy,z);
        }
    }
    private Point point(int i){return new Point(i%w+x0,i/(w*d)+y0,i/w%d+z0);}
    private int routeAdd(int[] queue,int[] parent,int tail,int from,int x,int y,int z,java.util.function.Predicate<Point> allowed){
        if(tail>=queue.length||!walk(x,y,z))return tail;
        int i=index(x,y,z);
        if(parent[i]!=0||!allowed.test(new Point(x,y,z)))return tail;
        parent[i]=from+1;queue[tail++]=i;return tail;
    }
    /** Bounded independent search on the immutable audited cell types.
     * No shared exploration state is mutated. A blocked terminal is approached
     * from a same-floor neighbouring walkable cell, never through its block. */
    List<Point> route(Point origin,Point destination,java.util.function.Predicate<Point> allowed,int budget){
        if(origin==null||destination==null||allowed==null||budget<1||!walk(origin.x,origin.y,origin.z)||!allowed.test(origin))return List.of();
        Set<Integer> goals=new HashSet<>();
        if(walk(destination.x,destination.y,destination.z)&&allowed.test(destination))goals.add(index(destination.x,destination.y,destination.z));
        else for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
            Point p=new Point(destination.x+dx,destination.y,destination.z+dz);
            if(Math.abs(dx)+Math.abs(dz)==1&&walk(p.x,p.y,p.z)&&allowed.test(p))goals.add(index(p.x,p.y,p.z));
        }
        if(goals.isEmpty())return List.of();
        int[] parent=new int[cells.length],queue=new int[Math.min(cells.length,budget)];
        int start=index(origin.x,origin.y,origin.z),head=0,tail=1;
        queue[0]=start;parent[start]=start+1;
        int[] dx={1,-1,0,0},dz={0,0,1,-1};
        while(head<tail){
            int i=queue[head++];
            if(goals.contains(i)){
                ArrayList<Point> path=new ArrayList<>();
                for(int at=i;;at=parent[at]-1){path.add(point(at));if(at==start)break;}
                Collections.reverse(path);return List.copyOf(path);
            }
            Point p=point(i);int x=p.x,y=p.y,z=p.z;
            for(int dir=0;dir<4;dir++)for(int dy=-1;dy<=1;dy++){
                int a=x+dx[dir],b=y+dy,c=z+dz[dir];
                if(dy==1&&!free(x,y+2,z)||dy==-1&&!free(a,b+2,c))continue;
                tail=routeAdd(queue,parent,tail,i,a,b,c,allowed);
            }
            for(int dy:new int[]{-1,1})if(cell(x,y,z)==LADDER||cell(x,y+dy,z)==LADDER)tail=routeAdd(queue,parent,tail,i,x,y+dy,z,allowed);
        }
        return List.of();
    }
    int count(){return count;}int surface(){return surface;}
    boolean reached(Point p){return inside(p.x,p.y,p.z)&&visited.get(index(p.x,p.y,p.z));}
    boolean near(Point p){
        if(reached(p))return true;
        for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)if(Math.abs(dx)+Math.abs(dz)<=2&&reached(new Point(p.x+dx,p.y,p.z+dz)))return true;
        return false;
    }
}
