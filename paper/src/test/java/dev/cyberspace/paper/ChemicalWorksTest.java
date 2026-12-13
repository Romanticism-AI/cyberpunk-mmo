package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
public final class ChemicalWorksTest {
 static int checks;static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-chemical"),file=dir.resolve("ledger");UUID p=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Factions f=new Factions(s,e);ChemicalWorks c=new ChemicalWorks(s,e);new Canteen(s,e);
  check(s.transact(p,Map.of(),Map.of("intro",3,"scrap",2,"component",1),Map.of(),Map.of())&&e.choose(p,ResidentEconomy.Career.CHEMIST));
  check(!c.reserve(p,6000,20)&&f.settle(p,f.quote(p,Factions.Deal.BOARD,6000),6000,20)&&f.settle(p,f.quote(p,Factions.Deal.CASING,6000),6000,20));
  check(c.trained(p)&&c.reserve(p,6000,20)&&!e.ordinaryAvailable(p,20)&&e.deliveryOffer(p,20)==0);
  var j=c.job(p);check(!c.finish(p,j,6119,20)&&c.finish(p,j,6120,20)&&!c.finish(p,j,6121,20));
  check(c.raw()==2&&c.stock()==1&&c.calibration()==1&&e.credits(p)==35&&e.remaining(p,20)==2&&f.score(p,Factions.Side.QUIMIOBARONES)==12);
  check(c.prepare(9000)&&c.raw()==0&&c.stock()==2&&c.calibration()==0&&!c.prepare(9120));
  check(c.night(0)&&!c.night(0)&&c.stock()==1&&c.raw()==4);
  check(c.reserve(p,30000,21)&&c.cancel(p,c.job(p))&&e.ordinaryAvailable(p,21));
  check(c.reserve(p,30000,21)&&c.finish(p,c.job(p),30120,21)&&c.calibration()==11&&s.global("chemical_boards")==0&&s.global("chemical_casings")==0);
  check(f.settle(p,f.quote(p,Factions.Deal.EFFORT,30120),30120,21)&&s.get(p,"effort_cell")==1);
  ResidentStore ss=new ResidentStore(file);check(new ChemicalWorks(ss,new ResidentEconomy(ss)).calibration()==11);
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_CHEMICAL_PASS checks="+checks);
 }
}
