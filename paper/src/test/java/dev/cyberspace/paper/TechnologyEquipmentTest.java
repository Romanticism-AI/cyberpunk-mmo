package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
import static dev.cyberspace.core.CombatRules.Weapon.*;
public final class TechnologyEquipmentTest{
 static int checks;static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-technology"),file=dir.resolve("ledger");UUID p=UUID.randomUUID(),doc=UUID.randomUUID(),target=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);StreetEquipment g=new StreetEquipment(s,e);Clinic c=new Clinic(s,e);
  check(s.transact(p,Map.of(),Map.of("intro",3,"xp",50000,"credits",1000,"scrap",64,"component",64,"scrap_t2_g1_retail",16,"component_t2_g1_retail",16,"component_t2_g2_retail",4),Map.of(),Map.of("clinic_cash",300)));
  check(!g.canOrder(p,TECH,6000)&&s.transact(p,Map.of(),Map.of("completed_jobs",6),Map.of(),Map.of()));
  check(g.commission(p,TECH,6000)&&g.complete(p,g.order(p),6180)&&g.owns(p,TECH));
  check(g.fabricateAmmo(p,true)&&g.equip(p,TECH,6180)&&g.startReload(p,6190)&&g.finishReload(p,6230)&&g.magazine(p)==4);
  check(g.attack(p,true,4,6230)==null&&g.charge(p,6230)&&g.attack(p,true,4,6253)==null);
  var shot=g.attack(p,true,4,6254);check(shot!=null&&shot.damage()==8&&shot.magazine()==2&&g.chargeReady(p)==0);
  check(g.commission(p,SMART,6300)&&g.complete(p,g.order(p),6480)&&g.fabricateAmmo(p,true)&&g.equip(p,SMART,6480)&&g.startReload(p,6490)&&g.finishReload(p,6522));
  check(g.magazine(p)==4&&g.attack(p,true,4,6522,true)==null);
  check(s.transact(doc,Map.of(),Map.of("intro",3,"xp",50000,"profession_xp",3000,"clinical_training",3,"scrap",2,"scrap_t2_g1",2,"component_t2_g1",2),Map.of(),Map.of())&&e.choose(doc,ResidentEconomy.Career.RIPPERDOC));
  check(c.supply(doc,"hands_civil",0,20)&&c.supply(doc,"os_deck",0,20)&&e.credits(doc)==128&&s.global("clinic_cash")==172&&e.professionalXp(doc)==3114);
  check(!c.operate(p,c.quote(p,"hands_civil",false,6600),6600)&&!c.operate(p,c.quote(p,"os_deck",false,6600),6600));
  var hands=c.consent(p,doc,"hands_civil",6600);check(hands!=null&&c.treat(doc,p,hands.token(),6600,20));
  var deck=c.consent(p,doc,"os_deck",6600);check(deck!=null&&c.treat(doc,p,deck.token(),6600,20)&&!g.smartHardware(p));
  ResidentTalents talents=new ResidentTalents(s,e);check(talents.raise(p,ResidentTalents.Attribute.INTELLIGENCE)==ResidentTalents.Result.OK&&talents.unlock(p,ResidentTalents.Talent.SIGNAL_READER)==ResidentTalents.Result.OK&&talents.unlock(p,ResidentTalents.Talent.SMART_LINK)==ResidentTalents.Result.OK&&g.smartHardware(p));
  var lock=NeuralLock.observe(null,target,6600);check(!lock.ready(target,6600));lock=NeuralLock.observe(lock,target,6610);lock=NeuralLock.observe(lock,target,6620);check(lock.ready(target,6620)&&!lock.ready(UUID.randomUUID(),6620)&&!lock.ready(target,6631));
  check(g.attack(p,true,4,6620)==null&&g.attack(p,true,4,6620,true)!=null&&g.ram(p,6620)==3&&g.magazine(p)==3);
  check(g.equip(p,TECH,6642)&&g.magazine(p)==2&&g.equip(p,SMART,6652)&&g.magazine(p)==3);
  ResidentStore ss=new ResidentStore(file);StreetEquipment gg=new StreetEquipment(ss,new ResidentEconomy(ss));check(gg.smartHardware(p)&&gg.magazine(p)==3&&gg.ram(p,6720)==3&&gg.ram(p,6820)==4);
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_TECHNOLOGY_PASS checks="+checks);
 }
}
