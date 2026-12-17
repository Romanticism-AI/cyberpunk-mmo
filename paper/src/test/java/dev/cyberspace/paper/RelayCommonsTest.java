package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;
public final class RelayCommonsTest{
 static void check(boolean b){if(!b)throw new AssertionError("Relay Commons");}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-relay"),file=dir.resolve("ledger");UUID m=UUID.randomUUID(),l=UUID.randomUUID(),other=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);DistrictCampaign c=new DistrictCampaign(s,e);RelayCommons r=new RelayCommons(s,e,c);
  for(UUID p:List.of(m,l,other))check(s.transact(p,Map.of(),Map.of("intro",3,"career",(p.equals(m)?MECHANIC:LOGISTICS).ordinal()+1,"profession_xp",600,"scrap",2,"component",2),Map.of(),Map.of("story_stage",1)));
  var first=r.state();check(!r.supply(l,first,6000,20)&&r.supply(m,first,6000,20)&&!r.supply(m,first,6000,20));
  check(e.credits(m)==30&&s.get(m,"scrap")==1&&s.get(m,"component")==1&&e.treasury()==370&&e.remaining(m,20)==2);
  check(!r.test(l,RelayCommons.Site.ANTENNA,r.state(),6010,20)&&r.test(l,RelayCommons.Site.SWITCH,r.state(),6010,20));
  s=new ResidentStore(file);e=new ResidentEconomy(s);c=new DistrictCampaign(s,e);r=new RelayCommons(s,e,c);
  check(!r.test(other,RelayCommons.Site.ANTENNA,r.state(),6020,20)&&r.test(l,RelayCommons.Site.ANTENNA,r.state(),6020,20));
  check(r.powered(6020)&&e.credits(l)==10&&e.treasury()==360&&e.remaining(l,20)==2&&!r.test(l,RelayCommons.Site.ANTENNA,r.state(),6030,20));
  check(!r.supply(m,r.state(),30000,21)&&!r.powered(54020)&&r.supply(m,r.state(),55000,21));
  check(r.test(l,RelayCommons.Site.SWITCH,r.state(),56000,21));
  var stale=r.state();check(!r.test(other,RelayCommons.Site.SWITCH,stale,57799,21)&&r.test(other,RelayCommons.Site.SWITCH,stale,57800,21));
  check(!r.test(l,RelayCommons.Site.ANTENNA,r.state(),57801,21)&&!r.test(other,RelayCommons.Site.ANTENNA,stale,57801,21));
  check(!r.test(l,RelayCommons.Site.SWITCH,r.state(),79000,21)&&!r.supply(m,r.state(),79000,22));
  check(s.transact(m,Map.of("scrap",0,"component",0),Map.of("scrap",1,"component",1),Map.of(),Map.of())&&r.supply(m,r.state(),79000,22));
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_RELAY_COMMONS_PASS");
 }
}
