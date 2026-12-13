package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
public final class HousingTest{
    static int checks;static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-home"),file=dir.resolve("ledger");UUID a=UUID.randomUUID(),b=UUID.randomUUID();
        ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Housing h=new Housing(s,e);
        check(Housing.unit(5).label().equals("H01-05")&&Housing.unit(20).label().equals("H03-06"));
        Set<Housing.Pos> positions=new HashSet<>();for(int i=5;i<=20;i++)check(positions.add(Housing.unit(i).storage()));
        var offer=h.quote(a,5);check(offer!=null&&offer.price()==0&&h.rent(a,offer,1000)&&!h.rent(a,offer,1000));
        check(h.quote(b,5)==null&&h.home(a)==5&&h.due(a)==0&&h.access(a,5,1000)&&!h.access(b,5,1000));
        check(s.transact(a,Map.of(),Map.of("scrap",70,"credits",2000),Map.of(),Map.of()));
        var transfer=h.transferQuote(a,5,"scrap",true,1000);check(transfer!=null&&transfer.amount()==64&&h.transfer(a,transfer,1000)&&!h.transfer(a,transfer,1000));
        check(h.stored(a,"scrap")==64&&h.carried(a,"scrap")==6&&h.used(a)==1);
        check(!h.update(a,1000));
        check(s.transact(a,Map.of(),Map.of("xp",100000),Map.of(),Map.of()));
        check(h.update(a,1000)&&h.due(a)==1000&&h.renew(a,1000,1001)&&!h.renew(a,1000,1001));
        check(e.credits(a)==1580&&h.funds()==420&&h.due(a)==1001+Housing.PERIOD);
        int evict=h.due(a)+Housing.GRACE;
        check(!h.evict(a,evict-1)&&h.evict(a,evict)&&!h.evict(a,evict));
        check(h.home(a)==0&&h.debt(a)==420&&h.stored(a,"scrap")==64&&h.transferQuote(a,5,"scrap",false,evict)==null);
        check(h.rent(b,h.quote(b,5),evict)&&h.stored(b,"scrap")==0);
        ResidentStore ss=new ResidentStore(file);ResidentEconomy ee=new ResidentEconomy(ss);Housing hh=new Housing(ss,ee);
        check(hh.home(b)==5&&hh.stored(a,"scrap")==64&&hh.entry(a)==1020);
        var again=hh.quote(a,6);check(again.price()==1020&&hh.rent(a,again,evict)&&hh.debt(a)==0&&hh.due(a)==evict+Housing.PERIOD);
        var withdraw=hh.transferQuote(a,6,"scrap",false,evict);check(withdraw!=null&&hh.transfer(a,withdraw,evict)&&hh.carried(a,"scrap")==70&&hh.stored(a,"scrap")==0);
        check(hh.funds()==1440&&ee.credits(a)==560);
        Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_HOUSING_PASS checks="+checks);
    }
}
