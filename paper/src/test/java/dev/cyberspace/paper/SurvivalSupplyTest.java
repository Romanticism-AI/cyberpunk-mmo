package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.paper.ResidentEconomy.Material.SCRAP;
public final class SurvivalSupplyTest{
    static int checks;static long now=1000;
    static void check(boolean ok){if(!ok)throw new AssertionError("check "+(checks+1));checks++;}
    static void gather(ResidentEconomy e,UUID p,int amount,int realDay)throws Exception{
        for(int i=0;e.count(p,SCRAP,false)<amount&&i<20;i++){
            check(e.recover(p,SCRAP,"0",now,0,realDay)>0);now+=180000;
        }
        check(e.count(p,SCRAP,false)>=amount);
    }
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-survival-supply"),file=dir.resolve("ledger");
        ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Canteen c=new Canteen(s,e);UtilityService u=new UtilityService(s,e);
        List<UUID> ids=List.of(new UUID(1,1),new UUID(1,2),new UUID(1,3));
        int realDay=20,drinks=0;
        for(UUID p:ids){
            check(e.start(p));gather(e,p,2,realDay);check(e.favor(p,realDay)&&e.claim(p)&&e.choose(p,ResidentEconomy.Career.RECOVERY));
            // First relief only needs water, not a meal. It opens reuse at no extra import cost.
            c.advance(p,60,0);var q=c.quote(p,Canteen.Purchase.RELIEF,0);
            check(q!=null&&q.drink()&&!q.food()&&q.returnBottle()&&c.consume(p,q,0)&&!c.consume(p,q,0));
            check(s.get(p,"bottle")==1);
        }
        check(c.rations()==20&&c.waterStock()==1&&c.cash()==100);
        // Three residents, three active district days, identical walking time,
        // genuine salvage income, no free currency or test grants.
        for(int day=0;day<3;day++){
            for(UUID p:ids){
                gather(e,p,3,realDay);var sale=e.quote(p,SCRAP,false,false,3);
                check(sale!=null&&e.trade(p,sale));
            }
            int start=u.left(day);
            for(int minute=0;minute<20;minute++){
                for(UUID p:ids){
                    c.advance(p,60,0);
                    if(c.needs(p).thirst()<=12){
                        int balance=e.credits(p),fee=u.fee();
                        check(u.draw(p,day)&&u.filter(p,fee)&&c.drinkBottle(p,false,0,0).consumed());
                        check(e.credits(p)==balance-fee&&s.get(p,"bottle")==1&&s.get(p,"raw_water")==0&&s.get(p,"clean_water")==0);
                        drinks++;
                    }
                    check(c.needs(p).thirst()>=12);
                }
            }
            check(start-u.left(day)<=12&&start-u.left(day)>=9);
            check(e.export(day)&&c.restock(day)&&!c.restock(day));
            // A real restart must preserve containers, supply and needs.
            s=new ResidentStore(file);e=new ResidentEconomy(s);c=new Canteen(s,e);u=new UtilityService(s,e);
            for(UUID p:ids)check(s.get(p,"bottle")==1&&e.credits(p)>=0);
        }
        // Separate edge-case fixtures: partial relief without drinking stock,
        // and a full pack with a nonempty stack of water.
        UUID poor=new UUID(2,1),full=new UUID(2,2);
        check(s.transact(poor,Map.of(),Map.of(),Map.of(),Map.of("drinking",0)));
        c.advance(poor,60,60);var partial=c.quote(poor,Canteen.Purchase.RELIEF,3);
        check(partial!=null&&partial.food()&&!partial.drink()&&c.consume(poor,partial,3)&&c.waterStock()==0);
        Map<String,Integer> items=new HashMap<>(Map.of("clean_water",2));
        for(String key:ResidentEconomy.EXTRA)if(!Set.of("clean_water","bottle","raw_water").contains(key)&&items.size()<9)items.put(key,1);
        check(s.transact(full,Map.of(),items,Map.of(),Map.of())&&e.used(full)==9);
        c.advance(full,60,60);
        check(c.drinkBottle(full,false,0,0).consumed()&&s.get(full,"clean_water")==1&&s.get(full,"bottle")==0&&c.needs(full).thirst()==20);
        Files.delete(file);Files.delete(dir);
        System.out.println("ND_PAPER_SURVIVAL_SUPPLY_PASS checks="+checks+" resident_days=9 filtered_drinks="+drinks);
    }
}
