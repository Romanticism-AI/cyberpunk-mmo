package dev.cyberspace.paper;
import static dev.cyberspace.paper.DistrictWayfinding.*;
public final class DistrictWayfindingTest{
 static void check(boolean b){if(!b)throw new AssertionError("Wayfinding");}
 public static void main(String[] args){
  check(hint(Destination.MARA,48.5,65,70.5).arrival());
  check(hint(Destination.MARA,48.5,65,100).bearing().equals("N"));
  check(hint(Destination.FILTER,48,65,70).point().equals(new Point(90,65,121)));
  check(hint(Destination.FILTER,90.5,65,121.5).bearing().equals("ABAJO"));
  check(hint(Destination.MARA,74,58,121).point().equals(new Point(90,58,121)));
  check(hint(Destination.MARA,90.5,58,121.5).bearing().equals("ARRIBA"));
  check(!hint(Destination.FILTER,74.5,50,121.5).arrival());
  check(hint(Destination.FILTER,74.5,58,121.5).arrival());
  System.out.println("ND_PAPER_WAYFINDING_PASS");
 }
}
