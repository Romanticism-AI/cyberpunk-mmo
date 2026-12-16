package dev.cyberspace.paper;
import java.util.*;
import dev.cyberspace.cyberware.Cyberware;
public final class ImplantArtTest {
 static void check(boolean ok){if(!ok)throw new AssertionError("Implant art");}
 public static void main(String[] args){
  Set<Integer> ids=new HashSet<>();for(String id:Clinic.AVAILABLE)check(ids.add(ImplantArt.model(id)));
  check(ids.size()==12);
  var p=Cyberware.Profile.empty().install("arm_r1").profile().install("os_deck").profile();
  check(ImplantArt.exterior(p).equals(Map.of(Cyberware.Slot.ARM_RIGHT,"arm_r1")));
  check(ImplantArt.exterior(p.remove(Cyberware.Slot.ARM_RIGHT).profile()).isEmpty());
  check(ImplantArt.mount("eye_scrap").head()&&ImplantArt.mount("skeleton_mil")==null&&ImplantArt.mount("circulatory_chem")==null);
  System.out.println("ND_PAPER_IMPLANT_ART_PASS");
 }
}
