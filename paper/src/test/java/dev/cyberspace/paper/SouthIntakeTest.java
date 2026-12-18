package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;
/** Genuine distinct user pressure, paid screen, raw water and restart. */
public final class SouthIntakeTest {
    static int checks;
    static void check(boolean ok){if(!ok)throw new AssertionError("check "+(checks+1));checks++;}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-south"),file=dir.resolve("ledger");
        ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);UtilityService u=new UtilityService(s,e);
        UUID seller=new UUID(9,1),mechanic=new UUID(9,2),sys=new UUID(0,0);
        check(s.transact(seller,Map.of(),Map.of("intro",3,"scrap",8),Map.of(),Map.of("utility_cash",160))&&e.choose(seller,TRADER));
        check(s.transact(mechanic,Map.of(),Map.of("intro",3),Map.of(),Map.of())&&e.choose(mechanic,MECHANIC));
        var south=u.south();check(south.screenQuote(seller,6000)==null&&south.serviceQuote(mechanic,6000)==null&&!south.draw(seller,6000));
        List<UUID> users=new ArrayList<>();
        for(int i=0;i<26;i++){
            UUID p=new UUID(10,i+1);users.add(p);check(s.transact(p,Map.of(),Map.of("intro",3,"bottle",4),Map.of(),Map.of())&&u.draw(p,0));
        }
        check(u.drawClients(0)==26&&!south.demand(0));
        check(u.draw(users.getFirst(),0)&&u.draw(users.get(1),0)&&south.demand(0));
        int cash=s.global("utility_cash"),pay=SouthIntake.SCREEN_PAY;
        var q=south.screenQuote(seller,6100);
        check(q!=null&&!south.supply(mechanic,q,6100)&&south.supply(seller,q,6100)&&!south.supply(seller,q,6100));
        check(s.global("utility_cash")==cash-pay-SouthIntake.LABOR&&e.credits(seller)==pay&&s.get(seller,"scrap")==6&&south.kit());
        check(south.serviceQuote(mechanic,6699)==null&&south.serviceQuote(seller,6700)==null);
        s=new ResidentStore(file);e=new ResidentEconomy(s);u=new UtilityService(s,e);south=u.south();
        var job=south.serviceQuote(mechanic,6700);check(job!=null&&south.service(mechanic,job,6700)&&!south.service(mechanic,job,6700));
        check(e.credits(mechanic)==SouthIntake.LABOR&&south.left(0)==32&&south.batches(0)==1&&u.usedDraws(0)==28&&!south.kit());
        check(south.screenQuote(seller,6800)==null);
        for(int i=0;i<24;i++)check(south.draw(users.get(i),6800));
        check(south.left(0)==8&&south.screenQuote(seller,6800)!=null);
        for(int i=0;i<8;i++)check(south.draw(users.get(i),6900));
        check(south.used(0)==32&&south.left(0)==0&&!south.draw(users.get(3),7000)&&u.usedDraws(0)==28&&s.get(users.get(3),"raw_water")>=2);
        var next=south.screenQuote(seller,7000);check(next!=null&&south.supply(seller,next,7000));
        var nextJob=south.serviceQuote(mechanic,7600);check(nextJob!=null&&south.service(mechanic,nextJob,7600)&&south.left(0)==32&&south.capacity(0)==64);
        check(south.left(1)==0&&!south.draw(users.get(3),24000)&&south.screenQuote(seller,30000)==null);
        Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_SOUTH_INTAKE_PASS checks="+checks);
    }
}
