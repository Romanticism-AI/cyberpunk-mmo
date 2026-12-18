package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;
/** Same-price commission from completed, paid filtration only. */
public final class FilterOperatorTest{
    static int checks;
    static void check(boolean ok){if(!ok)throw new AssertionError("check "+(checks+1));checks++;}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-operator"),file=dir.resolve("ledger");ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);UtilityService u=new UtilityService(s,e);
        UUID a=new UUID(1,1),b=new UUID(1,2),customer=new UUID(1,3),poor=new UUID(1,4);
        check(s.transact(a,Map.of(),Map.of("intro",3,"chemistry_training",1,"raw_water",1,"credits",20),Map.of(),Map.of("utility_cash",60))&&e.choose(a,CHEMIST));
        check(s.transact(b,Map.of(),Map.of("intro",3,"chemistry_training",1),Map.of(),Map.of())&&e.choose(b,CHEMIST));
        check(s.transact(customer,Map.of(),Map.of("intro",3,"raw_water",20,"credits",100),Map.of(),Map.of())&&e.choose(customer,RECOVERY));
        check(s.transact(poor,Map.of(),Map.of("intro",3,"raw_water",1,"scrap",1),Map.of(),Map.of())&&e.choose(poor,RECOVERY));
        check(!u.takeOperator(customer,6000)&&u.takeOperator(a,6000)&&!u.takeOperator(b,6000)&&u.operator(5999)==null);
        var shift=u.operator(6000);check(shift!=null&&shift.player().equals(a)&&shift.served()==0);
        int selfFee=u.fee();check(u.filterWithOperator(a,selfFee,shift,6000)&&e.credits(a)==20-selfFee&&u.currentOperator().served()==0);
        check(u.filterBarter(poor,u.barterQuote(poor,0),0)&&u.currentOperator().served()==0&&s.global("utility_operator_wages")==0);
        int paid=0;for(int i=0;i<6;i++){int price=u.fee();paid+=price;check(u.filterWithOperator(customer,price,u.operator(6000+i),6000+i));}
        check(u.currentOperator().served()==6&&s.global("utility_operator_wages")==6&&e.credits(a)==20-selfFee+6&&e.credits(customer)==100-paid);
        // Stale displayed operator quote never charges more or pays twice.
        int staleFee=u.fee();paid+=staleFee;check(u.filterWithOperator(customer,staleFee,shift,6100)&&u.currentOperator().served()==6&&!u.releaseOperator(a,shift));
        s=new ResidentStore(file);e=new ResidentEconomy(s);u=new UtilityService(s,e);check(u.currentOperator().served()==6&&u.currentOperator().player().equals(a));
        for(int i=0;i<6;i++){int price=u.fee();paid+=price;check(u.filterWithOperator(customer,price,u.operator(6200+i),6200+i));}
        check(u.currentOperator().served()==12&&u.operator(6300)==null&&s.global("utility_operator_wages")==12&&e.credits(a)==20-selfFee+12&&e.credits(customer)==100-paid);
        check(s.global("utility_cash")==60+selfFee+paid-12);
        u.expireOperator(6300);check(u.currentOperator()==null&&!u.takeOperator(a,6300)&&u.takeOperator(b,6300));
        var second=u.currentOperator();check(!u.releaseOperator(a,second)&&u.releaseOperator(b,second)&&u.takeOperator(b,6400)); // no earned commission yet
        u.expireOperator(12400);check(u.currentOperator()==null&&u.takeOperator(a,30000));
        Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_FILTER_OPERATOR_PASS checks="+checks);
    }
}
