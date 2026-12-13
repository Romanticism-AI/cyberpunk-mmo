package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
import static dev.cyberspace.paper.Wildlife.Species.*;
public final class WildlifeTest {
 static int checks;static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-wild"),file=dir.resolve("ledger");UUID p=UUID.randomUUID(),q=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);DistrictCampaign c=new DistrictCampaign(s,e);AdvancedRecovery a=new AdvancedRecovery(s,e,c);Wildlife w=new Wildlife(s,e,a,c);
  check(w.admit(BAT,0,1000,0)&&!w.admit(BAT,1,1199,0)&&w.admit(BAT,1,1200,0));
  int gen=w.animal(BAT,0).generation();check(w.strike(p,BAT,0,gen,2,1200,100)==4&&w.animal(BAT,0).health()==4);
  check(w.admit(BAT,0,1400,0)&&w.animal(BAT,0).generation()==gen&&w.animal(BAT,0).health()==4);
  check(w.produceGuano(0,gen,2800,100,0)&&!w.produceGuano(1,w.animal(BAT,1).generation(),3000,100,0));
  var guano=w.guano(0);check(w.collect(q,BAT,0,guano,true,false,2801,20)&&!w.collect(q,BAT,0,guano,true,false,2801,20)&&s.get(q,"guano_dirty")==1);
  check(w.strike(p,BAT,0,gen,4,3000,100)==0&&w.strike(p,BAT,0,gen,4,3001,100)==-1);
  var corpse=w.corpse(BAT,0);check(!w.collect(q,BAT,0,corpse,false,false,3399,20)&&w.collect(p,BAT,0,corpse,false,false,3399,20)&&s.get(p,"bat_body")==1);
  check(!w.admit(BAT,0,3799,0)&&w.admit(BAT,0,3800,0)&&w.animal(BAT,0).generation()==gen+1);
  check(!w.permitted(p,MUTANT)&&w.admit(MUTANT,0,3800,0)&&w.strike(p,MUTANT,0,1,56,3800,100)==-1);
  check(s.transact(p,Map.of(),Map.of("quimiobarones_affinity",131),Map.of(),Map.of("story_stage",4,"story_route",1,"deposit_sub3",0)));
  check(w.permitted(p,MUTANT)&&w.condensed(3800,2)&&a.stock(AdvancedRecovery.Deposit.SUB3)==1&&!w.condensed(3801,2)&&s.global("mutant_organic")==3);
  ResidentStore ss=new ResidentStore(file);ResidentEconomy ee=new ResidentEconomy(ss);DistrictCampaign cc=new DistrictCampaign(ss,ee);Wildlife ww=new Wildlife(ss,ee,new AdvancedRecovery(ss,ee,cc),cc);
  check(ww.animal(BAT,0).generation()==gen+1&&ww.animal(BAT,0).health()==6&&ww.corpse(BAT,0)==null);
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_WILDLIFE_PASS checks="+checks);
 }
}
