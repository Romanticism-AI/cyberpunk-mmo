package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;
public final class PumpFreightTest {
    static int checks;
    static void check(boolean ok){if(!ok)throw new AssertionError("check "+(checks+1));checks++;}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-pump-freight"),file=dir.resolve("ledger");
        ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);UtilityService u=new UtilityService(s,e);
        UUID sys=new UUID(0,0),trader=new UUID(1,1),broker2=new UUID(1,2),a=new UUID(1,3),b=new UUID(1,4),m=new UUID(1,5),r=new UUID(1,6);
        check(s.transact(sys,Map.of(),Map.of(),Map.of(),Map.of("market_scrap",28,"market_component",10,"utility_cash",500)));
        var roles=Map.of(trader,TRADER,broker2,TRADER,a,LOGISTICS,b,LOGISTICS,m,MECHANIC,r,RECOVERY);
        for(var entry:roles.entrySet()){UUID p=entry.getKey();check(s.transact(p,Map.of(),Map.of("intro",3,"scrap",2,"component",1),Map.of(),Map.of())&&e.choose(p,entry.getValue()));}
        var f=u.freight();check(f.order(trader,6000)==null&&f.quote(a,6000)==null);
        for(int i=1;i<=26;i++){
            UUID p=new UUID(2,i);check(s.transact(p,Map.of(),Map.of("intro",3,"bottle",1),Map.of(),Map.of())&&u.draw(p,0));
            if(i==25)check(f.order(trader,6000)==null);
        }
        int before=e.treasury(),cash=s.global("utility_cash");
        check(f.order(trader,5999)==null&&f.order(trader,17400)==null&&f.order(r,6000)==null&&f.order(a,6000)==null);
        var order=f.order(trader,6000);check(order!=null&&!f.procure(broker2,order,6000)&&f.procure(trader,order,6000)&&!f.procure(trader,order,6000));
        check(f.pending()&&f.count(0)==1&&e.stock(ResidentEconomy.Material.SCRAP)==26&&e.stock(ResidentEconomy.Material.COMPONENT)==9&&e.treasury()==before+PumpFreight.VALUE&&s.global("utility_cash")==cash-PumpFreight.TOTAL&&e.credits(trader)==PumpFreight.BROKER&&s.global("pump_freight_escrow")==PumpFreight.COURIER+UtilityService.PUMP_LABOR);
        var offer=f.quote(a,6000);check(offer!=null&&f.pickup(a,offer,6000)&&!f.pickup(b,offer,6000)&&f.quote(b,6000)==null);
        var lot=f.custody(a);
        check(lot!=null&&!f.deliver(a,lot,6599)&&!f.deliver(b,lot,6600)&&!e.ordinaryAvailable(a,42)&&e.surplus().quote(a,6600)==null&&new NightSupply(s,e).quote(a,12000,42)==null&&u.waste().quote(a,6600)==null);
        // Direct original procurement remains permitted during transit;
        // its existing ready kit must not be overwritten at delivery.
        var direct=u.partsQuote(r,6600);check(direct!=null&&u.supplyParts(r,direct,6600)&&!f.deliver(a,lot,6600));
        var install=u.pumpQuote(m,6600,42);check(install!=null&&install.publicKit()&&u.servicePump(m,install,6600,42));
        check(f.release(a,lot)&&!f.release(a,lot)&&e.credits(a)==0&&f.pending()&&f.quote(b,6700)!=null);
        check(f.pickup(b,f.quote(b,6700),6700));var next=f.custody(b);
        s=new ResidentStore(file);e=new ResidentEconomy(s);u=new UtilityService(s,e);f=u.freight();
        check(next.equals(f.custody(b))&&!f.deliver(b,lot,7300)&&f.deliver(b,next,7300)&&!f.deliver(b,next,7301));
        check(!f.pending()&&u.pumpKit()&&s.global("pump_parts_escrow")==UtilityService.PUMP_LABOR&&s.global("pump_freight_escrow")==0&&e.credits(b)==PumpFreight.COURIER&&e.credits(trader)==PumpFreight.BROKER&&e.completedJobs(b)==0&&e.xp(b)==0);
        // Observe a later cycle with real-day counter retained. A different
        // broker may procure a second lot, but not re-use the first's turn.
        check(s.transact(sys,Map.of(),Map.of(),Map.of("draw_count",26),Map.of("draw_count",46)));
        check(u.servicePump(m,u.pumpQuote(m,7400,42),7400,42));
        check(s.transact(sys,Map.of(),Map.of(),Map.of("draw_count",46),Map.of("draw_count",70)));
        check(f.order(trader,8000)==null&&f.order(broker2,8000)!=null&&f.procure(broker2,f.order(broker2,8000),8000));
        check(f.quote(b,8000)==null&&f.pickup(a,f.quote(a,8000),8000));
        var expired=f.custody(a);f.expire(expired.due());
        check(f.custody(a)==null&&f.pending()&&e.credits(a)==0&&f.count(0)==2&&e.credits(broker2)==PumpFreight.BROKER&&s.global("pump_freight_escrow")==PumpFreight.COURIER+UtilityService.PUMP_LABOR);
        check(f.quote(b,30000)!=null&&f.pickup(b,f.quote(b,30000),30000)&&f.deliver(b,f.custody(b),30600));
        check(u.pumpKit()&&e.credits(b)==2*PumpFreight.COURIER&&!f.pending()&&s.global("pump_freight_escrow")==0&&e.stock(ResidentEconomy.Material.SCRAP)==24&&e.stock(ResidentEconomy.Material.COMPONENT)==8);
        // Previous-day unique demand is retained only for the next active day.
        Path history=dir.resolve("history");s=new ResidentStore(history);e=new ResidentEconomy(s);u=new UtilityService(s,e);
        check(s.transact(trader,Map.of(),Map.of("intro",3,"career",TRADER.ordinal()+1),Map.of(),Map.of("market_scrap",28,"market_component",10,"utility_cash",500)));
        for(int i=1;i<=26;i++){UUID p=new UUID(3,i);check(s.transact(p,Map.of(),Map.of("intro",3,"bottle",2),Map.of(),Map.of())&&u.draw(p,0));}
        check(s.global("pump_high_demand_day")==1&&u.freight().recentDemand(1)&&!u.freight().recentDemand(2));
        for(int i=1;i<=7;i++)check(u.draw(new UUID(3,i),1));
        check(u.freight().order(trader,30000)==null&&u.draw(new UUID(3,8),1));
        check(u.freight().order(trader,30000)!=null&&u.freight().order(trader,54000)==null&&u.usedDraws(1)==8);
        Files.delete(history);Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_PUMP_FREIGHT_PASS checks="+checks);
    }
}
