package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
import static dev.cyberspace.paper.ProfessionalSpecialization.Node.*;
public final class ProtectedAgricultureTest{
 static int checks;static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-grain"),file=dir.resolve("ledger");UUID p=UUID.randomUUID(),q=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Canteen c=new Canteen(s,e);UtilityService u=new UtilityService(s,e);ProfessionalSpecialization sp=new ProfessionalSpecialization(s,e);PizzaKitchen pizza=new PizzaKitchen(s,e);
  check(s.transact(p,Map.of(),Map.of("intro",3,"xp",50000,"profession_xp",9000,"chemistry_training",3,"chemical_favors",3,"grain_seed",2,"seed",1,"clean_water",3,"serum",2,"credits",50),Map.of(),Map.of())&&e.choose(p,ResidentEconomy.Career.CHEMIST));
  check(!u.plant(p,2,6000,0,99,true)&&u.plant(p,0,6000,0,99,true)&&u.plot(0).grain()&&u.plot(0).ready()==12000);
  check(!u.raid(0,11999)&&u.raid(0,12000)&&!u.raid(0,12001)&&u.plot(0).yield()==2);
  check(u.harvest(p,0,u.plot(0),12001,20)&&u.count(p,"grain1")==2&&u.mill(p,1,false)&&u.count(p,"flour1")==1);
  check(sp.unlock(p,CHEMIST_SPEED)&&sp.unlock(p,CHEMIST_SUPPLY)&&sp.unlock(p,CHEMIST_BATCH)&&u.plant(p,2,13000,1,99,true)&&u.plot(2).yield()==6&&u.plot(2).ready()==19240);
  check(!u.raid(2,19240)&&!u.harvest(q,2,u.plot(2),50000,20)&&u.harvest(p,2,u.plot(2),19240,20)&&u.count(p,"fortified1")==6&&u.mill(p,1,true)&&u.count(p,"flour1")==3);
  check(u.sellFlour(p,u.flourQuote(p,1,1),20)&&pizza.flour()==1);
  check(s.transact(q,Map.of(),Map.of("intro",3,"profession_xp",600,"xp",5000,"needs_init",1,"hunger",10,"thirst",20,"credits",20),Map.of(),Map.of())&&e.choose(q,ResidentEconomy.Career.COOK)&&sp.unlock(q,COOK_SUPPLY));
  check(pizza.reserve(q,30000,21)&&e.kitchen(q)&&c.job(q)==null&&!c.offer(q,21,30000)&&pizza.flour()==0&&c.protein()==2&&PizzaKitchen.reservedGoods(s)==1&&pizza.cancel(q,pizza.job(q))&&pizza.flour()==1&&c.protein()==4);
  check(pizza.reserve(q,30000,21)&&!pizza.finish(q,pizza.job(q),30099,21)&&pizza.finish(q,pizza.job(q),30100,21)&&pizza.stock()==1&&pizza.flour()==0&&c.protein()==2&&PizzaKitchen.reservedGoods(s)==0);
  var meal=pizza.quote(q);check(meal!=null&&pizza.eat(q,meal)&&!pizza.eat(q,meal)&&s.get(q,"hunger")==17&&e.credits(q)==8);
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_PROTECTED_AGRICULTURE_PASS checks="+checks);
 }
}
