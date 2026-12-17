package dev.cyberspace.paper;
import java.util.*;
import static dev.cyberspace.paper.WalkGraph.*;
public final class PublicRouteTest {
 static void check(boolean b){if(!b)throw new AssertionError("Public route");}
 static int i(int x,int y,int z){return (y*7+z)*9+x;}
 public static void main(String[] args){
  byte[] a=new byte[9*5*7];Arrays.fill(a,FREE);
  for(int z=0;z<7;z++)for(int x=0;x<9;x++)a[i(x,0,z)]=FLOOR;
  for(int z=0;z<6;z++)for(int y=1;y<5;y++)a[i(4,y,z)]=FLOOR;
  var g=new WalkGraph(0,0,0,9,5,7,a);
  Point origin=new Point(1,1,1),goal=new Point(7,1,1);
  var route=g.route(origin,goal,p->true,500);
  check(!route.isEmpty()&&route.getFirst().equals(origin)&&route.getLast().equals(goal)&&route.contains(new Point(4,1,6))&&route.size()==17);
  check(g.route(origin,goal,p->p.z()!=6,500).isEmpty()&&g.route(origin,goal,p->true,4).isEmpty());
  a[i(7,1,1)]=FLOOR;g=new WalkGraph(0,0,0,9,5,7,a);
  var approach=g.route(origin,goal,p->true,500);check(!approach.isEmpty()&&!approach.getLast().equals(goal));
  var noAccess=new PublicRoutePolicy(false,false,0);var access=new PublicRoutePolicy(true,true,5);
  check(!noAccess.allowed(new Point(96,50,116))&&access.allowed(new Point(96,50,116)));
  check(!noAccess.allowed(new Point(7,75,70))&&access.allowed(new Point(7,75,70)));
  check(DistrictWayfinding.hint(DistrictWayfinding.Destination.BLACKWATER,90.5,58,121.5).bearing().equals("ABAJO"));
  check(DistrictWayfinding.hint(DistrictWayfinding.Destination.WATER_ARCHIVE,39.5,65,25.5).bearing().equals("ARRIBA"));
  System.out.println("ND_PAPER_PUBLIC_ROUTE_PASS");
 }
}
