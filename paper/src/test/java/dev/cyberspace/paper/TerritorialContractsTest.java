package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
import static dev.cyberspace.paper.TerritorialContracts.Sponsor.*;
import static dev.cyberspace.core.CombatRules.Family.*;
public final class TerritorialContractsTest{
 static int checks;static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-intervention"),file=dir.resolve("ledger");UUID p=UUID.randomUUID(),q=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Factions f=new Factions(s,e);DistrictCampaign c=new DistrictCampaign(s,e);TerritorialContracts t=new TerritorialContracts(s,e,f,c);
  check(s.transact(p,Map.of(),Map.of("intro",3,"xp",5000,"chatarreros_affinity",113,"quimiobarones_affinity",113),Map.of(),Map.of("salvage_el",2,"chemical_cells",3)));
  check(!t.publish(12000)&&s.transact(q,Map.of(),Map.of("intro",3,"xp",5000,"chatarreros_affinity",113),Map.of(),Map.of("story_stage",4,"story_route",1)));
  check(t.publish(12000)&&!t.publish(12001)&&t.incident().sponsor()==SALVAGE);
  var offer=t.quote(p,12000,20);check(offer!=null&&t.accept(p,offer,12000,20)&&!t.accept(q,offer,12000,20)&&s.global("salvage_cash")==42&&s.global("salvage_el")==1&&s.global("incident_goods")==1);
  check(!t.mayFight(p,12099)&&t.mayFight(p,12100)&&t.strike(q,offer.serial(),8,BLUNT,12100,20)==null);
  check(t.strike(p,offer.serial(),16,BLUNT,12100,20).health()==32);
  ResidentStore ss=new ResidentStore(file);ResidentEconomy ee=new ResidentEconomy(ss);Factions ff=new Factions(ss,ee);TerritorialContracts tt=new TerritorialContracts(ss,ee,ff,new DistrictCampaign(ss,ee));
  check(tt.incident().health()==32&&tt.active(p,12110)&&tt.strike(p,offer.serial()+1,32,BLUNT,12110,20)==null);
  check(tt.strike(p,offer.serial(),32,BLUNT,12120,20).won()&&tt.incident()==null&&tt.contract(p)==null&&ee.credits(p)==18&&ss.global("salvage_cash")==66&&ss.global("salvage_el")==1&&ss.global("incident_goods")==0&&tt.wins(p)==1&&tt.mastery(p,BLUNT)==1);
  check(ss.get(p,"priority_used_day")==21&&ss.get(p,"mara_merits")==1&&tt.combatStanding(p,SALVAGE)==2&&tt.combatStanding(p,CHEMICAL)==-3&&ff.score(p,Factions.Side.QUIMIOBARONES)==9);
  check(!tt.publish(13000)&&tt.publish(36000)&&tt.incident().sponsor()==CHEMICAL);
  check(tt.quote(p,36000,21)==null&&ss.transact(p,Map.of(),Map.of("quimiobarones_affinity",113),Map.of(),Map.of()));
  check(tt.accept(p,tt.quote(p,36000,21),36000,21)&&ss.global("chemical_cash")==222&&ss.global("chemical_cells")==1&&ss.global("incident_goods")==2);
  tt.monitor(48000);check(tt.contract(p)==null&&tt.incident()==null&&ss.global("chemical_cash")==240&&ss.global("chemical_cells")==3&&ss.global("incident_goods")==0&&ss.get(p,"priority_used_day")==21);
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_TERRITORIAL_PASS checks="+checks);
 }
}
