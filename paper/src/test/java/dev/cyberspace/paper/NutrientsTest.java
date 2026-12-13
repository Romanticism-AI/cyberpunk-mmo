package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
public final class NutrientsTest{
 static int checks;static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-nutrient"),file=dir.resolve("ledger");UUID p=UUID.randomUUID(),q=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);UtilityService u=new UtilityService(s,e);
  check(s.transact(p,Map.of(),Map.of("intro",3,"xp",50000,"profession_xp",3000,"chemistry_training",3,"guano_clean",1,"clean_water",5,"bottle",15,"substrate_t3_g3",1,"seed",2),Map.of(),Map.of())&&e.choose(p,ResidentEconomy.Career.CHEMIST));
  check(u.serumBatch(p,2,1,20)&&!u.serumBatch(p,2,1,20)&&u.count(p,"serum_t2")==4&&u.count(p,"bottle")==12);
  check(u.serumBatch(p,3,3,20)&&u.count(p,"serum_t3")==12&&u.count(p,"clean_water")==2&&u.count(p,"bottle")==2);
  check(u.plant(p,0,6000,2,99)&&u.plot(0).ready()==10080&&u.plot(0).yield()==5);
  check(u.plant(p,1,6000,3,99)&&u.plot(1).ready()==9360&&u.plot(1).yield()==7);
  check(!u.harvest(q,0,u.plot(0),34079,20)&&u.harvest(q,0,u.plot(0),34080,20)&&u.count(q,"beet1")==5&&e.xp(q)==0);
  check(u.harvest(p,1,u.plot(1),9360,20)&&u.count(p,"beet1")==7&&u.count(p,"bottle")==6);
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_NUTRIENTS_PASS checks="+checks);
 }
}
