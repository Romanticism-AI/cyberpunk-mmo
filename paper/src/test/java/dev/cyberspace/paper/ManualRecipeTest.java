package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.core.CombatRules.Weapon.*;
public final class ManualRecipeTest {
 static void check(boolean b){if(!b)throw new AssertionError("Manual recipe");}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-manual"),file=dir.resolve("ledger");UUID p=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);StreetEquipment g=new StreetEquipment(s,e);
  check(s.transact(p,Map.of(),Map.of("intro",3,"career",ResidentEconomy.Career.MECHANIC.ordinal()+1,"xp",50000,"profession_xp",50000,"scrap",64,"component",64,"scrap_t2_g3",8,"component_t2_g3",8),Map.of(),Map.of()));
  check(g.commission(p,COMPACT,6000));var order=g.order(p);var auto=g.recipe(p,COMPACT);
  check(auto!=null&&g.customRecipe(p,COMPACT,Map.of("scrap",1))==null);
  Map<String,Integer> draft=new HashMap<>(auto.inputs());draft.put("credits",1);
  check(g.customRecipe(p,COMPACT,draft)==null);draft.remove("credits");
  var valid=g.customRecipe(p,COMPACT,draft);check(valid!=null&&valid.custom());
  var bad=new HashMap<>(draft);int n=bad.remove("scrap_t2_g3");bad.merge("scrap",n,Integer::sum);
  check(g.customRecipe(p,COMPACT,bad)==null);
  check(s.transact(p,Map.of("scrap_t2_g3",8),Map.of("scrap_t2_g3",0),Map.of(),Map.of()));
  check(!g.complete(p,order,order.ready(),valid)&&!g.owns(p,COMPACT));
  check(s.transact(p,Map.of("scrap_t2_g3",0),Map.of("scrap_t2_g3",8),Map.of(),Map.of()));
  check(g.complete(p,order,order.ready(),valid)&&g.owns(p,COMPACT)&&!g.complete(p,order,order.ready(),valid));
  check(s.get(p,"scrap_t2_g3")==8-draft.get("scrap_t2_g3"));
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_MANUAL_RECIPE_PASS");
 }
}
