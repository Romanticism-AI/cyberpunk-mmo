package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;
import static dev.cyberspace.paper.ResidentEconomy.Material.SCRAP;
public final class SurplusFreightTest{
    static int checks;
    static void check(boolean v){if(!v)throw new AssertionError("check "+(checks+1));checks++;}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-surplus"),file=dir.resolve("ledger");
        ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);UUID a=new UUID(1,1),b=new UUID(1,2);
        check(s.transact(a,Map.of(),Map.of("intro",3,"quota_day",20,"ordinary",3),Map.of(),Map.of("market_scrap",30))&&e.choose(a,LOGISTICS));
        check(s.transact(b,Map.of(),Map.of("intro",3,"scrap",5),Map.of(),Map.of())&&e.choose(b,RECOVERY));
        var f=e.surplus();check(f.quote(a,5999)==null&&f.quote(b,6000)==null&&f.quote(a,15600)==null);
        var q=f.quote(a,6000);check(q!=null&&!f.pickup(b,q,6000)&&f.pickup(a,q,6000)&&!f.pickup(a,q,6000));
        check(e.stock(SCRAP)==22&&f.reserved()==8&&e.quote(b,SCRAP,false,false,1)==null);
        var lot=f.custody(a);check(!f.deliver(a,lot,6899)&&!f.deliver(b,lot,6900));
        s=new ResidentStore(file);e=new ResidentEconomy(s);f=e.surplus();
        int cash=e.treasury(),wallet=e.credits(a),xp=e.xp(a);
        check(f.deliver(a,lot,6900)&&!f.deliver(a,lot,6901)&&f.quote(a,7000)==null&&f.reserved()==0&&e.stock(SCRAP)==22);
        check(e.treasury()==cash+8*SCRAP.bid()&&e.credits(a)==wallet+12&&e.xp(a)==xp&&e.remaining(a,20)==0);
        check(e.trade(b,e.quote(b,SCRAP,false,false,3))&&e.stock(SCRAP)==25);
        check(f.pickup(a,f.quote(a,30000),30000)&&e.stock(SCRAP)==17&&f.reserved()==8);
        f.expire(39000);check(f.custody(a)==null&&e.stock(SCRAP)==25&&f.reserved()==0&&e.credits(a)==wallet+12);
        check(f.pickup(a,f.quote(a,40000-600),39400)&&f.release(a,f.custody(a))&&e.stock(SCRAP)==25&&f.reserved()==0);
        Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_SURPLUS_FREIGHT_PASS checks="+checks);
    }
}
