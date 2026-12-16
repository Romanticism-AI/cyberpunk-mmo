package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
public final class MechanicInspectionTest {
 static void check(boolean v){if(!v)throw new AssertionError("Mechanic inspection");}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-inspection"),file=dir.resolve("ledger");UUID p=UUID.randomUUID(),other=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);
  check(s.transact(p,Map.of(),Map.of("intro",3,"career",ResidentEconomy.Career.MECHANIC.ordinal()+1),Map.of(),Map.of()));
  check(e.reserveMechanic(p,1,7000));var job=e.mechanic(p);int ready=job.ready();
  check(e.inspection(p,ready-1)==null&&e.inspection(other,ready)==null);
  var first=e.inspection(p,ready);check(first!=null&&e.inspect(p,first,first.fault().correct,ready));
  check(!e.inspect(p,first,first.fault().correct,ready)&&e.inspectionHits(p)==1&&e.professionalXp(p)==0);
  s=new ResidentStore(file);e=new ResidentEconomy(s);check(e.inspectionStep(p)==1&&e.inspectionHits(p)==1);
  var second=e.inspection(p,ready);var wrong=second.options().stream().filter(a->a!=second.fault().correct).findFirst().orElseThrow();
  check(e.inspect(p,second,wrong,ready)&&e.inspectionHits(p)==1);
  var third=e.inspection(p,ready);check(e.inspect(p,third,third.fault().correct,ready)&&e.inspection(p,ready)==null);
  check(e.inspectionHits(p)==2&&e.completeMechanic(p,job,1,ready));
  check(!e.completeMechanic(p,job,1,ready)&&e.credits(p)==14&&e.workshopKits()==1&&e.remaining(p,1)==2&&e.inspectionStep(p)==0&&e.inspectionHits(p)==0);
  check(s.get(p,"mechanic_last_checked")==3&&s.get(p,"mechanic_last_precision")==2&&e.professionalXp(p)>0);
  check(e.reserveMechanic(p,2,31000));var cancelled=e.mechanic(p);var fresh=e.inspection(p,cancelled.ready());
  check(e.inspect(p,fresh,fresh.fault().correct,cancelled.ready())&&e.cancelMechanic(p,cancelled)&&e.inspectionHits(p)==0&&e.credits(p)==14);
  check(MechanicInspection.bonus(3)==24&&MechanicInspection.bonus(-1)==0);
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_MECHANIC_INSPECTION_PASS");
 }
}
