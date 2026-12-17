package dev.cyberspace.paper;
import java.util.*;
public final class HuntParticipationTest{
 static void check(boolean b){if(!b)throw new AssertionError("Hunt contribution");}
 public static void main(String[] args){
  var mutant=Wildlife.Species.MUTANT;
  check(HuntParticipation.practice(mutant,13)==0&&HuntParticipation.practice(mutant,14)==4&&HuntParticipation.practice(mutant,56)==16);
  for(int a=0;a<=56;a++)for(int b=0;b<=56-a;b++){
    int c=56-a-b;
    check(HuntParticipation.practice(mutant,a)+HuntParticipation.practice(mutant,b)+HuntParticipation.practice(mutant,c)<=16);
  }
  UUID a=new UUID(0,1),b=new UUID(0,2);
  check(HuntParticipation.claim(Map.of(a,40,b,16)).equals(a)&&HuntParticipation.claim(Map.of(a,28,b,28)).equals(a));
  System.out.println("ND_PAPER_HUNT_PARTICIPATION_PASS");
 }
}
