package dev.cyberspace.paper;
public final class WalkGraphTest{
 static void check(boolean b){if(!b)throw new AssertionError("Physical graph");}
 static int i(int x,int y,int z){return (y*5+z)*7+x;}
 public static void main(String[] args){
  byte[] a=new byte[7*7*5];java.util.Arrays.fill(a,WalkGraph.FREE);
  for(int z=0;z<5;z++)for(int x=0;x<7;x++)a[i(x,0,z)]=WalkGraph.FLOOR;
  // Solid divider; upper walkway reachable only through ladder.
  for(int z=0;z<5;z++)for(int y=1;y<7;y++)a[i(3,y,z)]=WalkGraph.FLOOR;
  for(int z=0;z<5;z++)for(int x=0;x<3;x++)a[i(x,3,z)]=WalkGraph.FLOOR;
  for(int y=1;y<=4;y++)a[i(1,y,1)]=WalkGraph.LADDER;
  WalkGraph g=new WalkGraph(0,0,0,7,7,5,a);g.explore(new WalkGraph.Point(1,1,2),1);
  check(g.reached(new WalkGraph.Point(2,1,3))&&!g.reached(new WalkGraph.Point(5,1,3)));
  check(g.reached(new WalkGraph.Point(2,4,2))&&g.near(new WalkGraph.Point(3,4,2))&&g.surface()>=14);
  a[i(1,2,1)]=WalkGraph.FLOOR;g=new WalkGraph(0,0,0,7,7,5,a);g.explore(new WalkGraph.Point(2,1,2),1);
  check(!g.reached(new WalkGraph.Point(2,4,2)));
  System.out.println("ND_PAPER_WALK_GRAPH_PASS");
 }
}
