package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
import static dev.cyberspace.paper.PriorityContracts.Kind.*;
public final class PriorityContractsTest{
 static int checks;static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-priority"),file=dir.resolve("ledger");UUID p=UUID.randomUUID(),q=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);new Canteen(s,e);PriorityContracts m=new PriorityContracts(s,e);DistrictCampaign story=new DistrictCampaign(s,e);UrbanServices urban=new UrbanServices(s,e);
  check(s.transact(p,Map.of(),Map.of("intro",3,"clean_water",8,"scrap",3,"component",1,"rat_body",4,"ordinary",3,"quota_day",20,"xp",50000),Map.of(),Map.of("drinking",2,"workshop_scrap",2,"rations",4,"protein",2)));
  check(e.choose(p,ResidentEconomy.Career.LOGISTICS)&&s.transact(q,Map.of(),Map.of("intro",3,"clean_water",2),Map.of(),Map.of()));
  m.monitor(1000);
  check(m.quote(p,WATER,6999,20)==null&&m.remaining(p,20)==1);
  var offer=m.quote(p,WATER,7000,20);check(offer!=null&&m.reserve(p,offer,7000,20)&&!m.reserve(q,offer,7000,20)&&urban.quote(q,UrbanServices.Kind.WATER,7000,20)==null);
  var order=m.order(p);check(order!=null&&!m.settle(q,order,WATER,7001,20)&&!m.settle(p,order,INDUSTRY,7001,20));
  check(m.settle(p,order,WATER,7001,20)&&!m.settle(p,order,WATER,7001,20)&&s.global("drinking")==6&&e.credits(p)==28&&e.remaining(p,20)==0&&m.remaining(p,20)==0&&m.merits(p)==1);
  check(m.quote(p,INDUSTRY,7001,20)==null&&m.quote(p,INDUSTRY,7001,19)==null);
  var industry=m.quote(p,INDUSTRY,7001,21);check(industry!=null&&m.reserve(p,industry,7001,21));
  var pending=m.order(p);m.monitor(pending.deadline());check(m.order(p)==null&&m.remaining(p,21)==1&&s.get(p,"scrap")==3);
  check(m.reserve(p,m.quote(p,INDUSTRY,31001,21),31001,21)&&m.settle(p,m.order(p),INDUSTRY,31002,21)&&e.workshopStock()==5&&m.merits(p)==2);
  check(!story.permitted(p,DistrictCampaign.Zone.YARD)&&s.transact(p,Map.of(),Map.of("mara_merits",12),Map.of(),Map.of("story_stage",4,"story_route",1))&&story.permitted(p,DistrictCampaign.Zone.YARD)&&story.permitted(p,DistrictCampaign.Zone.DEEP));
  ResidentStore ss=new ResidentStore(file);PriorityContracts mm=new PriorityContracts(ss,new ResidentEconomy(ss));check(mm.merits(p)==12&&mm.remaining(p,21)==0&&mm.remaining(p,22)==1);
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_PRIORITY_PASS checks="+checks);
 }
}
