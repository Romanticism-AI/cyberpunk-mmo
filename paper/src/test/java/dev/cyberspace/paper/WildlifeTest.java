package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
import static dev.cyberspace.paper.Wildlife.Species.*;
public final class WildlifeTest {
 static int checks;static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-wild"),file=dir.resolve("ledger");UUID p=UUID.randomUUID(),q=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);DistrictCampaign c=new DistrictCampaign(s,e);AdvancedRecovery a=new AdvancedRecovery(s,e,c);Wildlife w=new Wildlife(s,e,a,c);
  check(w.admit(BAT,0,1000,0)&&!w.admit(BAT,1,1199,0)&&w.admit(BAT,1,1200,0));
  int gen=w.animal(BAT,0).generation();check(w.strike(p,BAT,0,gen,2,1200,100,20)==4&&w.animal(BAT,0).health()==4);
  check(w.admit(BAT,0,1400,0)&&w.animal(BAT,0).generation()==gen&&w.animal(BAT,0).health()==4);
  check(w.produceGuano(0,gen,2800,100,0)&&!w.produceGuano(1,w.animal(BAT,1).generation(),3000,100,0));
  var guano=w.guano(0);check(w.collect(q,BAT,0,guano,true,false,2801,20)&&!w.collect(q,BAT,0,guano,true,false,2801,20)&&s.get(q,"guano_dirty")==1);
  check(w.strike(p,BAT,0,gen,4,3000,100,20)==0&&w.strike(p,BAT,0,gen,4,3001,100,20)==-1);
  var corpse=w.corpse(BAT,0);check(!w.collect(q,BAT,0,corpse,false,false,3399,20)&&w.collect(p,BAT,0,corpse,false,false,3399,20)&&s.get(p,"bat_body")==1);
  check(!w.admit(BAT,0,3799,0)&&w.admit(BAT,0,3800,0)&&w.animal(BAT,0).generation()==gen+1);
  check(!w.permitted(p,MUTANT)&&w.admit(MUTANT,0,3800,0)&&w.strike(p,MUTANT,0,1,56,3800,100,20)==-1);
  check(s.transact(p,Map.of(),Map.of("quimiobarones_affinity",131),Map.of(),Map.of("story_stage",4,"story_route",1,"deposit_sub3",0)));
  check(w.permitted(p,MUTANT)&&w.condensed(3800,2)&&a.stock(AdvancedRecovery.Deposit.SUB3)==1&&!w.condensed(3801,2)&&s.global("mutant_organic")==3);
  ResidentStore ss=new ResidentStore(file);ResidentEconomy ee=new ResidentEconomy(ss);DistrictCampaign cc=new DistrictCampaign(ss,ee);Wildlife ww=new Wildlife(ss,ee,new AdvancedRecovery(ss,ee,cc),cc);
  check(ww.animal(BAT,0).generation()==gen+1&&ww.animal(BAT,0).health()==6&&ww.corpse(BAT,0)==null);
  // A late last hit cannot steal corpse priority. Earlier damage survives restart.
  int g=ww.animal(BAT,0).generation(),xp=ee.xp(p),qx=ee.xp(q);
  check(ww.strike(p,BAT,0,g,4,4000,100,20)==2);
  ss=new ResidentStore(file);ee=new ResidentEconomy(ss);cc=new DistrictCampaign(ss,ee);ww=new Wildlife(ss,ee,new AdvancedRecovery(ss,ee,cc),cc);
  check(ww.strike(q,BAT,0,g,999,4020,100,20)==0&&ww.strike(q,BAT,0,g,999,4021,100,20)==-1);
  check(ee.xp(p)==xp+2&&ee.xp(q)==qx+1);
  check(FieldGuide.count(ss,p,FieldGuide.Entry.BAT)==2&&FieldGuide.count(ss,q,FieldGuide.Entry.BAT)==1);
  var split=ww.corpse(BAT,0);check(!ww.collect(q,BAT,0,split,false,false,4021,20)&&ww.collect(p,BAT,0,split,false,false,4021,20));
  check(ww.admit(BAT,0,4820,0)&&ww.strike(q,BAT,0,g+1,6,4820,100,21)==0);
  check(ww.collect(q,BAT,0,ww.corpse(BAT,0),false,false,4821,21));
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_WILDLIFE_PASS checks="+checks);
 }
}
