package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.core.CombatRules.Weapon.*;
import static dev.cyberspace.paper.WeaponCraftQuality.Finish.*;
public final class WeaponCraftQualityTest {
 static void check(boolean v){if(!v)throw new AssertionError("Weapon craft quality");}
 public static void main(String[] args)throws Exception{
  check(WeaponCraftQuality.calculate(Map.of("scrap_t2_g3",2),2,5)==SUPERIOR);
  check(WeaponCraftQuality.calculate(Map.of("scrap_t2_g3",2),2,3)==SELECTED);
  check(WeaponCraftQuality.calculate(Map.of("scrap_t2_g3",2),1,5)==STANDARD);
  check(WeaponCraftQuality.calculate(Map.of("scrap_t2_g3",1,"component_t2_g1",1),2,5)==SELECTED);
  check(WeaponCraftQuality.effort(SUPERIOR,6)==5&&WeaponCraftQuality.effort(SELECTED,10)==9);
  Path dir=Files.createTempDirectory("nd-finish"),file=dir.resolve("ledger");UUID p=UUID.randomUUID(),q=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);StreetEquipment g=new StreetEquipment(s,e);
  check(s.transact(p,Map.of(),Map.of("intro",3,"career",ResidentEconomy.Career.MECHANIC.ordinal()+1,"xp",50000,"profession_xp",50000,"scrap",64,"component",64,"scrap_t2_g1",8,"component_t2_g1",8,"scrap_t2_g3",8,"component_t2_g3",8),Map.of(),Map.of()));
  check(s.transact(q,Map.of(),Map.of("intro",3,"xp",50000,"credits",500),Map.of(),Map.of()));
  check(g.commission(p,COMPACT,6000));var order=g.order(p);
  var basic=g.recipe(p,COMPACT);var premium=g.recipe(p,COMPACT,true);
  check(basic!=null&&premium!=null&&premium.finish()==SUPERIOR&&basic.finish()==STANDARD);
  check(premium.inputs().get("scrap_t2_g3")>=2&&premium.inputs().get("component_t2_g3")>=1);
  check(g.complete(p,order,order.ready(),premium)&&g.finish(p,COMPACT)==SUPERIOR&&g.tier(p,COMPACT)==2);
  check(!g.complete(p,order,order.ready(),premium));
  s=new ResidentStore(file);e=new ResidentEconomy(s);g=new StreetEquipment(s,e);
  check(g.finish(p,COMPACT)==SUPERIOR);
  EquipmentExchange x=new EquipmentExchange(s,e,g);var offer=x.offer(p,q,COMPACT,100,7000);
  check(offer!=null&&x.accept(q,p,offer.token(),7001)&&g.finish(q,COMPACT)==SUPERIOR&&!g.owns(p,COMPACT)&&g.finish(p,COMPACT)==STANDARD);
  check(g.tier(q,COMPACT)==2&&e.credits(q)==400);
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_WEAPON_QUALITY_PASS");
 }
}
