package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.paper.ResidentEconomy.Material.*;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;
public final class ResidentEconomyTest {
    static int checks;
    static void check(boolean ok){checks++;if(!ok)throw new AssertionError("check "+checks);}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-economy");Path file=dir.resolve("ledger");
        UUID a=UUID.randomUUID(),b=UUID.randomUUID();
        ResidentStore store=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(store);
        check(e.stock(SCRAP)==6&&e.stock(COMPONENT)==3&&e.treasury()==400);
        check(!e.favor(a,20)&&!e.claim(a)&&!e.choose(a,RECOVERY));
        check(e.start(a)&&!e.start(a));
        check(e.recover(a,SCRAP,"s",1000,0,20)>=2);
        check(e.recover(b,SCRAP,"s",1001,0,20)==0);
        int held=e.count(a,SCRAP,false);
        check(e.favor(a,20)&&!e.favor(a,20));
        check(e.intro(a)==2&&e.count(a,SCRAP,false)==held-2&&e.stock(SCRAP)==8&&e.credits(a)==0&&e.remaining(a,20)==2);
        check(e.claim(a)&&!e.claim(a)&&e.capacity(a)==18&&e.capacity(b)==9);
        check(!e.choose(a,null)&&e.choose(a,RECOVERY)&&!e.choose(a,TRADER)&&!e.choose(a,RIPPERDOC));
        check(e.recover(a,COMPONENT,"el",2000,0,20)==0);
        check(e.recover(a,SCRAP,"wrenchA",2000,0,20)>=2&&e.craftWrench(a)&&!e.craftWrench(a));
        check(e.recover(a,COMPONENT,"el",2000,0,20)>=1&&e.wrenchDurability(a)==79);
        check(e.recover(b,COMPONENT,"el",181999,0,20)==0);
        check(e.professionalXp(a)>0&&e.professionalXp(b)==0);
        var q=e.quote(a,COMPONENT,false,false,1);
        check(q!=null&&q.total()==18&&e.trade(a,q)&&!e.trade(a,q));
        check(e.credits(a)==18&&e.treasury()==382&&e.stock(COMPONENT)==4);
        var buy=e.quote(a,SCRAP,true,true,1);
        check(buy!=null&&e.trade(a,buy)&&e.count(a,SCRAP,true)==1);
        check(e.credits(a)==8&&e.treasury()==392);
        check(e.start(b)&&e.recover(b,SCRAP,"s",91000,0,20)>=2);
        check(e.favor(b,20)&&e.claim(b)&&e.choose(b,TRADER));
        check(e.recover(b,SCRAP,"wrenchB",100000,0,20)>=2&&e.craftWrench(b));
        check(e.recover(b,COMPONENT,"el2",100000,0,20)>=1);
        check(e.procurement(b,COMPONENT,20,0)==null);
        check(e.export(0)&&!e.export(0));
        var order=e.procurement(b,COMPONENT,20,0);
        check(order!=null&&e.procure(b,order,20,0)&&!e.procure(b,order,20,0));
        check(e.remaining(b,20)==1&&e.remaining(b,19)==1&&e.remaining(b,21)==3&&e.professionalXp(b)>0);
        ResidentEconomy loaded=new ResidentEconomy(new ResidentStore(file));
        check(loaded.career(a)==RECOVERY&&loaded.career(b)==TRADER&&loaded.intro(a)==3);
        check(loaded.wrenchDurability(a)==79&&loaded.wrenchEquipped(a));
        check(loaded.count(a,SCRAP,true)==1&&loaded.remaining(b,20)==1&&loaded.due("el")>0);
        check(!loaded.export(0)&&!loaded.claim(a)&&loaded.procurement(b,COMPONENT,20,0)==null);
        DistrictClock clock=new DistrictClock(store);for(int i=0;i<24;i++)clock.advance(1000);
        clock.flush();check(clock.day()==1&&new DistrictClock(new ResidentStore(file)).day()==1);
        Files.delete(file);Files.delete(dir);
        System.out.println("ND_PAPER_ECONOMY_PASS checks="+checks);
    }
}
