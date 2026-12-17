package dev.cyberspace.paper;
public final class MutantAttackTest{
 static void check(boolean b){if(!b)throw new AssertionError("Mutant attack");}
 public static void main(String[] args){
  var p=new MutantAttack();var home=new MutantAttack.Point(76,50,114);
  check(p.tick(100,true,home,false)==null);
  var warning=p.tick(120,true,home,true);check(warning!=null&&!warning.impact()&&warning.remaining()==40);
  check(!p.tick(140,true,home,false).impact());
  var impact=p.tick(160,true,home,false);check(impact.impact()&&MutantAttack.inside(impact,new MutantAttack.Point(78,50,114))&&!MutantAttack.inside(impact,new MutantAttack.Point(79,50,114))&&!MutantAttack.inside(impact,new MutantAttack.Point(76,58,114)));
  check(p.tick(180,true,home,true)==null&&p.tick(200,true,home,true)==null&&p.tick(220,true,home,true)!=null);
  check(p.tick(240,true,new MutantAttack.Point(77,50,114),true)==null);
  check(p.tick(260,true,home,true)==null&&p.tick(300,true,home,true)==null);
  check(MutantAttack.territory(0,home,new MutantAttack.Point(81,50,114))&&!MutantAttack.territory(0,home,new MutantAttack.Point(84,50,114)));
  check(!MutantAttack.territory(4,new MutantAttack.Point(96,50,116),new MutantAttack.Point(91,50,116)));
  System.out.println("ND_PAPER_MUTANT_ATTACK_PASS");
 }
}
