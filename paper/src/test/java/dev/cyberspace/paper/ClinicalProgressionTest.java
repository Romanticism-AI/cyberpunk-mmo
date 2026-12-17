package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
public final class ClinicalProgressionTest{
 static void check(boolean b){if(!b)throw new AssertionError("Clinical progression");}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-clinical-progress"),file=dir.resolve("ledger");UUID doc=UUID.randomUUID(),patient=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Clinic c=new Clinic(s,e);
  check(s.transact(doc,Map.of(),Map.of("intro",3,"career",ResidentEconomy.Career.RIPPERDOC.ordinal()+1,"clinical_training",3,"profession_xp",600,"xp",1210,"scrap",8,"component",4,"component_t2_g1",1),Map.of(),Map.of("clinic_cash",100,"story_stage",1)));
  check(s.transact(patient,Map.of(),Map.of("credits",1000),Map.of(),Map.of()));
  check(!c.supply(doc,"os_deck",0,20)&&c.supply(doc,"hands_civil",0,20)&&!c.supply(doc,"hands_civil",0,20));
  check(e.credits(doc)==48&&e.professionalXp(doc)==660&&s.global("clinic_cash")==52&&s.get(doc,"story_work_proof")==ResidentEconomy.Career.RIPPERDOC.ordinal()+1);
  check(c.qualifiedFor(doc,"hands_civil")&&!c.qualifiedFor(doc,"os_deck"));
  var preview=c.quote(patient,"hands_civil",false,6000);check(preview!=null&&c.needsOperator("hands_civil")&&c.needsOperator("os_deck")&&!c.needsOperator("arm_r1"));
  check(!c.operate(patient,preview,6000)&&c.stock("hands_civil")==1&&e.credits(patient)==1000);
  check(c.consentExact(patient,patient,preview,6000)==null);
  check(s.transact(patient,Map.of("credits",1000),Map.of("credits",999),Map.of(),Map.of())&&c.consentExact(patient,doc,preview,6000)==null);
  check(s.transact(patient,Map.of("credits",999),Map.of("credits",1000),Map.of(),Map.of()));
  var consent=c.consentExact(patient,doc,preview,6000);check(consent!=null&&c.treat(doc,patient,consent.token(),6001,20)&&e.professionalXp(doc)==724);
  check(c.supply(doc,"arm_r1",0,20)&&e.professionalXp(doc)==740); // T1 at R2 is 40% XP
  int xp=e.professionalXp(doc),cash=s.global("clinic_cash");
  check(s.transact(doc,Map.of(),Map.of(),Map.of(),Map.of("clinic_cash",0)));
  check(!c.supply(doc,"arm_r1",1,20)&&e.professionalXp(doc)==xp&&c.stock("arm_r1")==1);
  check(s.transact(doc,Map.of(),Map.of(),Map.of(),Map.of("clinic_cash",cash)));
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_CLINICAL_PROGRESSION_PASS");
 }
}
