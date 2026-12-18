package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;
public final class NightSupplyTest{
 static int checks;
 static void check(boolean ok){if(!ok)throw new AssertionError("check "+(checks+1));checks++;}
 public static void main(String[] args)throws Exception{
    Path dir=Files.createTempDirectory("nd-night-supply"),file=dir.resolve("ledger");
    ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Canteen c=new Canteen(s,e);NightSupply supply=new NightSupply(s,e);
    UUID a=UUID.randomUUID(),b=UUID.randomUUID();
    for(UUID p:List.of(a,b))check(s.transact(p,Map.of(),Map.of("intro",3),Map.of(),Map.of())&&e.choose(p,LOGISTICS));
    check(supply.quote(a,Integer.MAX_VALUE-6000,20)==null&&supply.quote(a,11999,20)==null&&c.nightRations()==0&&c.nightWater()==0);
    var offer=supply.quote(a,12000,20);check(offer!=null&&offer.rations()==4&&offer.water()==2&&supply.pickup(a,offer,12000,20));
    var lot=supply.custody(a);check(lot!=null&&c.rations()==16&&c.waterStock()==2&&c.cash()==94&&NightSupply.escrow(s)==6&&!e.ordinaryAvailable(a,20));
    check(e.deliveryOffer(a,20)==0&&!e.reserveDelivery(a,4,20,13000));
    check(!supply.deliver(a,lot,12000+NightSupply.TRAVEL-1,20)&&!supply.deliver(b,lot,18000,20)&&supply.quote(b,13000,20)==null);
    check(supply.release(a,lot)&&!supply.release(a,lot)&&e.ordinaryAvailable(a,20));
    check(c.rations()==16&&c.waterStock()==2&&c.cash()==94);
    check(supply.pickup(b,supply.quote(b,13000,20),13000,20));
    var second=supply.custody(b);check(second.serial()!=lot.serial());
    // Restart during transit; no second reservation or reward.
    s=new ResidentStore(file);e=new ResidentEconomy(s);c=new Canteen(s,e);supply=new NightSupply(s,e);
    check(supply.custody(b).equals(second)&&!supply.deliver(b,lot,18000,20));
    check(supply.deliver(b,second,13000+NightSupply.TRAVEL,20)&&!supply.deliver(b,second,18001,20));
    check(c.nightQuote(b,Canteen.Purchase.RATION,13000+NightSupply.TRAVEL)==null);
    check(c.nightRations()==4&&c.nightWater()==2&&c.rations()==16&&c.waterStock()==2&&e.credits(b)==6&&e.remaining(b,20)==2&&NightSupply.escrow(s)==0);
    check(supply.quote(a,17999,20)==null);
    c.advance(b,60,60);var relief=c.nightQuote(b,Canteen.Purchase.RELIEF,18000);
    check(relief!=null&&!c.consume(b,relief,0)&&c.consumeNight(b,relief,18000)&&c.nightRations()==3&&c.nightWater()==1&&c.rations()==16&&c.waterStock()==2);
    check(supply.pickup(a,supply.quote(a,36000,21),36000,21));var overdue=supply.custody(a);
    supply.expire(overdue.deadline());check(supply.custody(a)==null&&NightSupply.escrow(s)==6&&e.credits(a)==0);
    check(supply.pickup(b,supply.quote(b,60000,22),60000,22)&&supply.deliver(b,supply.custody(b),66000,22));
    check(c.rations()+c.nightRations()==19&&c.waterStock()+c.nightWater()==3&&e.credits(b)==12&&c.cash()==88);
    
    // After the ordinary real-day quota is exhausted, a real sealed lot
    // still pays transport labor, but never drops XP, new merit or a job.
    check(s.transact(a,Map.of(),Map.of("quota_day",22,"ordinary",3),Map.of(),Map.of("rations",12,"night_rations",0,"drinking",4,"night_drinking",0)));
    int xp=e.xp(a),px=e.professionalXp(a),jobs=e.completedJobs(a),balance=e.credits(a);
    var extra=supply.quote(a,84000,22);check(extra!=null&&supply.pickup(a,extra,84000,22));
    var third=supply.custody(a);check(supply.deliver(a,third,90000,22)&&!supply.deliver(a,third,90001,22));
    check(e.credits(a)==balance+6&&e.xp(a)==xp&&e.professionalXp(a)==px&&e.completedJobs(a)==jobs&&e.remaining(a,22)==0&&c.rations()==8&&c.nightRations()==4&&c.waterStock()==2&&c.nightWater()==2);
    Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_NIGHT_SUPPLY_PASS checks="+checks);
 }
}
