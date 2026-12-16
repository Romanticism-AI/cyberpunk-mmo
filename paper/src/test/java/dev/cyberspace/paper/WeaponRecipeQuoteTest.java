package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.core.CombatRules.Weapon.*;
public final class WeaponRecipeQuoteTest{
 static void check(boolean v){if(!v)throw new AssertionError("Weapon recipe quote");}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-recipe"),file=dir.resolve("ledger");UUID p=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);StreetEquipment g=new StreetEquipment(s,e);
  check(s.transact(p,Map.of(),Map.of("intro",3,"scrap",12,"component",5,"credits",50),Map.of(),Map.of()));
  check(g.commission(p,SIDEARM,6000));var order=g.order(p);var original=g.recipe(p,SIDEARM);
  check(original!=null&&original.inputs().get("scrap")==5&&original.inputs().containsKey("component"));
  check(s.transact(p,Map.of("scrap",12),Map.of("scrap",0,"scrap_retail",12),Map.of(),Map.of()));
  check(!g.complete(p,order,6100,original)&&!g.owns(p,SIDEARM)&&e.credits(p)==50);
  var retail=g.recipe(p,SIDEARM);check(retail!=null&&!retail.equals(original)&&retail.inputs().get("scrap_retail")==5);
  check(g.complete(p,order,6100,retail)&&!g.complete(p,order,6101,retail)&&g.owns(p,SIDEARM)&&s.get(p,"scrap_retail")==7&&e.credits(p)==38);
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_WEAPON_RECIPE_PASS");
 }
}
