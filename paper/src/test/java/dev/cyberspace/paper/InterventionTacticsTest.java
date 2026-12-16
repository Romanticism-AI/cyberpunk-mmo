package dev.cyberspace.paper;
import static dev.cyberspace.paper.InterventionTactics.Phase.*;
import static dev.cyberspace.paper.InterventionTactics.Profile.*;
public final class InterventionTacticsTest{
 static void check(boolean b){if(!b)throw new AssertionError("Tactical encounter");}
 public static void main(String[] args){
  var melee=new InterventionTactics(ENFORCER);
  check(melee.tick(100,true,true,4).move());
  check(melee.tick(110,true,true,2).phase()==WARNING&&!melee.tick(120,true,true,2).strike());
  check(!melee.tick(130,true,false,2).strike()&&!melee.tick(140,true,true,4).strike()&&melee.tick(150,true,true,2).phase()==RECOVER);
  check(melee.tick(170,true,true,2).phase()==RECOVER&&melee.tick(180,true,true,2).phase()==WARNING);
  check(!melee.tick(200,true,true,2).strike()&&melee.tick(210,true,true,2).strike());
  var pulse=new InterventionTactics(PULSE);
  int strikes=0,reloads=0,misses=0;
  for(int tick=100;tick<1200;tick+=10){var frame=pulse.tick(tick,true,tick%300<250,6);if(frame.strike())strikes++;if(frame.phase()==RELOAD)reloads++;if(frame.phase()==WARNING&&tick%300>=250)misses++;}
  check(strikes>=3&&reloads>0&&pulse.magazine()>=0&&pulse.magazine()<=3);
  check(!pulse.tick(1300,false,true,1).strike());
  System.out.println("ND_PAPER_INTERVENTION_TACTICS_PASS");
 }
}
