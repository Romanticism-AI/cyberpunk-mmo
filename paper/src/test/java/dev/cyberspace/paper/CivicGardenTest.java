package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
import static dev.cyberspace.paper.CivicGarden.Task.*;
import static dev.cyberspace.paper.ResidentRoutine.Role.*;
public final class CivicGardenTest{
 static int checks;static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-civic"),file=dir.resolve("ledger");UUID p=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);new Canteen(s,e);new UtilityService(s,e);CivicGarden g=new CivicGarden(s,e);
  check(g.task(6000)==IDLE&&s.transact(p,Map.of(),Map.of("guano_clean",1,"needs_init",1,"hunger",8,"thirst",5),Map.of(),Map.of("rations",4,"protein",2)));
  check(g.task(6000)==PLANT&&g.quote(p,6000)!=null&&g.procure(p,g.quote(p,6000),6000,20)&&!g.procure(p,g.quote(p,6000),6000,20)&&e.credits(p)==20&&g.task(6000)==PICKUP);
  check(!g.act(PLANT,6000)&&g.act(PICKUP,6000)&&g.nutrient()==2&&g.act(PLANT,6100)&&g.crop().ready()==10180&&g.crop().yield()==4&&g.nutrient()==0&&s.global("cultivation_packs")==3&&s.global("drinking")==3);
  check(!g.act(HARVEST,10179)&&g.act(HARVEST,10180)&&g.cargo()==4&&g.stock()==0&&!g.act(HARVEST,10181));
  ResidentStore ss=new ResidentStore(file);ResidentEconomy ee=new ResidentEconomy(ss);CivicGarden gg=new CivicGarden(ss,ee);
  check(gg.task(10180)==DELIVER&&gg.origin().equals(CivicGarden.GARDEN)&&gg.act(DELIVER,10200)&&gg.cargo()==0&&gg.stock()==4&&!gg.act(DELIVER,10201));
  check(gg.relief(p,10200)==null&&ss.transact(p,Map.of(),Map.of("credits",0),Map.of(),Map.of()));
  var relief=gg.relief(p,10200);check(relief!=null&&gg.serve(p,relief,10200)&&!gg.serve(p,relief,10200)&&ss.get(p,"hunger")==10&&ss.get(p,"thirst")==5&&gg.stock()==3);
  check(!gg.mealDue(INES,10800)&&ss.transact(p,Map.of(),Map.of(),Map.of(),Map.of("rations",20)));
  int cash=ss.global("food_cash");check(!gg.citizenMeal(INES,10799)&&gg.citizenMeal(INES,10800)&&!gg.citizenMeal(INES,10801)&&ss.global("rations")==19&&ss.global("food_cash")==cash+5);
  check(!gg.citizenMeal(RUI,11199)&&gg.citizenMeal(RUI,11200)&&!gg.citizenMeal(ADA,12000));
  check(UtilityService.cropAge(6000,10800,6000,7)==0&&UtilityService.cropAge(6000,10800,8400,7)==4&&UtilityService.cropAge(6000,10800,10800,7)==7&&UtilityService.cropAge(6000,10800,20000,7)==7);
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_CIVIC_GARDEN_PASS checks="+checks);
 }
}
