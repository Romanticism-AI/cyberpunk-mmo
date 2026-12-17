package dev.cyberspace.paper;
import java.util.*;
public final class MaterialArtTest {
 static void check(boolean b){if(!b)throw new AssertionError("Material art coverage");}
 public static void main(String[] args){
  check(new HashSet<>(MaterialArt.KEYS).equals(new HashSet<>(Housing.resources())));
  Set<Integer> ids=new HashSet<>();
  for(String key:Housing.resources()){int id=MaterialArt.model(key);check(id>=MaterialArt.FIRST&&id<=MaterialArt.LAST&&ids.add(id));}
  check(ids.size()==64&&MaterialArt.model("credits")==0);
  System.out.println("ND_PAPER_MATERIAL_ART_PASS");
 }
}
