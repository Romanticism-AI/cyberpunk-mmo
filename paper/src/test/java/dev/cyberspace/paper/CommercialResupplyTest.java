package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;
import static dev.cyberspace.paper.ResidentEconomy.Material.SCRAP;
public final class CommercialResupplyTest{
    static int checks;
    static void check(boolean ok){if(!ok)throw new AssertionError("check "+(checks+1));checks++;}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-commercial-resupply"),file=dir.resolve("ledger");
        ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Canteen c=new Canteen(s,e);
        UUID cook=new UUID(1,1),poor=new UUID(1,2),trader=new UUID(1,3),a=new UUID(1,4),b=new UUID(1,5),sys=new UUID(0,0);
        check(s.transact(cook,Map.of(),Map.of("intro",3,Canteen.PACKED_KEY,6),Map.of(),Map.of("rations",8,"night_rations",3,"food_cash",100))&&e.choose(cook,COOK));
        check(s.transact(poor,Map.of(),Map.of("intro",3,"scrap",3),Map.of(),Map.of())&&e.choose(poor,RECOVERY));
        check(s.transact(trader,Map.of(),Map.of("intro",3,"scrap",8,Canteen.PACKED_KEY,2),Map.of(),Map.of())&&e.choose(trader,TRADER));
        var q=c.rationSupply(cook,7000,false);check(q!=null&&!c.supplyRations(trader,q,7000,false)&&!c.supplyRations(cook,q,7000,true));
        check(c.supplyRations(cook,q,7000,false)&&!c.supplyRations(cook,q,7001,false)&&c.rations()==10&&c.cash()==90&&e.credits(cook)==10&&s.get(cook,Canteen.PACKED_KEY)==4);
        check(c.rationSupply(cook,7000,false)==null);
        c.advance(poor,60,60);var barter=c.mealBarter(poor,7000,false);
        check(barter!=null&&!c.barterMeal(trader,barter,7000,false)&&c.barterMeal(poor,barter,7000,false)&&!c.barterMeal(poor,barter,7001,false));
        c.advance(poor,60,60);check(c.barterMeal(poor,c.mealBarter(poor,7000,false),7000,false));
        c.advance(poor,60,60);check(c.mealBarter(poor,7000,false)==null&&c.rations()==8&&s.get(poor,"scrap")==1&&e.credits(poor)==0&&c.cash()==90);
        var night=c.rationSupply(cook,18000,true);check(night!=null&&c.supplyRations(cook,night,18000,true)&&c.nightRations()==5&&c.cash()==80&&e.credits(cook)==20);
        s=new ResidentStore(file);e=new ResidentEconomy(s);c=new Canteen(s,e);check(c.mealBarter(poor,18000,true)==null&&c.barterMeal(poor,c.mealBarter(poor,30000,false),30000,false)&&c.rations()==7&&s.get(poor,"scrap")==0);
        check(s.transact(sys,Map.of(),Map.of(),Map.of("food_cash",80,"rations",7),Map.of("food_cash",39)));
        check(c.rationSupply(cook,30000,false)==null&&c.cash()==39);
        // One further invoice per high-saturation day, distinct carrier.
        check(s.transact(a,Map.of(),Map.of("intro",3),Map.of(),Map.of("market_scrap",30))&&e.choose(a,LOGISTICS));
        check(s.transact(b,Map.of(),Map.of("intro",3),Map.of(),Map.of())&&e.choose(b,LOGISTICS));
        var f=e.surplus();var one=f.quote(a,6000);check(one!=null&&f.pickup(a,one,6000)&&f.deliver(a,f.custody(a),6900)&&f.completed(0)==1&&e.stock(SCRAP)==22);
        check(f.quote(b,7000)==null&&f.quote(a,7000)==null);
        check(e.trade(trader,e.quote(trader,SCRAP,false,false,3))&&e.trade(trader,e.quote(trader,SCRAP,false,false,1))&&e.stock(SCRAP)==26);
        check(f.quote(a,7000)==null&&f.quote(b,7000).wage()==18&&f.pickup(b,f.quote(b,7000),7000));
        var reserved=f.custody(b);
        check(reserved.wage()==18&&f.release(b,reserved)&&e.credits(b)==0&&e.stock(SCRAP)==26);
        check(f.pickup(b,f.quote(b,7001),7001));
        s=new ResidentStore(file);e=new ResidentEconomy(s);f=e.surplus();
        var persisted=f.custody(b);
        check(persisted.wage()==18&&!f.deliver(b,new SurplusFreight.Lot(persisted.serial(),persisted.ready(),persisted.due(),persisted.day(),12),7901));
        check(f.deliver(b,persisted,7901)&&f.completed(0)==2&&e.stock(SCRAP)==18&&e.credits(a)==12&&e.credits(b)==18&&f.quote(a,8000)==null&&f.quote(b,8000)==null);
        Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_COMMERCIAL_RESUPPLY_PASS checks="+checks);
    }
}
