package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
import static dev.cyberspace.paper.ResidentTalents.Attribute.*;
import static dev.cyberspace.paper.ResidentTalents.Talent.*;
import static dev.cyberspace.paper.ResidentTalents.Result.*;
public final class ResidentTalentsTest{
 static int checks;static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-talents"),file=dir.resolve("ledger");UUID p=UUID.randomUUID(),q=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);ResidentTalents t=new ResidentTalents(s,e);StreetEquipment g=new StreetEquipment(s,e);
  check(t.raise(p,BODY)==INACTIVE&&s.transact(p,Map.of(),Map.of("intro",3),Map.of(),Map.of()));
  check(t.attributePoints(p)==7&&t.perkPoints(p)==1&&t.unlock(p,BRUTE_FORCE)==ATTRIBUTE);
  check(t.raise(p,BODY)==OK&&t.unlock(p,HEAVY_FRAME)==PREREQUISITE&&t.unlock(p,BRUTE_FORCE)==OK&&t.unlock(p,BRUTE_FORCE)==OWNED&&t.unlock(p,HEAVY_FRAME)==NO_POINTS);
  check(g.attack(p,false,2,1000).damage()==2&&g.attack(q,false,2,1000).damage()==1);
  check(s.transact(p,Map.of(),Map.of("xp",50000),Map.of(),Map.of()));
  for(int i=3;i<15;i++)check(t.raise(p,TECHNICAL)==OK);
  check(t.unlock(p,ELECTRONICS_SPECIALIST)==PREREQUISITE&&t.unlock(p,SALVAGE_PRO)==OK&&t.unlock(p,ELECTRONICS_SPECIALIST)==OK&&t.unlock(p,BENCH_CALIBRATION)==OK);
  check(t.extraction(p,40,true)==32&&t.extraction(p,22,true)==20&&t.fabrication(p,80)==64);
  check(t.unlock(p,PULSE_ENGINEER)==OK&&t.unlock(p,CELL_EFFICIENCY)==OK&&t.unlock(p,BOLT_CONTROL)==OK);
  check(t.raise(p,INTELLIGENCE)==OK&&t.unlock(p,SMART_LINK)==PREREQUISITE&&t.unlock(p,SIGNAL_READER)==OK&&t.unlock(p,SMART_LINK)==OK&&t.unlock(p,BUFFER)==OK);
  check(t.ramMax(p)==6&&g.ram(p,2000)==0&&!g.signal(p,2000));
  int deck=dev.cyberspace.cyberware.Cyberware.CATALOG.indexOf(dev.cyberspace.cyberware.Cyberware.find("os_deck").orElseThrow())+1;
  check(s.transact(p,Map.of(),Map.of("implant_OS",deck),Map.of(),Map.of())&&g.ram(p,2000)==6&&g.signal(p,2000)&&g.ram(p,2000)==4&&!g.signal(p,2200)&&g.ram(p,2200)==5);
  ResidentStore ss=new ResidentStore(file);ResidentEconomy ee=new ResidentEconomy(ss);ResidentTalents tt=new ResidentTalents(ss,ee);
  check(tt.attribute(p,TECHNICAL)==15&&tt.has(p,BOLT_CONTROL)&&tt.has(p,SMART_LINK)&&!tt.has(q,BRUTE_FORCE)&&new StreetEquipment(ss,ee).ram(p,2200)==5);
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_TALENTS_PASS checks="+checks);
 }
}
