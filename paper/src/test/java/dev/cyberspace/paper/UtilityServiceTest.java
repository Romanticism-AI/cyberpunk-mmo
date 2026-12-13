package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
public final class UtilityServiceTest{
    static int checks;static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-utility"),file=dir.resolve("ledger");UUID a=UUID.randomUUID(),b=UUID.randomUUID();
        ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Canteen c=new Canteen(s,e);UtilityService u=new UtilityService(s,e);
        check(!u.draw(a,0)&&!u.filter(a,4)&&!u.serum(a,20));
        // Test fixture funds and completed intro, not a gameplay faucet.
        check(s.transact(a,Map.of(),Map.of("intro",3,"credits",50,"rat_dung",1),Map.of(),Map.of()));
        check(e.choose(a,ResidentEconomy.Career.CHEMIST)&&u.buyKit(a,4,50)&&!u.buyKit(a,4,50)&&u.packs()==3);
        check(u.draw(a,0)&&!u.draw(a,0)&&u.left(0)==31&&u.count(a,"raw_water")==1);
        check(u.filter(a,4)&&!u.filter(a,4)&&u.training(a)==1&&e.credits(a)==44);
        check(u.serum(a,20)&&!u.serum(a,20)&&u.training(a)==3&&e.professionalXp(a)>0);
        check(u.buyKit(a,3,44)&&u.draw(a,0)&&u.filter(a,4));
        check(u.plant(a,0,6000,true,99)&&!u.plant(a,0,6000,false,99)&&u.count(a,"bottle")==2);
        var plot=u.plot(0);check(plot.grade()==1&&!u.harvest(b,0,plot,10800,20)&&!u.harvest(a,0,plot,10799,20));
        ResidentStore loaded=new ResidentStore(file);ResidentEconomy ee=new ResidentEconomy(loaded);Canteen cc=new Canteen(loaded,ee);UtilityService uu=new UtilityService(loaded,ee);
        check(uu.owns(a,0,plot)&&uu.harvest(a,0,plot,10800,20)&&!uu.harvest(a,0,plot,10801,20)&&uu.count(a,"beet1")==3);
        var quote=uu.quote(a,1);check(quote!=null&&uu.sellFresh(a,quote)&&!uu.sellFresh(a,quote)&&uu.freshRaw()==1);
        check(uu.prepareFresh(12000)&&!uu.prepareFresh(12001)&&uu.freshMeal()==1);
        cc.advance(a,60,60);var meal=cc.quote(a,Canteen.Purchase.FRESH,0);check(meal!=null&&cc.consume(a,meal,0)&&!cc.consume(a,meal,0)&&uu.freshMeal()==0);
        check(uu.draw(a,0));var drink=cc.drinkBottle(a,true,0,0);
        check(drink.consumed()&&drink.sick()&&drink.poison()&&cc.needs(a).thirst()==15);
        check(uu.draw(a,0)&&uu.filter(a,4)&&cc.drinkBottle(a,false,0,0).consumed()&&cc.needs(a).thirst()==20);
        check(uu.restock(0)&&!uu.restock(0)&&uu.packs()==4);
        Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_UTILITY_PASS checks="+checks);
    }
}
