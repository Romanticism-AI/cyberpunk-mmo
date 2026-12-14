package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.paper.IndustrialCooperation.Step.*;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;

public final class IndustrialCooperationTest {
 static void check(boolean b){if(!b)throw new AssertionError("Industrial cooperation");}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-coop"),file=dir.resolve("ledger");UUID a=UUID.randomUUID(),b=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);IndustrialCooperation c=new IndustrialCooperation(s,e);
  check(s.transact(a,Map.of(),Map.of("intro",3,"career",RECOVERY.ordinal()+1,"scrap",4,"component",2),Map.of(),Map.of("story_stage",4)));
  check(s.transact(b,Map.of(),Map.of("intro",3,"career",MECHANIC.ordinal()+1,"profession_xp",5000),Map.of(),Map.of()));
  check(c.quote(a,SUPPLY,11999,1)==null&&c.quote(b,SUPPLY,12000,1)==null);
  var offer=c.quote(a,SUPPLY,12000,1);check(offer!=null&&c.settle(a,offer,12000,1)&&!c.settle(a,offer,12001,1));
  check(e.credits(a)==30&&s.get(a,"scrap")==2&&s.get(a,"component")==1&&e.workshopCash()==556&&s.global("cooperation_wage")==14&&e.workshopKits()==0);
  s=new ResidentStore(file);e=new ResidentEconomy(s);c=new IndustrialCooperation(s,e);
  check(c.pending()&&c.quote(a,ASSEMBLE,12120,1)==null&&c.quote(b,ASSEMBLE,12120,1)==null);
  check(c.transportPlan(12120).destination().equals(IndustrialCooperation.TERMINAL));
  check(!c.carry(12120,IndustrialCooperation.Transit.CARRYING)&&c.carry(12120,IndustrialCooperation.Transit.WAITING));
  check(!c.carry(12121,IndustrialCooperation.Transit.WAITING));
  s=new ResidentStore(file);e=new ResidentEconomy(s);c=new IndustrialCooperation(s,e);
  check(c.transit()==IndustrialCooperation.Transit.CARRYING&&c.transportPlan(12200).destination().equals(IndustrialCooperation.BENCH));
  check(c.quote(b,ASSEMBLE,12200,1)==null&&c.carry(12200,IndustrialCooperation.Transit.CARRYING));
  check(c.quote(b,ASSEMBLE,12319,1)==null&&c.transportPlan(12320)==null);
  var assembly=c.quote(b,ASSEMBLE,12320,1);check(assembly!=null);
  check(s.transact(b,Map.of(),Map.of(),Map.of(),Map.of("workshop_kits",6)));
  check(!c.settle(b,assembly,12320,1)&&c.pending()&&e.credits(b)==0);
  check(s.transact(b,Map.of(),Map.of(),Map.of(),Map.of("workshop_kits",2)));
  check(c.settle(b,assembly,12320,1)&&!c.settle(b,assembly,12320,1));
  check(!c.pending()&&e.workshopKits()==3&&e.credits(b)==14&&e.workshopCash()==556&&s.global("cooperation_wage")==0);
  check(e.remaining(a,1)==2&&e.remaining(b,1)==2&&c.quote(a,SUPPLY,13000,2)==null);
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_INDUSTRIAL_COOP_PASS");
 }
}
