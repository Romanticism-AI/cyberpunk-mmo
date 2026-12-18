package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;
public final class UtilityWasteTest{
    static int checks;
    static void check(boolean b){if(!b)throw new AssertionError("check "+(checks+1));checks++;}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-utility-waste"),file=dir.resolve("ledger");
        ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);UtilityService u=new UtilityService(s,e);Canteen c=new Canteen(s,e);
        UUID a=new UUID(1,1),b=new UUID(1,2),d=new UUID(1,3);
        check(s.transact(a,Map.of(),Map.of("intro",3,"credits",100,"scrap",2),Map.of(),Map.of())&&e.choose(a,RECOVERY));
        check(s.transact(b,Map.of(),Map.of("intro",3,"credits",100,"scrap",1),Map.of(),Map.of())&&e.choose(b,COOK));
        check(s.transact(d,Map.of(),Map.of("intro",3),Map.of(),Map.of())&&e.choose(d,CHEMIST));
        var bottle=u.bottleQuote(a);check(bottle!=null&&!u.recycleBottle(b,bottle)&&u.recycleBottle(a,bottle)&&!u.recycleBottle(a,bottle)&&s.get(a,"scrap")==1&&s.get(a,"bottle")==1);
        check(u.bottleQuote(a)==null&&u.recycleBottle(b,u.bottleQuote(b))&&s.get(b,"scrap")==0&&u.bottleQuote(d)==null);
        var w=u.waste();check(w.quote(a,6000)==null);
        for(int i=0;i<20;i++){
            c.advance(a,60,60);check(u.draw(a,0)&&u.filter(a,u.fee())&&c.drinkBottle(a,false,0,0).consumed());
            check(w.ready()==(i+1)/4&&s.global("utility_waste_progress")==((i+1)%4));
        }
        check(w.ready()==5&&s.global("utility_cash")==80);
        var qa=w.quote(a,7000);check(qa!=null&&!w.pickup(b,qa,7000)&&w.pickup(a,qa,7000)&&!w.pickup(a,qa,7000));
        var qb=w.quote(b,7000);check(qb!=null&&w.pickup(b,qb,7000)&&w.quote(d,7000)==null&&!e.ordinaryAvailable(a,20));
        check(w.ready()==3&&w.carriers()==2&&s.global("utility_waste_escrow")==16&&s.global("utility_cash")==64);
        var claim=w.claim(a);check(!w.deliver(a,claim,7599)&&!w.deliver(b,claim,7600));
        s=new ResidentStore(file);e=new ResidentEconomy(s);u=new UtilityService(s,e);w=u.waste();
        int cash=e.credits(a),xp=e.xp(a),quota=e.remaining(a,20);
        check(w.deliver(a,claim,7600)&&!w.deliver(a,claim,7601)&&e.credits(a)==cash+8&&e.xp(a)==xp&&e.remaining(a,20)==quota&&e.ordinaryAvailable(a,20));
        check(w.quote(a,7601)==null&&w.carriers()==1&&s.global("utility_waste_escrow")==8);
        w.expire(13000);check(w.claim(b)==null&&w.ready()==4&&w.carriers()==0&&s.global("utility_waste_escrow")==0&&s.global("utility_cash")==72);
        check(w.pickup(b,w.quote(b,14000),14000)&&w.release(b,w.claim(b))&&w.ready()==4&&s.global("utility_cash")==72);
        // A previously reserved 8-cr lot survives increased clearing rates.
        check(w.pickup(b,w.quote(b,14000),14000));
        check(s.transact(d,Map.of(),Map.of(),Map.of("utility_cash",64),Map.of("utility_cash",132)));
        var high=w.quote(d,14000);check(high!=null&&high.pay()==12&&w.pickup(d,high,14000));
        check(w.claim(b).pay()==8&&w.claim(d).pay()==12&&s.global("utility_waste_escrow")==20&&s.global("utility_cash")==120);
        // Simulate a ledger created before the locked wage field existed.
        check(s.transact(b,Map.of("utility_waste_pay",8),Map.of("utility_waste_pay",0),Map.of(),Map.of()));
        s=new ResidentStore(file);e=new ResidentEconomy(s);u=new UtilityService(s,e);w=u.waste();
        check(w.deliver(b,w.claim(b),14600)&&w.deliver(d,w.claim(d),14600)&&e.credits(d)==12&&w.carriers()==0&&s.global("utility_waste_escrow")==0);
        Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_UTILITY_WASTE_PASS checks="+checks);
    }
}
