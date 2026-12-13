package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
import static dev.cyberspace.paper.BiologicalCommerce.Deal.*;
public final class BiologicalCommerceTest{
 static int checks;static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-bio"),file=dir.resolve("ledger");UUID p=UUID.randomUUID(),q=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);new Canteen(s,e);Factions f=new Factions(s,e);new ChemicalWorks(s,e);BiologicalCommerce b=new BiologicalCommerce(s,e);
  check(s.transact(p,Map.of(),Map.of("bat_body",2,"credits",100,"intro",3,"xp",5000,"profession_xp",600,"mutant_meat",1,"needs_init",1,"hunger",7,"thirst",20),Map.of(),Map.of())&&e.choose(p,ResidentEconomy.Career.COOK));
  var offer=b.quote(p,BODY);check(offer!=null&&!b.settle(q,offer,6000,20)&&b.settle(p,offer,6000,20)&&!b.settle(p,offer,6000,20));
  check(b.settle(p,b.quote(p,BUTCHER),6000,20)&&s.get(p,"bat_meat")==1&&s.get(p,"bat_body")==0);
  check(b.settle(p,b.quote(p,MEAT),6000,20)&&b.batStock()==2);
  check(b.process(6000)&&!b.process(6001)&&b.process(6100)&&b.process(6200)&&b.meals()==2);
  check(b.settle(p,b.quote(p,MEAL),6300,20)&&s.get(p,"hunger")==17&&b.meals()==1);
  check(b.quote(p,MUTANT)==null&&s.transact(p,Map.of(),Map.of("quimiobarones_affinity",131),Map.of(),Map.of("story_stage",4,"story_route",1)));
  check(b.settle(p,b.quote(p,MUTANT),6300,20)&&s.global("chemical_raw")==4&&s.global("mutant_samples")==1&&f.score(p,Factions.Side.QUIMIOBARONES)==32);
  check(e.credits(p)==158&&s.get(p,"mutant_meat")==0);
  int cash=s.global("chemical_cash");check(b.exportSamples(0)&&!b.exportSamples(0)&&s.global("mutant_samples")==0&&s.global("chemical_cash")==cash+72);
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_BIO_COMMERCE_PASS checks="+checks);
 }
}
