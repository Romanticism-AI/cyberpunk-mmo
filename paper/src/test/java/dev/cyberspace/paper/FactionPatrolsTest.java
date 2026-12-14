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
  check(t.publish(12000));var i=t.incident();check(!t.autonomous(i.serial(),17999,false,0)&&!t.autonomous(i.serial(),18699,false,0));
  check(FactionPatrols.plan(DRAZIC,18000,i).destination().z()==95&&FactionPatrols.plan(MORROW,18000,i).destination().z()==97);
  check(FactionPatrols.plan(BRONCE,18000,i)==null&&FactionPatrols.plan(SELENE,18000,i)==null);
  check(FactionPatrols.plan(COBRE,18199,i)==null&&FactionPatrols.plan(COBRE,18200,i).destination().equals(FactionPatrols.position(i,true,1)));
  check(FactionPatrols.plan(VELO,18400,i).destination().equals(FactionPatrols.position(i,false,2)));
  var fight=new PatrolSkirmish();PatrolSkirmish.Frame result=null;int shots=0,reloads=0;
  for(int tick=18000;tick<=18700;tick+=20){result=fight.observe(i.serial(),tick,1,7,511);for(var a:result.actions())if(a.reload())reloads++;else shots++;}
  check(Boolean.TRUE.equals(result.lost())&&shots>0&&(result.injuredMask()&1)!=0);
  fight.reset();
  for(int tick=18000;tick<=18700;tick+=20){result=fight.observe(i.serial(),tick,7,7,511);for(var a:result.actions())if(a.reload())reloads++;}
  check(Boolean.FALSE.equals(result.lost())&&reloads>0);check(fight.observe(i.serial(),18730,1,1,1).lost()==null&&fight.health(0)==30);
  check(fight.observe(i.serial(),18740,0,1,1).lost()==null);
  check(!t.autonomous(i.serial()+1,18700,false,0)&&t.autonomous(i.serial(),18700,false,2)&&!t.autonomous(i.serial(),18701,false,0));
  check(s.global("salvage_el")==2&&s.global("salvage_cash")==66&&e.credits(p)==0);
  check(t.injuredUntil(COBRE)==21100&&new ResidentStore(file).global("patrol_injury_COBRE")==21100&&t.injuredUntil(BRONCE)==0);
  check(t.publish(36000));var j=t.incident();check(t.autonomous(j.serial(),42700,false,0)&&s.global("chemical_cells")==1&&s.global("chemical_cash")==246);
  check(t.publish(60000));var k=t.incident();check(k.serial()==3&&t.autonomous(k.serial(),66700,true,0)&&s.global("salvage_el")==1&&s.global("salvage_cash")==66&&s.global("incident_auto_lost")==1);
  check(s.transact(p,Map.of(),Map.of(),Map.of(),Map.of("salvage_el",3,"chemical_cells",3)));
  check(t.publish(84000));var l=t.incident();check(s.transact(p,Map.of(),Map.of("quimiobarones_affinity",113),Map.of(),Map.of()));
  check(t.accept(p,t.quote(p,84000,20),84000,20)&&!t.autonomous(l.serial(),90700,false,0)&&t.cancel(p,t.contract(p),90200,false));
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_PATROLS_PASS");
 }
}
