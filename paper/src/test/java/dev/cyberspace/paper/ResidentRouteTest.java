package dev.cyberspace.paper;
import java.util.*;
import static dev.cyberspace.paper.WalkGraph.*;
public final class ResidentRouteTest{
 static void check(boolean b){if(!b)throw new AssertionError("Resident route");}
 public static void main(String[] args){
  List<Point> path=new ArrayList<>();for(int x=0;x<=12;x++)path.add(new Point(x,65,20));
  for(int z=21;z<=27;z++)path.add(new Point(12,65,z));
  check(ResidentRoute.next(path,new Point(0,65,20)).equals(new Point(8,65,20)));
  check(ResidentRoute.next(path,new Point(8,65,20)).equals(new Point(12,65,20)));
  check(ResidentRoute.next(path,new Point(12,65,20)).equals(new Point(12,65,27)));
  check(ResidentRoute.next(path,new Point(11,65,21)).equals(new Point(11,65,20)));
  check(ResidentRoute.next(path,new Point(0,65,24))==null&&ResidentRoute.next(List.of(),new Point(0,65,20))==null);
  check(ResidentRoute.allowed(new Point(48,65,96))&&!ResidentRoute.allowed(new Point(90,58,121))&&!ResidentRoute.allowed(new Point(114,65,93)));
  // The native actor path never uses upper-floor shortcuts.
  int w=20,d=9,h=4;byte[] cells=new byte[w*d*h];Arrays.fill(cells,FREE);
  for(int z=0;z<d;z++)for(int x=0;x<w;x++)cells[z*w+x]=FLOOR;
  for(int z=0;z<8;z++)for(int y=1;y<h;y++)cells[(y*d+z)*w+9]=FLOOR;
  var g=new WalkGraph(0,64,20,w,h,d,cells);
  var found=ResidentRoute.search(g,new ResidentRoutine.Point(1,65,21),new ResidentRoutine.Point(18,65,21));
  check(!found.isEmpty()&&found.contains(new Point(9,65,28))&&found.stream().allMatch(p->p.y()==65));
  Set<Point> reachable=ResidentRoute.connected(g,new Point(1,65,21));
  check(reachable.size()==w*d-8&&reachable.contains(new Point(18,65,21))&&!reachable.contains(new Point(9,65,21)));
  check(ResidentRoute.connected(g,new Point(9,65,21)).isEmpty());
  System.out.println("ND_PAPER_RESIDENT_ROUTE_PASS");
 }
}
