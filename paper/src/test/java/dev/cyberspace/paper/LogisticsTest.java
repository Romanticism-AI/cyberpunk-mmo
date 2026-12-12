package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.paper.ResidentEconomy.Material.*;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;
public final class LogisticsTest {
    static int checks;
    static void check(boolean ok){checks++;if(!ok)throw new AssertionError("check "+checks);}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-cargo"),file=dir.resolve("ledger");
        ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);
        UUID a=UUID.randomUUID(),b=UUID.randomUUID();
        check(e.start(a));
        check(e.deliveryOffer(a,20)==2&&e.reserveDelivery(a,2,20,6000)&&!e.reserveDelivery(a,2,20,6000));
        check(e.stock(SCRAP)==4&&e.workshopCash()==558&&e.workshopStock()==4&&e.credits(a)==0);
        var q=e.delivery(a);
        check(!e.pickup(b,q,6001)&&!e.deliver(a,q,20,6001));
        check(e.pickup(a,q,6001)&&!e.pickup(a,q,6002));
        q=e.delivery(a);check(q.phase()==2&&q.deadline()==54001);
        ResidentEconomy loaded=new ResidentEconomy(new ResidentStore(file));check(loaded.delivery(a).equals(q));
        check(loaded.deliver(a,q,20,6002)&&!loaded.deliver(a,q,20,6003));
        check(loaded.stock(SCRAP)==4&&loaded.workshopStock()==6&&loaded.workshopCash()==558&&loaded.treasury()==412&&loaded.credits(a)==30);
        check(loaded.intro(a)==2&&loaded.remaining(a,20)==2&&loaded.claim(a)&&loaded.choose(a,LOGISTICS));
        check(loaded.reserveDelivery(a,2,20,7000));var second=loaded.delivery(a);
        check(!loaded.cancelDelivery(a,q)&&loaded.cancelDelivery(a,second)&&!loaded.cancelDelivery(a,second));
        check(loaded.stock(SCRAP)==4&&loaded.workshopCash()==558);
        check(loaded.reserveDelivery(b,2,20,8000));loaded.expire(32000);
        check(loaded.delivery(b)==null&&loaded.stock(SCRAP)==4&&loaded.workshopCash()==558);
        Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_LOGISTICS_PASS checks="+checks);
    }
}
