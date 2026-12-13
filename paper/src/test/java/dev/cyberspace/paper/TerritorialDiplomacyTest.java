package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
import static dev.cyberspace.paper.Factions.Side.*;
import static dev.cyberspace.paper.DistrictCampaign.Zone.*;
public final class TerritorialDiplomacyTest{
 static int checks;static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-diplomacy"),file=dir.resolve("ledger");UUID p=UUID.randomUUID(),q=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Factions f=new Factions(s,e);DistrictCampaign c=new DistrictCampaign(s,e);
  check(s.transact(p,Map.of(),Map.of("intro",3,"xp",50000,"mara_merits",12,"chatarreros_affinity",83,"credits",100,"scrap",6,"component",3),Map.of(),Map.of("story_stage",4,"story_route",1)));
  check(!c.permitted(p,YARD)&&c.permitted(p,DEEP));
  var m=f.mediationQuote(p,CHATARREROS,0);check(m!=null&&!f.mediate(q,m,0)&&f.mediate(p,m,0)&&!f.mediate(p,m,0));
  check(f.score(p,CHATARREROS)==-12&&!c.permitted(p,YARD)&&e.credits(p)==88&&f.funds(CHATARREROS)==72&&s.get(p,"scrap")==4);
  check(f.mediate(p,f.mediationQuote(p,CHATARREROS,1),1)&&f.score(p,CHATARREROS)==-6&&c.permitted(p,YARD)&&f.mediationQuote(p,CHATARREROS,2)==null);
  check(s.transact(p,Map.of(),Map.of("militech_affinity",89),Map.of(),Map.of())&&!c.permitted(p,YARD)&&c.permitted(p,DEEP));
  check(s.transact(p,Map.of(),Map.of("chatarreros_affinity",131),Map.of(),Map.of())&&c.permitted(p,YARD));
  check(s.transact(p,Map.of(),Map.of("intervention_side",2),Map.of(),Map.of())&&!c.permitted(p,YARD)&&c.permitted(p,DEEP)&&f.mediationQuote(p,MILITECH,2)==null);
  check(s.transact(p,Map.of(),Map.of("intervention_side",0,"faction_member",QUIMIOBARONES.ordinal()+1),Map.of(),Map.of())&&f.mediationQuote(p,MILITECH,2)==null);
  check(s.transact(p,Map.of(),Map.of("faction_member",0),Map.of(),Map.of())&&f.mediate(p,f.mediationQuote(p,MILITECH,2),2)&&f.score(p,MILITECH)==-6&&s.get(p,"component")==0);
  ResidentStore ss=new ResidentStore(file);check(new DistrictCampaign(ss,new ResidentEconomy(ss)).permitted(p,YARD)&&ss.get(p,"credits")==64);
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_TERRITORIAL_DIPLOMACY_PASS checks="+checks);
 }
}
