package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
public final class WorldPolicyTest{
 static int checks;static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
 public static void main(String[] args)throws Exception{
  for(int id=Housing.FIRST;id<=Housing.LAST;id++){
   var u=Housing.unit(id);check(Housing.roomAt(u.bed().x()+.5,u.bed().y(),u.bed().z()+.5)==id);
   check(Housing.roomAt(u.storage().x()+.5,u.storage().y(),u.storage().z()+.5)==id);
   check(Housing.roomAt(u.entrance().x()+.5,u.entrance().y(),u.entrance().z()+.5)==0);
  }
  check(Housing.roomAt(48,65,96)==0&&Housing.roomAt(15.5,80,56)==0&&Housing.roomAt(Double.NaN,75,50)==0);
  Path dir=Files.createTempDirectory("nd-world-policy"),file=dir.resolve("ledger");UUID p=UUID.randomUUID();
  for(int route=1;route<=2;route++){
   Files.deleteIfExists(file);ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Canteen c=new Canteen(s,e);new UtilityService(s,e);AdvancedMarket m=new AdvancedMarket(s,e);CivicGarden garden=new CivicGarden(s,e);
   Map<String,Integer> setup=new HashMap<>(Map.of("story_stage",4,"story_route",route,"food_cash",40,"drinking",8,"protein",4,"rations",4));
   for(var d:AdvancedRecovery.Deposit.values())setup.put("advanced_market_"+d.item(1),2);
   check(s.transact(p,Map.of(),Map.of(),Map.of(),setup)&&c.restock(0)&&c.cash()==(route==1?80:70));
   check(garden.act(CivicGarden.Task.PLANT,6000)&&garden.crop().yield()==(route==1?3:2));
   check(m.export(0));int count=0;for(var d:AdvancedRecovery.Deposit.values())if(m.stock(d,1)==1)count++;
   check(count==(route==1?2:3));
  }
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_WORLD_POLICY_PASS checks="+checks);
 }
}
