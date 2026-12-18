package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;
public final class FosaDispatchTest{
 static int checks;
 static void check(boolean ok){if(!ok)throw new AssertionError("check "+(checks+1));checks++;}
 public static void main(String[] args)throws Exception{
    Path dir=Files.createTempDirectory("nd-fosa-dispatch"),file=dir.resolve("ledger");
    ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Canteen c=new Canteen(s,e);
    UUID cook=new UUID(1,1),a=new UUID(1,2),b=new UUID(1,3),sys=new UUID(0,0);
    check(s.transact(cook,Map.of(),Map.of("intro",3,Canteen.PACKED_KEY,8),Map.of(),Map.of("rations",4,"food_cash",100,"market_scrap",30))&&e.choose(cook,COOK));
    for(UUID p:List.of(a,b))check(s.transact(p,Map.of(),Map.of("intro",3),Map.of(),Map.of())&&e.choose(p,LOGISTICS));
    var d=c.dispatch();check(d.producer(cook,5999)==null&&d.producer(a,6000)==null&&d.quote(a,6000)==null);
    var producer=d.producer(cook,6000);check(producer!=null&&!d.consign(a,producer,6000)&&d.consign(cook,producer,6000)&&!d.consign(cook,producer,6000));
    check(c.cash()==77&&e.credits(cook)==17&&s.get(cook,Canteen.PACKED_KEY)==4&&c.rations()==4&&FosaDispatch.incoming(s)==4&&FosaDispatch.escrow(s)==6);
    check(s.transact(a,Map.of(),Map.of("surplus_token",7),Map.of(),Map.of())&&d.quote(a,6000)==null&&s.transact(a,Map.of("surplus_token",7),Map.of("surplus_token",0),Map.of(),Map.of()));
    var offer=d.quote(a,7000);check(offer!=null&&d.pickup(a,offer,7000)&&!d.pickup(b,offer,7000)&&d.quote(b,7000)==null);
    var lot=d.custody(a);check(lot!=null&&!d.deliver(a,lot,7599)&&!d.deliver(b,lot,7600)&&!e.ordinaryAvailable(a,20)&&e.surplus().quote(a,8000)==null&&new NightSupply(s,e).quote(a,12000,20)==null);
    check(d.release(a,lot)&&!d.release(a,lot)&&e.credits(a)==0&&FosaDispatch.incoming(s)==4&&FosaDispatch.escrow(s)==6);
    check(d.pickup(b,d.quote(b,8000),8000));var second=d.custody(b);
    s=new ResidentStore(file);e=new ResidentEconomy(s);c=new Canteen(s,e);d=c.dispatch();
    check(second.equals(d.custody(b))&&!d.deliver(b,lot,8600)&&d.deliver(b,second,8600)&&!d.deliver(b,second,8601));
    check(e.credits(b)==6&&e.credits(cook)==17&&c.rations()==8&&FosaDispatch.incoming(s)==0&&FosaDispatch.escrow(s)==0&&c.cash()==77);
    check(s.transact(sys,Map.of(),Map.of(),Map.of("rations",8),Map.of("rations",4))&&d.producer(cook,9000)==null);
    check(d.consign(cook,d.producer(cook,30000),30000)&&d.pickup(a,d.quote(a,30000),30000));
    var expired=d.custody(a);d.expire(expired.due());
    check(d.custody(a)==null&&FosaDispatch.incoming(s)==4&&e.credits(a)==0&&FosaDispatch.escrow(s)==6&&d.quote(b,54000)!=null);
    Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_FOSA_DISPATCH_PASS checks="+checks);
 }
}
