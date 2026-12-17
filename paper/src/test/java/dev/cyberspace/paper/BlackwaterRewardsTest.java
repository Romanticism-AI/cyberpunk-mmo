package dev.cyberspace.paper;
import java.util.*;
public final class BlackwaterRewardsTest{
 static void check(boolean ok){if(!ok)throw new AssertionError("Blackwater reward");}
 public static void main(String[] args){
  UUID a=new UUID(0,1),b=new UUID(0,2),c=new UUID(0,3);
  check(BlackwaterRewards.shares(Map.of()).isEmpty());
  check(BlackwaterRewards.shares(Map.of(a,200,b,120)).equals(Map.of(a,15,b,9)));
  check(BlackwaterRewards.shares(Map.of(a,1,b,1,c,1)).equals(Map.of(a,8,b,8,c,8)));
  Map<UUID,Integer> pts=new HashMap<>();for(int i=1;i<=320;i++)pts.put(new UUID(0,i),1);
  var share=BlackwaterRewards.shares(pts);check(share.values().stream().mapToInt(Integer::intValue).sum()==24&&share.get(a)==1&&share.get(new UUID(0,25))==0);
  System.out.println("ND_PAPER_BLACKWATER_REWARDS_PASS");
 }
}
