package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
import static dev.cyberspace.paper.AdvancedRecovery.Deposit.*;
import static dev.cyberspace.paper.AdvancedMarket.Action.*;
public final class AdvancedMarketTest{
 static int checks;static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-advanced-market"),file=dir.resolve("ledger");UUID p=UUID.randomUUID(),q=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);AdvancedMarket m=new AdvancedMarket(s,e);UtilityService u=new UtilityService(s,e);
  check(s.transact(p,Map.of(),Map.of("intro",3,"scrap_t2_g2",2,"substrate_t3_g3",1,"xp",50000,"credits",100),Map.of(),Map.of())&&e.choose(p,ResidentEconomy.Career.TRADER));
  check(s.transact(q,Map.of(),Map.of("intro",3,"credits",100),Map.of(),Map.of()));
  var quote=m.quote(p,CH2,2,SELL);check(quote!=null&&quote.unitPrice()==26&&!m.settle(q,quote,20)&&m.settle(p,quote,20)&&!m.settle(p,quote,20));
  int xp=e.professionalXp(p);check(xp>0&&m.stock(CH2,2)==1&&e.credits(p)==126);
  check(m.settle(p,m.quote(p,CH2,2,BUY),20)&&s.get(p,"scrap_t2_g2")==1&&s.get(p,"scrap_t2_g2_retail")==1);
  check(m.settle(p,m.quote(p,CH2,2,RESELL),20)&&e.professionalXp(p)==xp&&e.credits(p)==119);
  check(m.settle(p,m.quote(p,CH2,2,SELL),20)&&m.stock(CH2,2)==2);
  int cash=e.treasury();check(m.export(0)&&!m.export(0)&&m.stock(CH2,2)==1&&e.treasury()==cash+29);
  check(s.transact(p,Map.of(),Map.of(),Map.of(),Map.of("utility_cash",64,"filter_demand",12,"story_stage",2))&&u.mediaQuote(p,3,false)==null);
  check(s.transact(p,Map.of(),Map.of(),Map.of(),Map.of("story_stage",3)));
  var media=u.mediaQuote(p,3,false);check(media!=null&&u.supplyMedia(p,media,20)&&!u.supplyMedia(p,media,20)&&s.global("filter_charges")==24&&s.global("utility_cash")==8&&s.get(p,"substrate_t3_g3")==0);
  check(Housing.resources().size()>48&&Housing.resources().contains("component_t3_g3_retail"));
  ResidentStore ss=new ResidentStore(file);check(new AdvancedMarket(ss,new ResidentEconomy(ss)).stock(CH2,2)==1&&ss.global("filter_charges")==24);
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_ADVANCED_MARKET_PASS checks="+checks);
 }
}
