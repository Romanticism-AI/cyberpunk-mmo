package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
import static dev.cyberspace.paper.AdvancedRecovery.Tool.*;
import static dev.cyberspace.paper.AdvancedRecovery.Deposit.*;
public final class AdvancedRecoveryTest{
 static int checks;static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-advanced"),file=dir.resolve("ledger");UUID p=UUID.randomUUID(),b=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);DistrictCampaign story=new DistrictCampaign(s,e);AdvancedRecovery a=new AdvancedRecovery(s,e,story);
  check(a.stock(CH2)==2&&a.stock(EL2)==1&&!a.fabricate(p,HAMMER));
  check(s.transact(p,Map.of(),Map.of("intro",3,"xp",5000,"profession_xp",600,"scrap",30,"component",15),Map.of(),Map.of())&&e.choose(p,ResidentEconomy.Career.RECOVERY));
  check(a.fabricate(p,HAMMER)&&!a.fabricate(p,HAMMER)&&a.equip(p,HAMMER)&&!a.canHarvest(b,CH2,1000));
  var h=a.harvest(p,CH2,1000,0,99,20);check(h!=null&&h.quantity()==2&&h.grade()==1&&a.stock(CH2)==0&&a.durability(p,HAMMER)==139);
  check(a.harvest(p,CH2,91000,0,99,20)==null&&a.harvest(p,EL2,1000,99,0,20).grade()==3);
  check(!a.fabricate(p,DRILL)&&!a.canHarvest(p,CH3,1000));
  check(s.transact(p,Map.of(),Map.of("xp",50000,"profession_xp",3000,"scrap_t2_g1",8,"component_t2_g1",6,"component_t2_g2",1),Map.of(),Map.of("story_stage",4,"story_route",1)));
  check(a.fabricate(p,DRILL)&&a.equip(p,DRILL)&&!a.canHarvest(p,CH3,1000));
  check(s.transact(p,Map.of(),Map.of("chatarreros_affinity",131),Map.of(),Map.of()));
  check(a.canHarvest(p,CH3,1000)&&a.harvest(p,CH3,1000,99,99,20).quantity()==1&&!a.canHarvest(p,EL3,1000));
  Map<String,Integer> before=new HashMap<>(),after=new HashMap<>();AdvancedRecovery.residue(s,false,2,before,after);
  check(s.transact(p,Map.of(),Map.of(),before,after)&&a.stock(CH2)==1&&a.stock(CH3)==8);
  ResidentStore ss=new ResidentStore(file);ResidentEconomy ee=new ResidentEconomy(ss);AdvancedRecovery aa=new AdvancedRecovery(ss,ee,new DistrictCampaign(ss,ee));
  check(aa.stock(CH2)==1&&aa.equipped(p)==DRILL&&aa.durability(p,DRILL)==219&&!aa.canHarvest(p,CH3,90999));
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_ADVANCED_RECOVERY_PASS checks="+checks);
 }
}
