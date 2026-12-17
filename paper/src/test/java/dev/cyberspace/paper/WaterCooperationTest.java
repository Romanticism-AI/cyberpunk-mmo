package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;
import static dev.cyberspace.paper.WaterCooperation.Step.*;
import dev.cyberspace.workshop.PaperDomainAccess;
public final class WaterCooperationTest {
 static void check(boolean b){if(!b)throw new AssertionError("Water project");}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-water-project"),file=dir.resolve("ledger");UUID supplier=UUID.randomUUID(),courier=UUID.randomUUID(),other=UUID.randomUUID(),chemist=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);WaterCooperation w=new WaterCooperation(s,e);
  check(s.transact(supplier,Map.of(),Map.of("intro",3,"career",RECOVERY.ordinal()+1,"profession_xp",3000,"substrate_t3_g2",1),Map.of(),Map.of("story_stage",4,"filter_demand",12,"utility_cash",500)));
  for(UUID p:List.of(courier,other))check(s.transact(p,Map.of(),Map.of("intro",3,"career",LOGISTICS.ordinal()+1,"profession_xp",600),Map.of(),Map.of()));
  check(s.transact(chemist,Map.of(),Map.of("intro",3,"career",CHEMIST.ordinal()+1,"profession_xp",3000,"chemistry_training",3),Map.of(),Map.of()));
  int price=PaperDomainAccess.filterPrice(2);
  var sale=w.quote(supplier,SUPPLY,2,7000,20);check(sale!=null&&w.settle(supplier,sale,7000,20)&&!w.settle(supplier,sale,7000,20)&&e.credits(supplier)==price&&s.global("utility_cash")==500-price-18);
  var pick=w.quote(courier,PICKUP,0,7001,20);check(w.settle(courier,pick,7001,20)&&w.quote(other,INSPECT,0,7002,20)==null&&w.quote(courier,DELIVER,0,7002,20)==null);
  check(w.settle(courier,w.quote(courier,INSPECT,0,7003,20),7003,20));
  s=new ResidentStore(file);e=new ResidentEconomy(s);w=new WaterCooperation(s,e);check(w.phase()==WaterCooperation.Phase.INSPECTED);
  w.expire(55001);check(w.phase()==WaterCooperation.Phase.STORED&&w.quote(courier,DELIVER,0,55002,20)==null);
  check(w.settle(other,w.quote(other,PICKUP,0,55003,20),55003,20)&&w.settle(other,w.quote(other,INSPECT,0,55004,20),55004,20));
  check(w.settle(other,w.quote(other,DELIVER,0,55005,20),55005,20)&&e.credits(other)==8&&e.credits(courier)==0);
  var install=w.quote(chemist,INSTALL,0,55006,20);check(install!=null&&w.settle(chemist,install,55006,20)&&!w.settle(chemist,install,55006,20));
  check(s.global("filter_charges")==PaperDomainAccess.filterCharges(2)&&s.global("filter_demand")==0&&s.global("water_project_wage")==0&&e.credits(chemist)==10&&s.get(supplier,"substrate_t3_g2")==0);
  check(e.remaining(supplier,20)==2&&e.remaining(other,20)==2&&e.remaining(chemist,20)==2);
  // A normal supply may arrive while the cooperative lot is in transit.
  // Its remaining charges must never be erased by the later installation.
  int tick=79000;
  check(s.transact(supplier,Map.of(),Map.of("substrate_t3_g3",1,"substrate_t3_g1",1,"credits",1000,"raw_water",1),Map.of(),Map.of("filter_charges",0,"filter_demand",12,"utility_cash",500)));
  check(w.settle(supplier,w.quote(supplier,SUPPLY,3,tick,21),tick,21));
  check(w.settle(other,w.quote(other,PICKUP,0,tick+1,21),tick+1,21)&&w.settle(other,w.quote(other,INSPECT,0,tick+2,21),tick+2,21)&&w.settle(other,w.quote(other,DELIVER,0,tick+3,21),tick+3,21));
  UtilityService utility=new UtilityService(s,e);var regular=utility.mediaQuote(supplier,1,false);
  check(regular!=null&&utility.supplyMedia(supplier,regular,21));
  int remaining=s.global("filter_charges");
  var queued=w.quote(chemist,INSTALL,0,tick+4,21);
  check(queued!=null&&w.settle(chemist,queued,tick+4,21)&&!w.settle(chemist,queued,tick+4,21));
  check(s.global("filter_charges")==remaining&&utility.queuedGrade()==3&&s.global("water_project_wage")==0);
  check(s.transact(supplier,Map.of(),Map.of("substrate_t3_g1",1),Map.of(),Map.of("filter_charges",1)));
  check(utility.mediaQuote(supplier,1,false)==null&&w.quote(supplier,SUPPLY,1,103000,22)==null);
  s=new ResidentStore(file);e=new ResidentEconomy(s);utility=new UtilityService(s,e);
  check(utility.queuedGrade()==3&&utility.filter(supplier,utility.fee())&&utility.queuedGrade()==0&&s.global("filter_charges")==PaperDomainAccess.filterCharges(3)&&s.global("filter_demand")==0);
  check(!utility.filter(supplier,utility.fee())&&s.global("filter_charges")==PaperDomainAccess.filterCharges(3));
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_WATER_COOPERATION_PASS");
 }
}
