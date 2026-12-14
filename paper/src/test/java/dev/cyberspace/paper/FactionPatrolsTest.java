package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
import static dev.cyberspace.paper.ResidentRoutine.Role.*;
public final class FactionPatrolsTest{
 static void check(boolean v){if(!v)throw new AssertionError("Patrol regression");}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-patrol"),file=dir.resolve("ledger");
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Factions f=new Factions(s,e);TerritorialContracts t=new TerritorialContracts(s,e,f,new DistrictCampaign(s,e));
  UUID p=UUID.randomUUID();
  check(s.transact(p,Map.of(),Map.of("intro",3,"xp",5000,"chatarreros_affinity",113),Map.of(),Map.of("story_stage",4,"story_route",1,"salvage_el",3,"chemical_cells",3)));
  check(t.publish(12000));var i=t.incident();check(!t.autonomous(i.serial(),17999));
  check(FactionPatrols.plan(DRAZIC,18000,i).destination().z()==95&&FactionPatrols.plan(MORROW,18000,i).destination().z()==97);
  check(FactionPatrols.plan(BRONCE,18000,i)==null&&FactionPatrols.plan(SELENE,18000,i)==null);
  check(!t.autonomous(i.serial()+1,18100)&&t.autonomous(i.serial(),18100)&&!t.autonomous(i.serial(),18101));
  check(s.global("salvage_el")==2&&s.global("salvage_cash")==66&&e.credits(p)==0);
  check(t.publish(36000));var j=t.incident();check(t.autonomous(j.serial(),42100)&&s.global("chemical_cells")==1&&s.global("chemical_cash")==246);
  check(t.publish(60000));var k=t.incident();check(k.serial()==3&&t.autonomous(k.serial(),66100)&&s.global("salvage_el")==1&&s.global("salvage_cash")==66&&s.global("incident_auto_lost")==1);
  check(s.transact(p,Map.of(),Map.of(),Map.of(),Map.of("salvage_el",3,"chemical_cells",3)));
  check(t.publish(84000));var l=t.incident();check(s.transact(p,Map.of(),Map.of("quimiobarones_affinity",113),Map.of(),Map.of()));
  check(t.accept(p,t.quote(p,84000,20),84000,20)&&!t.autonomous(l.serial(),90100)&&t.cancel(p,t.contract(p),90200,false));
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_PATROLS_PASS");
 }
}
