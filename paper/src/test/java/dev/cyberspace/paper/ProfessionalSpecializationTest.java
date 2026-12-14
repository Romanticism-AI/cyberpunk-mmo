package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
import static dev.cyberspace.paper.ProfessionalSpecialization.Node.*;
public final class ProfessionalSpecializationTest{
 static int checks;static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
 static UUID resident(ResidentStore s,ResidentEconomy e,ResidentEconomy.Career c)throws Exception{UUID p=UUID.randomUUID();check(s.transact(p,Map.of(),Map.of("intro",3,"xp",50000,"profession_xp",9000),Map.of(),Map.of())&&e.choose(p,c));return p;}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-profession"),file=dir.resolve("ledger");
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);ProfessionalSpecialization spec=new ProfessionalSpecialization(s,e);new Factions(s,e);new Canteen(s,e);
  UUID rec=resident(s,e,ResidentEconomy.Career.RECOVERY),log=resident(s,e,ResidentEconomy.Career.LOGISTICS),mech=resident(s,e,ResidentEconomy.Career.MECHANIC),cook=resident(s,e,ResidentEconomy.Career.COOK),chem=resident(s,e,ResidentEconomy.Career.CHEMIST),trade=resident(s,e,ResidentEconomy.Career.TRADER);
  check(!spec.unlock(rec,RECOVERY_PRECISION)&&!spec.unlock(rec,LOGISTICS_LOAD)&&spec.unlock(rec,RECOVERY_SPEED)&&spec.unlock(rec,RECOVERY_STUDY)&&spec.unlock(rec,RECOVERY_PRECISION)&&spec.points(rec)==0&&spec.recoveryTicks(rec,40)==34);
  check(spec.unlock(log,LOGISTICS_LOAD)&&spec.unlock(log,LOGISTICS_STUDY)&&spec.unlock(log,LOGISTICS_MASTER_LOAD)&&spec.cargoBonus(log)==2&&spec.logisticsXp(log)==8);
  check(spec.unlock(mech,MECHANIC_SPEED)&&spec.unlock(mech,MECHANIC_STUDY)&&spec.unlock(mech,MECHANIC_PRECISION)&&spec.mechanicTicks(mech,80)==60);
  check(spec.unlock(cook,COOK_SPEED)&&spec.unlock(cook,COOK_SUPPLY)&&spec.unlock(cook,COOK_PRECISION)&&spec.cookTicks(cook,100)==65);
  UtilityService u=new UtilityService(s,e);check(s.transact(cook,Map.of(),Map.of(),Map.of(),Map.of("fresh_raw",1)));
  var order=u.freshOrder(cook,6000,20);check(order!=null&&!u.finishFresh(trade,order,6000,20)&&u.finishFresh(cook,order,6000,20)&&!u.finishFresh(cook,order,6000,20)&&u.freshMeal()==1&&e.credits(cook)==2);
  ChemicalWorks c=new ChemicalWorks(s,e);check(!spec.unlock(chem,CHEMIST_SPEED)&&s.transact(chem,Map.of(),Map.of("chemistry_training",3,"chemical_favors",3),Map.of(),Map.of()));
  check(spec.unlock(chem,CHEMIST_SPEED)&&spec.unlock(chem,CHEMIST_SUPPLY)&&spec.unlock(chem,CHEMIST_BATCH)&&spec.chemicalTicks(chem,240)==156);
  int cash=s.global("chemical_cash");check(!c.reserve(chem,6000,20,1)&&c.reserve(chem,6000,20,2)&&c.job(chem).quantity()==2&&s.global("chemical_reserved")==2&&s.global("chemical_cash")==cash-6);
  check(c.cancel(chem,c.job(chem))&&s.global("chemical_cash")==cash&&c.raw()==4);
  check(c.reserve(chem,6000,20)&&!c.finish(chem,c.job(chem),6155,20)&&c.finish(chem,c.job(chem),6156,20)&&c.raw()==0&&c.stock()==2&&c.calibration()==0&&e.credits(chem)==6);
  check(spec.unlock(trade,TRADER_STUDY)&&spec.unlock(trade,TRADER_MARGIN)&&spec.unlock(trade,TRADER_BULK)&&s.transact(trade,Map.of(),Map.of("rat_body",3),Map.of(),Map.of()));
  SewerFood sewer=new SewerFood(s,e);var lot=sewer.quote(trade,3);check(lot!=null&&lot.total()==13&&sewer.sell(trade,lot,20)&&!sewer.sell(trade,lot,20)&&sewer.pantry()==3&&e.credits(trade)==13);
  check(s.transact(chem,Map.of(),Map.of(),Map.of(),Map.of("chemical_raw",4,"chemical_cells",0,"chemical_calibration",1,"chemical_boards",1,"chemical_casings",1)));
  check(c.reserve(chem,30000,21,2)&&c.finish(chem,c.job(chem),30156,21)&&c.calibration()==11&&s.global("chemical_boards")==0&&s.global("chemical_casings")==0&&c.stock()==2);
  ResidentStore ss=new ResidentStore(file);ProfessionalSpecialization sp=new ProfessionalSpecialization(ss,new ResidentEconomy(ss));check(sp.has(chem,CHEMIST_BATCH)&&sp.has(trade,TRADER_BULK)&&sp.points(rec)==0);
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_PROFESSIONAL_PASS checks="+checks);
 }
}
