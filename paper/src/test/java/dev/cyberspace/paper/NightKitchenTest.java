package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;
public final class NightKitchenTest{
    static int checks;
    static void check(boolean ok){if(!ok)throw new AssertionError("check "+(checks+1));checks++;}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-night-food"),file=dir.resolve("ledger");
        ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Canteen c=new Canteen(s,e);
        UUID cook=UUID.randomUUID(),other=UUID.randomUUID();
        check(s.transact(cook,Map.of(),Map.of("intro",3,"credits",20),Map.of(),Map.of())&&e.choose(cook,COOK));
        check(s.transact(other,Map.of(),Map.of("intro",3,"credits",20),Map.of(),Map.of())&&e.choose(other,RECOVERY));
        c.advance(other,60,60);
        check(c.nightQuote(other,Canteen.Purchase.WATER,17999)==null&&c.nightQuote(other,Canteen.Purchase.FRESH,18000)==null);
        var water=c.nightQuote(other,Canteen.Purchase.WATER,18000);
        check(water!=null&&!c.consumeNight(other,water,23000)&&c.consumeNight(other,water,18000)&&!c.consumeNight(other,water,18001));
        check(c.waterStock()==3&&e.credits(other)==13&&s.get(other,"bottle")==1&&c.needs(other).thirst()==20);
        check(!c.offer(cook,20,18000)); // no premium or surplus production
        check(s.transact(cook,Map.of(),Map.of(),Map.of(),Map.of("rations",2)));
        check(!c.offer(other,20,18000)&&c.offer(cook,20,18000)&&c.reserve(cook,20,18000));
        var j=c.job(cook);check(j.due()<=23000&&c.finish(cook,j,20,j.ready())&&c.rations()==4);
        check(e.credits(cook)==24&&c.protein()==2&&!c.offer(cook,20,18101));
        check(c.reserve(cook,20,22000));j=c.job(cook);check(j.due()==23000&&!c.finish(cook,j,20,23000));
        c.expire(23000);check(c.job(cook)==null&&c.protein()==2&&c.rations()==4&&e.credits(cook)==24);
        check(!c.offer(cook,20,23000)&&!c.offer(cook,20,23999));
        // The next night receives actual hunted supplies, which the same
        // bounded processing line converts before a cook claims a batch.
        SewerFood sewer=new SewerFood(s,e);UrbanServices urban=new UrbanServices(s,e);
        int night=42000;
        for(int slot=0;slot<2;slot++)check(sewer.admit(slot,night-200,0)&&sewer.hunt(other,slot,sewer.generation(slot),night-200,21));
        int cash=c.cash(),before=e.credits(other);
        var delivery=urban.quote(other,UrbanServices.Kind.FOOD,night,21);
        check(delivery!=null&&urban.settle(other,delivery,night,21)&&!urban.settle(other,delivery,night,21));
        check(sewer.pantry()==2&&e.credits(other)==before+12&&c.cash()==cash-12);
        for(int step=0;step<4;step++)check(sewer.process(night+100*step));
        check(sewer.pantry()==0&&sewer.raw()==0&&c.protein()==4&&c.cash()==cash-14);
        check(c.reserve(cook,21,night+500));var fresh=c.job(cook);
        check(c.finish(cook,fresh,21,fresh.ready())&&c.rations()==6&&c.protein()==2&&c.cash()==cash-18);
        Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_NIGHT_KITCHEN_PASS checks="+checks);
    }
}
