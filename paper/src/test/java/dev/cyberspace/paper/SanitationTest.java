package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
import static dev.cyberspace.paper.Sanitation.Kind.*;
public final class SanitationTest{
 static void check(boolean b){if(!b)throw new AssertionError("Cleanup");}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-cleanup"),file=dir.resolve("ledger");UUID a=UUID.randomUUID(),b=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Sanitation c=new Sanitation(s,e);
  for(UUID p:List.of(a,b))check(s.transact(p,Map.of(),Map.of("intro",3,"career",ResidentEconomy.Career.RECOVERY.ordinal()+1),Map.of(),Map.of()));
  int cash=e.treasury();check(c.publish(MARKET,1)&&!c.publish(MARKET,1)&&e.treasury()==cash-12);
  var job=c.job(MARKET);check(c.accept(a,job,7000)&&!c.accept(b,job,7000));
  check(c.collect(a,MARKET,7001,20)&&!c.collect(b,MARKET,7001,20)&&e.credits(a)==4);
  var claim=c.claim(a);check(c.release(a,claim)&&!c.release(a,claim)&&c.job(MARKET).left()==2&&!c.publish(MARKET,2));
  check(c.accept(b,c.job(MARKET),7002)&&c.collect(b,MARKET,7003,20)&&e.count(b,ResidentEconomy.Material.SCRAP,false)==1);
  s=new ResidentStore(file);e=new ResidentEconomy(s);c=new Sanitation(s,e);check(c.claim(b)!=null&&c.job(MARKET).left()==1);
  check(c.collect(b,MARKET,7004,20)&&!c.collect(b,MARKET,7005,20)&&e.credits(b)==8&&s.global(MARKET.key("escrow"))==0);
  check(c.claim(b)==null&&c.job(MARKET).claimed()==0&&!c.release(b,null)&&c.publish(MARKET,2)&&!c.publish(MARKET,2));
  // Legacy already-paid contracts can still hold a claim. Repair on monitor, not a second payout.
  check(c.accept(b,c.job(MARKET),7500));
  check(s.transact(b,Map.of(),Map.of(),Map.of(),Map.of(MARKET.key("left"),0,MARKET.key("escrow"),0)));
  c.monitor(7501,false,false,false);
  check(c.claim(b)==null&&c.job(MARKET).claimed()==0&&e.credits(b)==8);
  check(c.publish(INCIDENT,3)&&!c.accept(a,c.job(INCIDENT),8000));
  check(s.transact(a,Map.of(),Map.of("profession_xp",3000),Map.of(),Map.of())&&c.accept(a,c.job(INCIDENT),8000));
  check(!c.collect(a,INCIDENT,32000,20));c.monitor(32000,false,false,false);check(c.claim(a)==null&&c.job(INCIDENT).left()==4);
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_SANITATION_PASS");
 }
}
