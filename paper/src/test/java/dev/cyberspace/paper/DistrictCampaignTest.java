package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;
import static dev.cyberspace.paper.DistrictCampaign.Site.*;
public final class DistrictCampaignTest{
 static int checks;static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-story"),file=dir.resolve("ledger");UUID a=UUID.randomUUID(),b=UUID.randomUUID(),c=UUID.randomUUID(),d=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);DistrictCampaign story=new DistrictCampaign(s,e);
  for(UUID p:List.of(a,b,c,d))check(s.transact(p,Map.of(),Map.of("intro",3),Map.of(),Map.of()));
  check(e.choose(a,RECOVERY)&&e.choose(b,LOGISTICS)&&e.choose(c,CHEMIST)&&e.choose(d,RECOVERY));
  check(story.report(a,MARKET)&&!story.report(a,WORKSHOP)&&!story.report(d,WORKSHOP)&&story.report(b,WORKSHOP)&&story.report(c,FILTER));
  check(story.stage()==DistrictCampaign.Stage.NETWORK&&!story.registerWork(a)&&story.guide(a,0).getFirst().available());
  // Use real settled operations instead of synthetic proof flags.
  new Canteen(s,e);UtilityService utility=new UtilityService(s,e);UrbanServices urban=new UrbanServices(s,e);
  check(e.recover(a,ResidentEconomy.Material.SCRAP,"story_a",1000,0,20)>0);
  check(e.recover(d,ResidentEconomy.Material.SCRAP,"story_d",1000,0,20)>0);
  check(s.transact(b,Map.of(),Map.of("clean_water",2),Map.of(),Map.of()));
  check(urban.settle(b,urban.quote(b,UrbanServices.Kind.WATER,6000,20),6000,20));
  check(s.transact(c,Map.of(),Map.of("chemistry_training",1,"clean_water",1,"rat_dung",1),Map.of(),Map.of()));
  check(utility.serum(c,20));
  check(story.guide(a,0).get(1).available()&&story.registerWork(a)&&!story.registerWork(d)&&story.registerWork(b)&&story.registerWork(c)&&story.stage()==DistrictCampaign.Stage.RELAY);
  check(s.transact(a,Map.of(),Map.of("scrap",2,"component",1),Map.of(),Map.of()));
  check(story.deposit(a)&&!story.deposit(a)&&!story.pickup(d,10000)&&story.pickup(b,10000));
  check(story.custody(b)>0&&story.custody(a)==0&&story.guide(b,10001).stream().anyMatch(o->o.available()&&o.destination()==DistrictWayfinding.Destination.TARO));
  int token=story.custody(b);check(!story.surrender(a,token)&&story.surrender(b,token)&&!story.surrender(b,token)&&story.pickup(b,10002));
  check(!story.surrender(b,token)&&!story.deliver(a,10003)&&!story.expire(13601)&&story.expire(13602)&&!story.deliver(b,13602)&&story.pickup(b,13602)&&story.deliver(b,13603));
  check(!story.calibrate(a)&&!story.calibrate(b)&&story.calibrate(c)&&s.global("filter_charges")==4&&story.stage()==DistrictCampaign.Stage.PACT);
  check(story.vote(a,DistrictCampaign.Route.CIVIC)&&!story.vote(d,DistrictCampaign.Route.COMMERCIAL)&&story.vote(b,DistrictCampaign.Route.COMMERCIAL)&&story.vote(c,DistrictCampaign.Route.CIVIC));
  check(story.stage()==DistrictCampaign.Stage.OPEN&&story.route()==DistrictCampaign.Route.CIVIC&&!story.permitted(a,DistrictCampaign.Zone.YARD));
  check(s.transact(a,Map.of(),Map.of("chatarreros_affinity",131),Map.of(),Map.of()));
  ResidentStore ss=new ResidentStore(file);DistrictCampaign restored=new DistrictCampaign(ss,new ResidentEconomy(ss));
  check(restored.permitted(a,DistrictCampaign.Zone.YARD)&&!restored.permitted(a,DistrictCampaign.Zone.DEEP)&&restored.stage()==DistrictCampaign.Stage.OPEN);
  check(DistrictCampaign.zone(114,65,93)==DistrictCampaign.Zone.YARD&&DistrictCampaign.zone(75,50,113)==DistrictCampaign.Zone.DEEP&&DistrictCampaign.zone(90,58,121)==null);
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_CAMPAIGN_PASS checks="+checks);
 }
}
