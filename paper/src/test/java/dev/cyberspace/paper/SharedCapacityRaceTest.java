package dev.cyberspace.paper;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;
import static dev.cyberspace.paper.ResidentEconomy.Material.SCRAP;

/** Contended ledger transactions, not simulated client movement. The barrier
 * ensures that all actors start with the same observed stock/offer. */
public final class SharedCapacityRaceTest {
    static int checks;
    static void check(boolean ok){if(!ok)throw new AssertionError("check "+(checks+1));checks++;}
    @FunctionalInterface interface Attempt { boolean run(UUID id) throws Exception; }
    static List<UUID> race(List<UUID> actors,Attempt action)throws Exception{
        var pool=Executors.newFixedThreadPool(actors.size());var ready=new CountDownLatch(actors.size());var go=new CountDownLatch(1);
        try{
            Map<UUID,Future<Boolean>> futures=new LinkedHashMap<>();
            for(UUID id:actors)futures.put(id,pool.submit(()->{ready.countDown();if(!go.await(20,TimeUnit.SECONDS))throw new IllegalStateException("race barrier");return action.run(id);}));
            check(ready.await(20,TimeUnit.SECONDS));go.countDown();
            List<UUID> winners=new ArrayList<>();for(var f:futures.entrySet())if(f.getValue().get(20,TimeUnit.SECONDS))winners.add(f.getKey());
            return winners;
        }finally{go.countDown();pool.shutdownNow();check(pool.awaitTermination(20,TimeUnit.SECONDS));}
    }
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-capacity-race"),file=dir.resolve("ledger");
        ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);UtilityService u=new UtilityService(s,e);SewerFood sewer=new SewerFood(s,e);
        List<UUID> all=new ArrayList<>(),workers=new ArrayList<>(),mechanics=new ArrayList<>();
        // Controlled race fixture, unlike the earned-wallet population test:
        // all accounts have identical eligible inputs before each contention.
        for(int i=0;i<24;i++){
            UUID p=new UUID(24,i+1);all.add(p);(i<12?workers:mechanics).add(p);
            check(s.transact(p,Map.of(),Map.of("intro",3,"credits",100,"scrap",4,"component",2,"bottle",1),Map.of(),Map.of())&&e.choose(p,i<12?RECOVERY:MECHANIC));
        }
        UUID sys=new UUID(0,0);check(s.transact(sys,Map.of(),Map.of(),Map.of(),Map.of("draw_day",1,"draw_count",31,"market_scrap",29,"utility_cash",200)));
        List<UUID> draws=race(all,p->u.draw(p,0));
        check(draws.size()==1&&u.left(0)==0&&all.stream().mapToInt(p->s.get(p,"raw_water")).sum()==1&&all.stream().mapToInt(p->s.get(p,"bottle")).sum()==23);
        Map<UUID,ResidentEconomy.Quote> quotes=new HashMap<>();for(UUID p:all){var q=e.quote(p,SCRAP,false,false,1);check(q!=null);quotes.put(p,q);}
        int treasury=e.treasury();var sells=race(all,p->e.trade(p,quotes.get(p)));
        check(sells.size()==1&&e.stock(SCRAP)==30&&e.treasury()==treasury-SCRAP.bid()&&all.stream().mapToInt(p->s.get(p,"scrap")).sum()==95);
        check(sewer.admit(0,6000,50));int spawned=sewer.generation(0);
        var kills=race(all,p->sewer.hunt(p,0,spawned,6000,20));
        check(kills.size()==1&&sewer.respawn(0)==7200&&all.stream().mapToInt(p->s.get(p,"rat_body")).sum()==1);
        Map<UUID,UtilityService.PartsQuote> offers=new HashMap<>();for(UUID p:workers){var q=u.partsQuote(p,7000);check(q!=null);offers.put(p,q);}
        var suppliers=race(workers,p->u.supplyParts(p,offers.get(p),7000));
        check(suppliers.size()==1&&u.pumpKit()&&s.global("pump_parts_escrow")==10&&s.global("utility_cash")==160);
        Map<UUID,UtilityService.PumpQuote> repairs=new HashMap<>();for(UUID p:mechanics){var q=u.pumpQuote(p,7100,20);check(q!=null&&q.publicKit());repairs.put(p,q);}
        var serviced=race(mechanics,p->u.servicePump(p,repairs.get(p),7100,20));
        check(serviced.size()==1&&!u.pumpKit()&&s.global("pump_parts_escrow")==0&&u.left(0)==24&&s.global("utility_cash")==160);
        check(all.stream().mapToInt(e::credits).sum()==2400+SCRAP.bid()+40);
        check(all.stream().mapToInt(p->s.get(p,"scrap")).sum()==93&&all.stream().mapToInt(p->s.get(p,"component")).sum()==47);
        ResidentStore loaded=new ResidentStore(file);ResidentEconomy restored=new ResidentEconomy(loaded);UtilityService utility=new UtilityService(loaded,restored);
        check(utility.left(0)==24&&!utility.pumpKit()&&restored.stock(SCRAP)==30&&loaded.global("pump_parts_escrow")==0&&all.stream().mapToInt(restored::credits).sum()==2400+SCRAP.bid()+40);
        check(!utility.servicePump(serviced.get(0),repairs.get(serviced.get(0)),7101,20));
        Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_SHARED_CAPACITY_RACE_PASS participants=24 races=5 checks="+checks);
    }
}
