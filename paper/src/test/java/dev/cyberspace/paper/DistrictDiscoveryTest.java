package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
import static dev.cyberspace.paper.DistrictDiscovery.Landmark.*;
public final class DistrictDiscoveryTest{
 static void check(boolean b){if(!b)throw new AssertionError("Discovery");}
 public static void main(String[] args)throws Exception{
  var dir=Files.createTempDirectory("nd-discovery");var file=dir.resolve("ledger");var p=UUID.randomUUID();var s=new ResidentStore(file);var e=new ResidentEconomy(s);var c=new DistrictCampaign(s,e);var d=new DistrictDiscovery(s,e,c);
  check(!d.permitted(p,EXCHANGE)&&d.observe(p,EXCHANGE,0)==null);
  check(s.transact(p,Map.of(),Map.of("intro",3),Map.of(),Map.of()));
  check(!d.permitted(p,BLACKWATER)&&EXCHANGE.near(105.5,65,38.5)&&!EXCHANGE.near(105.5,70,38.5));
  check(d.observe(p,EXCHANGE,100)==null&&d.observe(p,EXCHANGE,120)==null&&d.observe(p,EXCHANGE,160)==null&&d.observe(p,EXCHANGE,180)==null);
  var result=d.observe(p,EXCHANGE,200);check(result!=null&&result.xp()==12&&d.count(p)==1&&e.xp(p)==12);
  check(d.observe(p,EXCHANGE,220)==null&&d.observe(p,EXCHANGE,240)==null&&d.observe(p,EXCHANGE,260)==null&&e.xp(p)==12);
  check(d.observe(p,ANTENNA,280)==null&&d.observe(p,ANTENNA,300)==null);
  d.retain(Set.of());check(d.observe(p,ANTENNA,320)==null&&d.observe(p,ANTENNA,340)==null);
  check(d.observe(p,ANTENNA,360).xp()==20);
  s=new ResidentStore(file);e=new ResidentEconomy(s);d=new DistrictDiscovery(s,e,new DistrictCampaign(s,e));check(d.count(p)==2&&e.xp(p)==32&&d.observe(p,ANTENNA,400)==null);
  check(e.credits(p)==0&&e.professionalXp(p)==0);
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_DISCOVERY_PASS");
 }
}
