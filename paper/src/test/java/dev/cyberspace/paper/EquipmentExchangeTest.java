package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
import static dev.cyberspace.core.CombatRules.Weapon.*;
import static dev.cyberspace.core.CombatRules.Family.BLUNT;
public final class EquipmentExchangeTest{
 static int checks;static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-exchange"),file=dir.resolve("ledger");UUID p=UUID.randomUUID(),q=UUID.randomUUID(),other=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Factions f=new Factions(s,e);DistrictCampaign c=new DistrictCampaign(s,e);TerritorialContracts t=new TerritorialContracts(s,e,f,c);StreetEquipment g=new StreetEquipment(s,e);EquipmentExchange x=new EquipmentExchange(s,e,g);
  check(s.transact(p,Map.of(),Map.of("intro",3,"xp",5000,"profession_xp",600,"scrap",20,"component",8,"scrap_t2_g1",2,"component_t2_g1",1,"chatarreros_affinity",113),Map.of(),Map.of("story_stage",4,"story_route",1,"salvage_el",2))&&e.choose(p,ResidentEconomy.Career.MECHANIC));
  check(s.transact(q,Map.of(),Map.of("intro",3,"xp",5000,"credits",200,"chatarreros_affinity",113),Map.of(),Map.of()));
  check(!g.blueprint(p,INDUSTRIAL_RAM)&&!g.canOrder(p,INDUSTRIAL_RAM,6000));
  check(t.publish(12000)&&t.accept(p,t.quote(p,12000,20),12000,20)&&t.strike(p,t.incident().serial(),48,BLUNT,12100,20).won());
  check(g.blueprint(p,INDUSTRIAL_RAM)&&g.commission(p,INDUSTRIAL_RAM,12100)&&g.complete(p,g.order(p),12240)&&g.owns(p,INDUSTRIAL_RAM));
  check(g.equip(p,INDUSTRIAL_RAM,12240)&&x.quote(p,q,INDUSTRIAL_RAM,100)==null&&g.equip(p,null,12250));
  var o=x.offer(p,q,INDUSTRIAL_RAM,100,12260);check(o!=null&&!x.accept(other,p,o.token(),12261)&&x.accept(q,p,o.token(),12261)&&!x.accept(q,p,o.token(),12262));
  check(!g.owns(p,INDUSTRIAL_RAM)&&g.owns(q,INDUSTRIAL_RAM)&&e.credits(p)==118&&e.credits(q)==100&&g.equip(q,INDUSTRIAL_RAM,12262));
  check(!g.canOrder(q,ION_DRIVER,12270)&&!g.canOrder(q,PRECISION,12270)&&g.canOrder(p,INDUSTRIAL_RAM,12270)==false);
  ResidentStore ss=new ResidentStore(file);StreetEquipment gg=new StreetEquipment(ss,new ResidentEconomy(ss));check(gg.owns(q,INDUSTRIAL_RAM)&&!gg.owns(p,INDUSTRIAL_RAM));
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_EQUIPMENT_EXCHANGE_PASS checks="+checks);
 }
}
