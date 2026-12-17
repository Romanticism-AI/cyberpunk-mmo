package dev.cyberspace.paper;
public final class MutantAttackTest{
 static void check(boolean b){if(!b)throw new AssertionError("Mutant attack");}
 public static void main(String[] args){
  var p=new MutantAttack();var home=new MutantAttack.Point(76,50,114);
  check(p.tick(100,true,home,null)==null);
  var warning=p.tick(120,true,home,home);check(warning!=null&&!warning.impact()&&warning.remaining()==40);
  check(!p.tick(140,true,home,null).impact());
  var impact=p.tick(160,true,home,null);check(impact.impact()&&MutantAttack.inside(impact,new MutantAttack.Point(78,50,114))&&!MutantAttack.inside(impact,new MutantAttack.Point(79,50,114))&&!MutantAttack.inside(impact,new MutantAttack.Point(76,58,114)));
  check(p.tick(180,true,home,home)==null&&p.tick(200,true,home,home)==null&&p.tick(220,true,home,home)!=null);
  check(p.tick(240,true,new MutantAttack.Point(77,50,114),home)==null);
  check(p.tick(260,true,home,home)==null&&p.tick(300,true,home,home)==null);
  check(MutantAttack.territory(0,home,new MutantAttack.Point(81,50,114))&&!MutantAttack.territory(0,home,new MutantAttack.Point(84,50,114)));
  check(!MutantAttack.territory(4,new MutantAttack.Point(96,50,116),new MutantAttack.Point(91,50,116)));
  var spore=new MutantAttack(MutantAttack.Kind.SPORE);var east=new MutantAttack.Point(96,50,116);var target=new MutantAttack.Point(100,50,116);
  var cloud=spore.tick(100,true,east,target);check(cloud.kind()==MutantAttack.Kind.SPORE&&cloud.centre().equals(target)&&cloud.remaining()==60);
  check(!spore.tick(120,true,east,east).impact()&&!spore.tick(140,true,east,null).impact());
  var burst=spore.tick(160,true,east,null);check(burst.impact()&&MutantAttack.inside(burst,target)&&!MutantAttack.inside(burst,east));
  check(MutantAttack.kind(0)==MutantAttack.Kind.BITE&&MutantAttack.kind(7)==MutantAttack.Kind.SPORE);
  System.out.println("ND_PAPER_MUTANT_ATTACK_PASS");
 }
}
