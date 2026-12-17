package dev.cyberspace.paper;
public final class BlackwaterPatternTest{
 static void check(boolean b){if(!b)throw new AssertionError("Blackwater warnings");}
 public static void main(String[] args){
  var p=new BlackwaterPattern();var home=new BlackwaterPattern.Point(116,117);var target=new BlackwaterPattern.Point(119,119);
  var f=p.tick(100,true,false,home,target);check(f.attack()==BlackwaterPattern.Attack.SPORE&&!f.impact()&&f.remaining()==45);
  for(int t=110;t<145;t+=10)check(!p.tick(t,true,false,home,home).impact());
  f=p.tick(150,true,false,home,home);check(f.impact()&&f.centre().equals(target)&&BlackwaterPattern.inside(f,119,119)&&!BlackwaterPattern.inside(f,115,115));
  for(int t=160;t<210;t+=10)check(p.tick(t,true,false,home,target)==null);
  check(p.tick(210,true,true,home,target).attack()==BlackwaterPattern.Attack.SWEEP);
  check(p.tick(240,true,true,home,target)==null); // gap cancels warning
  check(p.tick(250,false,true,home,target)==null);
  System.out.println("ND_PAPER_BLACKWATER_PATTERN_PASS");
 }
}
