package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
import static dev.cyberspace.paper.ClinicalSpecialization.Node.*;
public final class AdvancedClinicTest{
 static int checks;static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("nd-clinic-advanced"),file=dir.resolve("ledger");UUID p=UUID.randomUUID(),doc=UUID.randomUUID(),q=UUID.randomUUID();
  ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Clinic c=new Clinic(s,e);ClinicalSpecialization spec=new ClinicalSpecialization(s,e);
  check(s.transact(p,Map.of(),Map.of("intro",3,"profession_xp",9000,"xp",50000,"credits",500),Map.of(),Map.of("clinic_cash",300,"clinic_stock_arm_r1",1))&&e.choose(p,ResidentEconomy.Career.RECOVERY));
  check(s.transact(doc,Map.of(),Map.of("intro",3,"profession_xp",9000,"xp",50000,"clinical_training",3,"scrap",3,"scrap_t2_g1",3,"component_t2_g1",3),Map.of(),Map.of())&&e.choose(doc,ResidentEconomy.Career.RIPPERDOC));
  check(!c.supply(doc,"arm_r2",0,20)&&!spec.unlock(doc,PRECISION)&&spec.unlock(doc,STUDY)&&spec.unlock(doc,FEE)&&spec.unlock(doc,PRECISION)&&spec.points(doc)==0);
  check(c.supply(doc,"arm_r2",0,20)&&c.stock("arm_r2")==1&&e.credits(doc)==88);
  check(c.operate(p,c.quote(p,"arm_r1",false,1000),1000));
  var quote=c.quote(p,"arm_r2",false,1010);check(quote!=null&&quote.replace()&&quote.cost()==150&&!c.operate(p,quote,1010));
  var consent=c.consent(p,doc,"arm_r2",1010);check(consent!=null&&!c.treat(q,p,consent.token(),1011,20)&&c.treat(doc,p,consent.token(),1011,20)&&!c.treat(doc,p,consent.token(),1012,20));
  check(c.profile(p).installed().containsValue("arm_r2")&&c.profile(p).used()==5&&c.stock("arm_r2")==0&&e.credits(p)==260&&e.credits(doc)==133);
  check(c.pulse(p,"arm_r2",1100)&&!c.pulse(p,"arm_r2",1101)&&s.get(p,"hunger")==19&&c.profile(p).readyAt()==1600&&c.quote(p,"arm_r2",true,1101)==null);
  check(c.supply(doc,"os_scrap",0,20)&&c.quote(p,"os_scrap",false,1600)==null);
  check(s.transact(p,Map.of(),Map.of("faction_member",Factions.Side.CHATARREROS.ordinal()+1,"chatarreros_affinity",161),Map.of(),Map.of())&&c.quote(p,"os_scrap",false,1600)!=null);
  ResidentStore ss=new ResidentStore(file);Clinic cc=new Clinic(ss,new ResidentEconomy(ss));check(cc.profile(p).readyAt()==1600&&cc.profile(p).installed().containsValue("arm_r2"));
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_ADVANCED_CLINIC_PASS checks="+checks);
 }
}
