package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;

/** Actual bottle transfers measure distinct demand. A lone user cannot
 * authorize repeated pressure cycles; public kits and labor remain funded. */
public final class HydraulicCycleTest{
    static int checks;
    static void check(boolean v){if(!v)throw new AssertionError("check "+(checks+1));checks++;}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-hydraulic-cycle"),file=dir.resolve("ledger");
        ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);UtilityService u=new UtilityService(s,e);
        UUID m=new UUID(1,1),supplier=new UUID(1,2),sys=new UUID(0,0);
        check(s.transact(m,Map.of(),Map.of("intro",3,"quota_day",20,"ordinary",3,"scrap",8,"component",4),Map.of(),Map.of("utility_cash",400))&&e.choose(m,MECHANIC));
        check(s.transact(supplier,Map.of(),Map.of("intro",3,"scrap",8,"component",4),Map.of(),Map.of())&&e.choose(supplier,RECOVERY));
        List<UUID> clients=new ArrayList<>();
        for(int i=0;i<24;i++){UUID p=new UUID(2,i+1);clients.add(p);check(s.transact(p,Map.of(),Map.of("intro",3,"bottle",i==0?100:8),Map.of(),Map.of()));}
        UUID single=clients.get(0);for(int i=0;i<20;i++)check(u.draw(single,0));
        check(u.drawClients(0)==1&&u.usedDraws(0)==20);
        var initial=u.pumpQuote(m,7000,20);check(initial!=null&&!initial.publicKit()&&u.servicePump(m,initial,7000,20)&&u.drawCapacity(0)==56);
        for(int i=20;i<44;i++)check(u.draw(single,0));
        check(u.drawClients(0)==1&&u.pumpQuote(m,8000,20)==null&&u.partsQuote(supplier,8000)==null);
        // Load a new ledger instance mid-day. The observed client count and
        // threshold survive; the remaining cycle work is still unavailable.
        s=new ResidentStore(file);e=new ResidentEconomy(s);u=new UtilityService(s,e);
        check(u.pumpCycles(0)==1&&u.drawClients(0)==1&&u.pumpQuote(m,8000,20)==null);
        // New day resets the distinct demand count. Each new cycle consumes
        // exactly one kit, and never credits a second mechanic for one stage.
        for(int i=0;i<20;i++)check(u.draw(clients.get(i),1));
        check(u.drawClients(1)==20&&u.pumpCycles(1)==0);
        for(int cycle=0;cycle<4;cycle++){
            int tick=31000+cycle*1200;
            var supply=u.partsQuote(supplier,tick);check(supply!=null&&supply.cycle()==cycle);
            check(u.supplyParts(supplier,supply,tick)&&!u.supplyParts(supplier,supply,tick)&&s.global("pump_parts_escrow")==10);
            var q=u.pumpQuote(m,tick,20);check(q!=null&&q.cycle()==cycle&&q.publicKit()&&!q.paidJob());
            check(u.servicePump(m,q,tick,20)&&!u.servicePump(m,q,tick,20)&&u.pumpCycles(1)==cycle+1&&u.drawCapacity(1)==32+24*(cycle+1));
            if(cycle<3)for(int j=0;j<24;j++)check(u.draw(clients.get(j),1));
        }
        for(int i=0;i<12;i++)check(u.draw(clients.get(i),1));
        check(u.usedDraws(1)==104&&u.drawCapacity(1)==128&&u.drawClients(1)==24&&u.pumpQuote(m,37000,20)==null&&u.partsQuote(supplier,37000)==null);
        check(e.credits(supplier)==120&&s.get(supplier,"scrap")==0&&s.get(supplier,"component")==0&&e.credits(m)==70&&s.global("utility_cash")==210);
        check(u.drawCapacity(2)==32&&u.drawClients(2)==0);
        // An old snapshot with only aux_pump_day must still represent one
        // completed cycle and cannot be interpreted as four fresh cycles.
        check(s.transact(sys,Map.of(),Map.of(),Map.of("aux_pump_cycles",4),Map.of("aux_pump_cycles",0)));
        s=new ResidentStore(file);e=new ResidentEconomy(s);u=new UtilityService(s,e);check(u.pumpCycles(1)==1&&u.drawCapacity(1)==56);
        Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_HYDRAULIC_CYCLES_PASS checks="+checks);
    }
}
