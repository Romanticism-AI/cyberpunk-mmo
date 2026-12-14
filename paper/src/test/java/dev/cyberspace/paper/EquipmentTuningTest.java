package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
import static dev.cyberspace.core.CombatRules.Weapon.*;
import static dev.cyberspace.paper.EquipmentTuning.Module.*;
public final class EquipmentTuningTest{
 static int checks;static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-tuning"),file=dir.resolve("ledger");UUID p=UUID.randomUUID(),q=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);StreetEquipment g=new StreetEquipment(s,e);EquipmentTuning t=new EquipmentTuning(s,e,g);EquipmentExchange x=new EquipmentExchange(s,e,g);
  check(s.transact(p,Map.of(),Map.of("intro",3,"xp",50000,"profession_xp",9000,"weapon_sidearm",1,"scrap",50,"component",50,"component_t2_g1",5),Map.of(),Map.of())&&e.choose(p,ResidentEconomy.Career.MECHANIC));
  check(g.tier(p,SIDEARM)==1&&t.upgradeQuote(p,SIDEARM,1000)==null&&s.transact(p,Map.of(),Map.of("mastery_SIDEARM",2),Map.of(),Map.of()));
  check(t.moduleQuote(p,SIDEARM,RECOVERY,1000)==null);
  var up=t.upgradeQuote(p,SIDEARM,1000);check(up!=null&&t.upgrade(p,up,1000)&&!t.upgrade(p,up,1000)&&g.tier(p,SIDEARM)==2);
  var install=t.moduleQuote(p,SIDEARM,RECOVERY,1001);check(install!=null&&t.install(p,install,1001)&&!t.install(p,install,1001)&&g.module(p,SIDEARM)==RECOVERY&&t.moduleQuote(p,SIDEARM,REGULATOR,1002)==null);
  check(g.equip(p,SIDEARM,1002)&&s.transact(p,Map.of(),Map.of("sidearm_mag",2),Map.of(),Map.of()));
  var a=g.attack(p,true,8,1012);check(a!=null&&Math.abs(a.damage()-4.2)<.001&&a.effort()==93&&g.ready(p)==1032);
  check(g.unload(p,1032)&&g.equip(p,null,1042));
  check(s.transact(q,Map.of(),Map.of("intro",3,"credits",200),Map.of(),Map.of())&&x.quote(p,q,SIDEARM,100)==null);
  check(s.transact(q,Map.of(),Map.of("xp",50000),Map.of(),Map.of()));
  var offer=x.offer(p,q,SIDEARM,100,1050);check(offer!=null&&offer.quote().tier()==2&&x.accept(q,p,offer.token(),1051)&&!g.owns(p,SIDEARM)&&g.owns(q,SIDEARM)&&g.tier(q,SIDEARM)==2&&g.module(q,SIDEARM)==RECOVERY&&s.get(p,EquipmentTuning.tierKey(SIDEARM))==0&&s.get(p,EquipmentTuning.moduleKey(SIDEARM))==0);
  ResidentStore ss=new ResidentStore(file);StreetEquipment gg=new StreetEquipment(ss,new ResidentEconomy(ss));check(gg.tier(q,SIDEARM)==2&&gg.module(q,SIDEARM)==RECOVERY);
  check(EquipmentTuning.ram(COPROCESSOR)==2&&EquipmentTuning.charge(BUFFER,24)==30&&EquipmentTuning.interval(REGULATOR,16)==12);
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_TUNING_PASS checks="+checks);
 }
}
