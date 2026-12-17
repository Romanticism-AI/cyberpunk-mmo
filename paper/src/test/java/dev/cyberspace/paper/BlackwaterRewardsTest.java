package dev.cyberspace.paper;
import java.util.*;
public final class BlackwaterRewardsTest{
 static void check(boolean ok){if(!ok)throw new AssertionError("Blackwater reward");}
 public static void main(String[] args)throws Exception{
  UUID a=new UUID(0,1),b=new UUID(0,2),c=new UUID(0,3);
  check(BlackwaterRewards.shares(Map.of()).isEmpty());
  check(BlackwaterRewards.shares(Map.of(a,200,b,120)).equals(Map.of(a,15,b,9)));
  check(BlackwaterRewards.shares(Map.of(a,1,b,1,c,1)).equals(Map.of(a,8,b,8,c,8)));
  Map<UUID,Integer> pts=new HashMap<>();for(int i=1;i<=320;i++)pts.put(new UUID(0,i),1);
  var share=BlackwaterRewards.shares(pts);check(share.values().stream().mapToInt(Integer::intValue).sum()==24&&share.get(a)==1&&share.get(new UUID(0,25))==0);
  var dir=java.nio.file.Files.createTempDirectory("nd-mastery");var file=dir.resolve("ledger");var s=new ResidentStore(file);
  var family=dev.cyberspace.core.CombatRules.Family.BLADE;
  var before=new HashMap<String,Integer>();var after=new HashMap<String,Integer>();
  BlackwaterRewards.damageFamily(s,a,1,family,39,before,after);check(s.transact(a,before,after,Map.of(),Map.of()));
  check(BlackwaterRewards.dominant(s,a,1)==null);
  before.clear();after.clear();BlackwaterRewards.damageFamily(s,a,1,family,1,before,after);check(s.transact(a,before,after,Map.of(),Map.of()));
  check(BlackwaterRewards.dominant(s,a,1)==family&&BlackwaterRewards.dominant(s,a,2)==null);
  before.clear();after.clear();BlackwaterRewards.mastery(s,a,1,20,before,after);check(s.transact(a,before,after,Map.of(),Map.of())&&s.get(a,"mastery_BLADE")==1);
  before.clear();after.clear();BlackwaterRewards.mastery(s,a,1,20,before,after);check(after.isEmpty());
  BlackwaterRewards.damageFamily(s,a,2,dev.cyberspace.core.CombatRules.Family.TECH,50,before,after);check(s.transact(a,before,after,Map.of(),Map.of()));
  check(BlackwaterRewards.dominant(s,a,2)==dev.cyberspace.core.CombatRules.Family.TECH&&s.get(a,"bw_damage_BLADE")==0);
  java.nio.file.Files.delete(file);java.nio.file.Files.delete(dir);
  System.out.println("ND_PAPER_BLACKWATER_REWARDS_PASS");
 }
}
