package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
import static dev.cyberspace.paper.TraumaService.Deal.*;
public final class TraumaServiceTest{
 static int checks;static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-trauma"),file=dir.resolve("ledger");UUID p=UUID.randomUUID(),q=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);TraumaService t=new TraumaService(s,e);
  check(s.transact(p,Map.of(),Map.of("intro",3,"credits",100,"needs_init",1,"hunger",7,"thirst",3,"implant_ready",10000),Map.of(),Map.of()));
  var plan=t.quote(p,PLAN,0,false);check(plan!=null&&t.settle(p,plan,0,false)&&!t.settle(p,plan,0,false)&&t.covered(p,2)&&!t.covered(p,3)&&e.credits(p)==70);
  check(t.death(p,1000)&&!t.death(p,1001)&&t.pending(p)==1&&t.arrivalHealth(p)==12&&t.kits()==3&&e.credits(p)==70&&!t.covered(p,0)&&t.debt(p)==0);
  ResidentStore ss=new ResidentStore(file);ResidentEconomy ee=new ResidentEconomy(ss);TraumaService tt=new TraumaService(ss,ee);
  check(tt.pending(p)==1&&ss.get(p,"hunger")==7&&ss.get(p,"thirst")==3&&ss.get(p,"implant_ready")==10000);
  check(!tt.arrive(p,2,1010)&&tt.arrive(p,1,1010)&&!tt.arrive(p,1,1011)&&tt.grace(p,1109)&&!tt.grace(p,1110));
  check(tt.injured(p,1599)&&!tt.injured(p,1600)&&tt.death(p,1700)&&tt.arrivalHealth(p)==8&&ee.credits(p)==52&&tt.arrive(p,2,1710));
  var care=tt.quote(p,CARE,1720,true);check(care!=null&&!tt.settle(q,care,1720,true)&&tt.settle(p,care,1720,true)&&!tt.injured(p,1720)&&tt.kits()==2&&ee.credits(p)==40);
  check(ss.transact(q,Map.of(),Map.of("intro",3,"credits",5),Map.of(),Map.of())&&tt.death(q,2000)&&tt.debt(q)==13&&ee.credits(q)==0&&tt.arrive(q,1,2010));
  check(tt.death(q,3000)&&tt.arrive(q,2,3010)&&tt.debt(q)==31&&tt.death(q,4000)&&tt.debt(q)==36&&tt.arrive(q,3,4010));
  check(ss.transact(q,Map.of(),Map.of("credits",12),Map.of(),Map.of())&&tt.quote(q,PLAN,4020,false)==null&&tt.settle(q,tt.quote(q,DEBT,4020,false),4020,false)&&tt.debt(q)==24);
  int funds=tt.cash();check(tt.restock(0)&&!tt.restock(0)&&tt.kits()==4&&tt.cash()==funds-12);
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_TRAUMA_PASS checks="+checks);
 }
}
