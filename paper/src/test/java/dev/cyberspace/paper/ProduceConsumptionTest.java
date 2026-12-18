package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.paper.ResidentEconomy.Material.SCRAP;
public final class ProduceConsumptionTest{
    static int checks;
    static void check(boolean v){if(!v)throw new AssertionError("check "+(checks+1));checks++;}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-produce"),file=dir.resolve("ledger");
        UUID p=UUID.randomUUID();ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);
        Canteen c=new Canteen(s,e);UtilityService u=new UtilityService(s,e);
        check(e.start(p));
        long now=1000;while(e.count(p,SCRAP,false)<2){check(e.recover(p,SCRAP,"0",now,0,20)>0);now+=180000;}
        check(e.favor(p,20)&&e.claim(p)&&e.choose(p,ResidentEconomy.Career.COOK));
        while(e.count(p,SCRAP,false)<3){check(e.recover(p,SCRAP,"0",now,0,20)>0);now+=180000;}
        check(e.trade(p,e.quote(p,SCRAP,false,false,3))&&u.buyKit(p,u.packs(),e.credits(p))&&u.draw(p,0)&&u.filter(p,u.fee()));
        check(u.plant(p,0,6000,false,99));
        var plot=u.plot(0);check(u.harvest(p,0,plot,10800,20)&&s.get(p,"beet1")==3);
        check(!c.eatProduce(p,1)&&!c.eatProduce(p,0)&&!c.eatProduce(p,4));
        c.advance(p,60,60);c.advance(p,60,60);c.advance(p,60,60);
        int hunger=c.needs(p).hunger(),thirst=c.needs(p).thirst(),balance=e.credits(p),xp=e.xp(p),profession=e.professionalXp(p),cash=c.cash(),rations=c.rations();
        check(!c.eatProduce(p,2)&&c.eatProduce(p,1)&&s.get(p,"beet1")==2&&c.needs(p).hunger()==Math.min(20,hunger+2));
        check(c.needs(p).thirst()==thirst&&c.needs(p).foodTime()==0&&e.credits(p)==balance&&e.xp(p)==xp&&e.professionalXp(p)==profession&&c.cash()==cash&&c.rations()==rations);
        ResidentStore loaded=new ResidentStore(file);ResidentEconomy ee=new ResidentEconomy(loaded);Canteen cc=new Canteen(loaded,ee);
        check(loaded.get(p,"beet1")==2&&cc.needs(p).equals(c.needs(p)));
        check(cc.eatProduce(p,1)&&!cc.eatProduce(p,1)&&loaded.get(p,"beet1")==1&&cc.needs(p).hunger()==20);
        Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_PRODUCE_CONSUMPTION_PASS checks="+checks);
    }
}
