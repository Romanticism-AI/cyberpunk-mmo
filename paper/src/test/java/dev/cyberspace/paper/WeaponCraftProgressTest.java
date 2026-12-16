package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.core.CombatRules.Weapon.*;
public final class WeaponCraftProgressTest {
 static void check(boolean b){if(!b)throw new AssertionError("Weapon fabrication progress");}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-craft-progress"),file=dir.resolve("ledger");UUID p=UUID.randomUUID(),buyer=UUID.randomUUID(),npc=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);StreetEquipment g=new StreetEquipment(s,e);
  check(s.transact(p,Map.of(),Map.of("intro",3,"career",ResidentEconomy.Career.MECHANIC.ordinal()+1,"scrap",20,"component",10),Map.of(),Map.of("story_stage",DistrictCampaign.Stage.NETWORK.ordinal())));
  check(s.transact(buyer,Map.of(),Map.of("intro",3,"credits",100),Map.of(),Map.of()));
  check(s.transact(npc,Map.of(),Map.of("intro",3,"scrap",10,"component",5,"credits",100),Map.of(),Map.of()));
  check(g.commission(p,SIDEARM,6000));var order=g.order(p);var recipe=g.recipe(p,SIDEARM);
  check(g.nominalCraftXp(p,SIDEARM,recipe.finish())==30&&g.complete(p,order,order.ready(),recipe,20));
  check(e.professionalXp(p)==30&&g.crafted(p,SIDEARM)==1&&s.get(p,"story_work_proof")==ResidentEconomy.Career.MECHANIC.ordinal()+1);
  check(!g.complete(p,order,order.ready(),recipe,20)&&e.professionalXp(p)==30);
  var x=new EquipmentExchange(s,e,g);var offer=x.offer(p,buyer,SIDEARM,30,6300);check(offer!=null&&x.accept(buyer,p,offer.token(),6301));
  check(g.commission(p,SIDEARM,6400));var repeat=g.order(p);var recipe2=g.recipe(p,SIDEARM);
  check(g.nominalCraftXp(p,SIDEARM,recipe2.finish())==15&&g.complete(p,repeat,repeat.ready(),recipe2,20));
  check(e.professionalXp(p)==45&&g.crafted(p,SIDEARM)==2&&e.remaining(p,20)==3&&e.completedJobs(p)==0);
  check(g.commission(npc,SIDEARM,6700));var bought=g.order(npc);
  check(g.complete(npc,bought,bought.ready(),g.recipe(npc,SIDEARM),20)&&e.professionalXp(npc)==0&&g.crafted(npc,SIDEARM)==0);
  s=new ResidentStore(file);e=new ResidentEconomy(s);g=new StreetEquipment(s,e);check(e.professionalXp(p)==45&&g.crafted(p,SIDEARM)==2);
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_WEAPON_CRAFT_PROGRESS_PASS");
 }
}
