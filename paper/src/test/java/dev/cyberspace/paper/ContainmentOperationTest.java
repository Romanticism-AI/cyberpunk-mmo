package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;
import static dev.cyberspace.paper.Wildlife.Species.MUTANT;
public final class ContainmentOperationTest{
 static void check(boolean b){if(!b)throw new AssertionError("Blackwater containment");}
 static int cell(int x,int z){return 1+(x-70)*256+(z-110)*16+2;}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-blackwater"),file=dir.resolve("ledger");UUID a=UUID.randomUUID(),b=UUID.randomUUID(),c=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);DistrictCampaign story=new DistrictCampaign(s,e);AdvancedRecovery advanced=new AdvancedRecovery(s,e,story);Wildlife wild=new Wildlife(s,e,advanced,story);ContainmentOperation op=new ContainmentOperation(s,e,story);
  for(UUID p:List.of(a,b,c))check(s.transact(p,Map.of(),Map.of("intro",3,"career",(p.equals(c)?CHEMIST:RECOVERY).ordinal()+1,"profession_xp",3000,"chemistry_training",3,"serum_t2",1,"chemical_affinity",131),Map.of(),Map.of("story_stage",4,"chemical_cash",100)));
  // Use the canonical faction key rather than assuming its spelling.
  for(UUID p:List.of(a,b,c))check(s.transact(p,Map.of(),Map.of(Factions.scoreKey(Factions.Side.QUIMIOBARONES),131),Map.of(),Map.of()));
  var state=op.state();check(op.start(a,state,6000)&&!op.start(b,state,6000));check(s.global("bw_escrow")==42&&s.global("chemical_cash")==58);
  int[] slots={0,1,4,5};int[] xs={76,79,96,118};
  for(int i=0;i<slots.length;i++){
    int tick=6200+i*200,slot=slots[i],at=cell(xs[i],116);UUID hunter=i<3?a:b;
    check(wild.admit(MUTANT,slot,tick,0));int gen=wild.animal(MUTANT,slot).generation();
    check(wild.strike(hunter,MUTANT,slot,gen,100,tick,at,20)==0&&wild.strike(hunter,MUTANT,slot,gen,100,tick,at,20)==-1);
    if(i==2)check(!op.finish(c,op.state(),tick,20));
  }
  check(ContainmentOperation.west(op.state().mask())==2&&ContainmentOperation.east(op.state().mask())==2&&op.contributors(op.state())==2);
  s=new ResidentStore(file);e=new ResidentEconomy(s);story=new DistrictCampaign(s,e);advanced=new AdvancedRecovery(s,e,story);wild=new Wildlife(s,e,advanced,story);op=new ContainmentOperation(s,e,story);
  var ready=op.state();var boss=new BlackwaterBoss(s,op);
  check(!op.finish(c,ready,7000,20)&&boss.activate(a,ready,7000)&&!boss.activate(a,ready,7000));
  check(boss.hit(a,ready.serial(),999,7010,false,dev.cyberspace.core.CombatRules.Family.SIDEARM)==-1&&boss.hit(a,ready.serial(),999,7010,true,dev.cyberspace.core.CombatRules.Family.SIDEARM)==160);
  var first=boss.state();check(BlackwaterBoss.shield(first)&&boss.hit(a,ready.serial(),99,7020,true,dev.cyberspace.core.CombatRules.Family.SIDEARM)==-1);
  check(boss.valve(a,BlackwaterBoss.Valve.NORTH,first,7020)&&!boss.valve(a,BlackwaterBoss.Valve.SOUTH,boss.state(),7030));
  check(!boss.valve(b,BlackwaterBoss.Valve.NORTH,boss.state(),7030)&&boss.valve(b,BlackwaterBoss.Valve.SOUTH,boss.state(),7030));
  check(boss.hit(b,ready.serial(),999,7040,true,dev.cyberspace.core.CombatRules.Family.SIDEARM)==80);
  check(boss.valve(a,BlackwaterBoss.Valve.SOUTH,boss.state(),7050));
  check(boss.valve(b,BlackwaterBoss.Valve.NORTH,boss.state(),7300)); // expired: begins a new window
  check(BlackwaterBoss.shield(boss.state())&&!boss.valve(b,BlackwaterBoss.Valve.SOUTH,boss.state(),7310));
  s=new ResidentStore(file);e=new ResidentEconomy(s);story=new DistrictCampaign(s,e);op=new ContainmentOperation(s,e,story);boss=new BlackwaterBoss(s,op);
  check(boss.state().hp()==80&&boss.valve(a,BlackwaterBoss.Valve.SOUTH,boss.state(),7310)&&boss.hit(a,ready.serial(),999,7320,true,dev.cyberspace.core.CombatRules.Family.SIDEARM)==0);
  check(BlackwaterBoss.defeated(s,ready.serial())&&!op.finish(a,ready,7330,20)&&op.finish(c,ready,7330,20)&&!op.finish(c,ready,7330,20));
  check(e.credits(c)==18&&s.get(c,"serum_t2")==0&&s.get(c,"bottle")==1&&s.global("chemical_cash")==58&&e.remaining(c,20)==2);
  check(e.credits(a)==15&&e.credits(b)==9&&s.global("bw_escrow")==0&&s.get(a,"bw_last_reward")==15&&s.get(b,"bw_last_reward")==9);
  check(e.xp(a)==120&&e.xp(b)==96&&s.get(a,"mastery_SIDEARM")==1&&s.get(b,"mastery_SIDEARM")==1&&s.get(a,"bw_mastery_day")==21);
  check(FieldGuide.count(s,a,FieldGuide.Entry.BITE)==2&&FieldGuide.count(s,a,FieldGuide.Entry.SPORE)==1&&FieldGuide.count(s,b,FieldGuide.Entry.SPORE)==1);
  check(FieldGuide.count(s,a,FieldGuide.Entry.CORE)==1&&FieldGuide.count(s,b,FieldGuide.Entry.CORE)==1&&FieldGuide.count(s,c,FieldGuide.Entry.CORE)==1);
  check(s.get(a,"mara_merits")==1&&s.get(b,"mara_merits")==1&&ContainmentOperation.suppressed(s,0,10000)&&!ContainmentOperation.suppressed(s,2,10000));
  check(!op.start(a,op.state(),9000)&&op.start(a,op.state(),30000));
  check(s.global("chemical_cash")==16&&s.global("bw_escrow")==42);
  op.expire(78000);check(op.state().due()==0&&op.state().mask()==0&&s.global("chemical_cash")==58&&s.global("bw_escrow")==0);
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_BLACKWATER_PASS");
 }
}
