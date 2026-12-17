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
        Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_NIGHT_KITCHEN_PASS checks="+checks);
    }
}
