package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
import static dev.cyberspace.paper.Factions.Side.*;
import static dev.cyberspace.paper.Factions.Deal.*;
public final class FactionsTest{
 static int checks;static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
 public static void main(String[] a)throws Exception{
  Path dir=Files.createTempDirectory("nd-factions"),file=dir.resolve("ledger");UUID p=UUID.randomUUID(),b=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Factions f=new Factions(s,e);
  check(s.transact(p,Map.of(),Map.of("intro",3,"xp",10000,"scrap",12,"component",1),Map.of(),Map.of()));
  check(e.choose(p,ResidentEconomy.Career.CHEMIST));
  check(f.quote(p,SCRAP_LOT,6000)==null);
  var q=f.quote(p,SCRAP_LOT,12000);check(q!=null&&!f.settle(b,q,12000,20)&&f.settle(p,q,12000,20)&&!f.settle(p,q,12000,20));
  check(f.score(p,CHATARREROS)==6&&f.funds(CHATARREROS)==39&&f.stock(SCRAP)==3&&e.credits(p)==21);
  check(f.processSalvage(12000)&&!f.processSalvage(12001)&&f.stock(ELECTRONICS)==1);
  check(f.settle(p,f.quote(p,SCRAP_LOT,12100),12100,20)&&f.score(p,CHATARREROS)==12);
  check(f.settle(p,f.quote(p,ELECTRONICS,12100),12100,20)&&e.count(p,ResidentEconomy.Material.COMPONENT,true)==1);
  check(f.settle(p,f.quote(p,BOARD,6000),6000,20)&&f.score(p,QUIMIOBARONES)==6);
  check(f.settle(p,f.quote(p,CASING,6000),6000,20)&&f.score(p,QUIMIOBARONES)==12);
  check(!f.canJoin(p,CHATARREROS,12000));
  check(s.transact(p,Map.of(),Map.of("chatarreros_affinity",161,"quimiobarones_affinity",161),Map.of(),Map.of()));
  check(f.join(p,CHATARREROS,12000)&&!f.join(p,QUIMIOBARONES,12000)&&f.standing(p,CHATARREROS).equals("Miembro"));
  check(f.leave(p,CHATARREROS,12000)&&!f.join(p,QUIMIOBARONES,47999)&&f.join(p,QUIMIOBARONES,48000));
  ResidentStore ss=new ResidentStore(file);Factions ff=new Factions(ss,new ResidentEconomy(ss));check(ff.member(p)==QUIMIOBARONES&&ff.score(b,CHATARREROS)==0);
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_FACTIONS_PASS checks="+checks);
 }
}
