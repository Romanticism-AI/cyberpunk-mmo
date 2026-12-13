package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import dev.cyberspace.cyberware.Cyberware;
public final class SurvivalClinicTest{
    static int checks;
    static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
    public static void main(String[] a)throws Exception{
        Path dir=Files.createTempDirectory("nd-survival"),file=dir.resolve("ledger");UUID p=UUID.randomUUID(),b=UUID.randomUUID();
        ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Canteen c=new Canteen(s,e);Clinic clinic=new Clinic(s,e);
        check(c.needs(p).thirst()==20&&c.quote(p,Canteen.Purchase.RELIEF,0)==null);
        c.advance(p,60,60);check(c.needs(p).thirst()==16&&c.needs(p).hunger()==19);
        var relief=c.quote(p,Canteen.Purchase.RELIEF,0);check(relief!=null&&c.consume(p,relief,0)&&!c.consume(p,relief,0));
        check(c.waterStock()==3&&c.rations()==19&&c.cash()==100);
        c.advance(p,60,60);check(c.quote(p,Canteen.Purchase.RELIEF,0)==null);
        check(c.consume(p,c.quote(p,Canteen.Purchase.RELIEF,1),1));
        check(e.start(p)&&c.offer(p,20,6000)&&c.reserve(p,20,6000));
        check(!e.ordinaryAvailable(p,20)&&e.deliveryOffer(p,20)==0&&!e.mechanicOffer(p,20,6000)&&!e.favor(p,20)&&!c.reserve(b,20,6000)&&c.protein()==2&&c.cash()==96);
        var job=c.job(p);check(!c.finish(p,job,20,6099)&&!c.finish(b,job,20,6100));
        ResidentStore loaded=new ResidentStore(file);ResidentEconomy ee=new ResidentEconomy(loaded);Canteen cc=new Canteen(loaded,ee);Clinic cl=new Clinic(loaded,ee);
        check(cc.job(p).equals(job)&&cc.finish(p,job,20,6100)&&!cc.finish(p,job,20,6101));
        check(ee.intro(p)==2&&ee.credits(p)==4&&ee.remaining(p,20)==2&&cc.rations()==20);
        check(ee.claim(p)&&ee.choose(p,ResidentEconomy.Career.COOK));
        check(cc.restock(1)&&!cc.restock(1)&&cc.waterStock()==6&&cc.protein()==6);
        cc.advance(b,60,60);check(cc.consume(b,cc.quote(b,Canteen.Purchase.RELIEF,1),1));
        cc.advance(b,60,60);check(cc.consume(b,cc.quote(b,Canteen.Purchase.RELIEF,2),2));
        check(cc.reserve(p,21,12000));var j2=cc.job(p);check(cc.cancel(p,j2)&&!cc.cancel(p,j2)&&cc.protein()==6);
        check(cl.fabricate("arm_r1",0,4,2)&&!cl.fabricate("arm_r1",0,4,2)&&cl.stock("arm_r1")==1);
        check(cl.quote(p,"arm_r1",false)==null);
        check(loaded.transact(p,Map.of("credits",4),Map.of("credits",250),Map.of(),Map.of()));
        var implant=cl.quote(p,"arm_r1",false);check(implant!=null&&cl.operate(p,implant)&&!cl.operate(p,implant));
        check(cl.profile(p).used()==4&&cl.profile(p).stat(Cyberware.Stat.WORK_SPEED)==.2&&ee.credits(p)==160&&cl.stock("arm_r1")==0);
        var remove=cl.quote(p,"arm_r1",true);check(cl.operate(p,remove)&&cl.profile(p).used()==0&&ee.credits(p)==145);
        check(new Clinic(new ResidentStore(file),ee).profile(p).used()==0);
        Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_SURVIVAL_CLINIC_PASS checks="+checks);
    }
}
