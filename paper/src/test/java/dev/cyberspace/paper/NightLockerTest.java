package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;
public final class NightLockerTest{
    static int checks;
    static void check(boolean ok){if(!ok)throw new AssertionError("check "+(checks+1));checks++;}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-locker"),file=dir.resolve("ledger");
        ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Canteen c=new Canteen(s,e);var l=c.locker();
        List<UUID> traders=new ArrayList<>();UUID a=new UUID(2,1),b=new UUID(2,2),cook=new UUID(2,3);
        for(int i=1;i<=5;i++){UUID p=new UUID(1,i);traders.add(p);check(s.transact(p,Map.of(),Map.of("intro",3,"credits",20,Canteen.PACKED_KEY,4),Map.of(),Map.of())&&e.choose(p,TRADER));}
        for(UUID p:List.of(a,b,cook))check(s.transact(p,Map.of(),Map.of("intro",3,"credits",20,Canteen.PACKED_KEY,p.equals(cook)?2:0),Map.of(),Map.of())&&e.choose(p,COOK));
        UUID first=traders.get(0),second=traders.get(1);int cash=c.cash();
        check(l.deposit(cook,6000)!=null&&l.deposit(first,5999)==null&&l.deposit(first,18000)==null&&l.quote(a,23000)==null);
        for(int i=0;i<4;i++){UUID p=traders.get(i);var q=l.deposit(p,6000);check(q!=null&&l.load(p,q,6000)&&!l.load(p,q,6000)&&l.lot(p)==2&&s.get(p,Canteen.PACKED_KEY)==2&&e.credits(p)==20);}
        check(l.stock()==8&&l.deposit(traders.get(4),6000)==null&&l.quote(a,22999)==null&&l.quote(a,6000)==null&&l.reclaim(first,23000)==null);
        check(l.quote(first,23000)==null); // owner already holds two portions
        var q=l.quote(a,23000);check(q!=null&&q.seller().equals(first)&&!l.buy(b,q,23000)&&l.buy(a,q,23000)&&!l.buy(a,q,23000));
        check(l.stock()==7&&l.lot(first)==1&&e.credits(first)==25&&e.credits(a)==14&&s.get(a,Canteen.PACKED_KEY)==1&&c.cash()==cash+1);
        var stale=l.quote(b,23000);var next=l.quote(a,23000);check(stale!=null&&next!=null&&l.buy(a,next,23000)&&!l.buy(b,stale,23000)&&l.quote(a,23000)==null);
        check(l.lot(first)==0&&e.credits(first)==30&&l.stock()==6&&l.deposit(first,6000)==null);
        // Re-open the ledger. The next FIFO owner can receive payment while
        // offline, and sales at 01:00 use prior-day real consignments.
        s=new ResidentStore(file);e=new ResidentEconomy(s);c=new Canteen(s,e);l=c.locker();
        var overnight=l.quote(b,25000);check(overnight!=null&&overnight.seller().equals(second)&&l.buy(b,overnight,25000));
        check(l.lot(second)==1&&e.credits(second)==25&&c.cash()==cash+3&&l.stock()==5);
        var take=l.reclaim(second,30000);check(take!=null&&l.withdraw(second,take,30000)&&!l.withdraw(second,take,30000)&&l.stock()==4&&s.get(second,Canteen.PACKED_KEY)==3&&e.credits(second)==25);
        // Daytime reclaim and reload do not generate credits or portions.
        var deposit=l.deposit(second,30000);check(deposit!=null&&l.load(second,deposit,30000)&&l.stock()==6&&l.lot(second)==2&&e.credits(second)==25);
        check(l.withdraw(second,l.reclaim(second,30000),30000)&&l.deposit(second,30000)==null);
        int portions=l.stock()+s.get(a,Canteen.PACKED_KEY)+s.get(b,Canteen.PACKED_KEY)+s.get(cook,Canteen.PACKED_KEY);
        for(UUID p:traders)portions+=s.get(p,Canteen.PACKED_KEY);
        check(portions==22&&l.stock()==4&&c.cash()==cash+3);
        // Cook stages actual goods; broker contributes no cash. No sale
        // before review, no self purchase, no payout on return.
        UUID broker=new UUID(2,4);check(s.transact(broker,Map.of(),Map.of("intro",3,"credits",20),Map.of(),Map.of())&&e.choose(broker,TRADER));
        check(l.load(cook,l.deposit(cook,30000),30000)&&l.mode(cook)==1&&l.stock()==6&&l.ready()==4);
        var approval=l.brokerQuote(broker,30000);check(approval!=null&&approval.seller().equals(cook)&&l.broker(broker,approval,30000)&&!l.broker(broker,approval,30000)&&e.credits(broker)==20&&l.mode(cook)==2&&l.ready()==6);
        // Earlier direct lots sell first. Remove those actual items during
        // the day, then independently exercise all three payment accounts.
        for(UUID p:traders)if(l.lot(p)>0)check(l.withdraw(p,l.reclaim(p,30000),30000));
        check(l.stock()==2&&l.quote(broker,47000)==null&&l.quote(cook,47000)==null);
        int ownerCash=e.credits(cook),brokerCash=e.credits(broker),buyerCash=e.credits(b),foodCash=c.cash();
        var brokered=l.quote(b,47000);check(brokered!=null&&brokered.broker().equals(broker)&&l.buy(b,brokered,47000)&&!l.buy(b,brokered,47000));
        check(e.credits(cook)==ownerCash+NightLocker.SELLER_PAY&&e.credits(broker)==brokerCash+NightLocker.COMMISSION&&e.credits(b)==buyerCash-NightLocker.PRICE&&c.cash()==foodCash&&l.stock()==1);
        s=new ResidentStore(file);e=new ResidentEconomy(s);c=new Canteen(s,e);l=c.locker();
        check(l.mode(cook)==2&&l.withdraw(cook,l.reclaim(cook,54000),54000)&&s.get(broker,"night_locker_broker_id")==0&&l.stock()==0&&e.credits(broker)==brokerCash+NightLocker.COMMISSION);
        Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_NIGHT_LOCKER_PASS checks="+checks);
    }
}
