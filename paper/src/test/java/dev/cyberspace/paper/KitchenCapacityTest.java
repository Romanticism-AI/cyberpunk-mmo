package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;
public final class KitchenCapacityTest {
    static int checks;
    static void check(boolean ok){if(!ok)throw new AssertionError("check "+(checks+1));checks++;}
    static void resident(ResidentStore s,ResidentEconomy e,UUID p,ResidentEconomy.Career role)throws Exception{
        check(s.transact(p,Map.of(),Map.of("intro",3),Map.of(),Map.of())&&e.choose(p,role));
    }
    static void batch(Canteen c,UUID p,int day,int tick)throws Exception{
        check(c.offer(p,day,tick)&&c.reserve(p,day,tick));var j=c.job(p);
        check(!c.finish(p,j,day,j.ready()-1)&&c.finish(p,j,day,j.ready())&&!c.finish(p,j,day,j.ready()+1));
    }
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-kitchen-capacity"),file=dir.resolve("ledger");
        ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Canteen c=new Canteen(s,e);SewerFood sewer=new SewerFood(s,e);
        UUID a=UUID.randomUUID(),b=UUID.randomUUID(),hunter=UUID.randomUUID();
        resident(s,e,a,COOK);resident(s,e,b,COOK);resident(s,e,hunter,RECOVERY);
        // Explicit shortage fixture; all subsequent protein and wage transfers
        // use real domain actions, not injected stock.
        check(s.transact(a,Map.of(),Map.of(),Map.of(),Map.of("rations",0)));
        for(int i=0;i<6;i++){
            int slot=i%sewer.cap(),tick=1000+i*1200;
            check(sewer.admit(slot,tick,0)&&sewer.hunt(hunter,slot,sewer.generation(slot),tick,20));
            var sale=sewer.quote(hunter);check(sale!=null&&sewer.sell(hunter,sale,20));
        }
        int cash=c.cash();
        for(int i=0;i<8;i++)check(sewer.process(6000+i*100));
        for(int i=0;i<4;i++)check(sewer.process(12000+i*100));
        check(c.protein()==10&&sewer.pantry()==0&&sewer.raw()==0&&c.cash()==cash-6);
        // New district day: no quota reset from merely advancing its clock.
        int base=30000,day=20;cash=c.cash();
        batch(c,a,day,base);
        check(c.rations()==2&&c.batches(base)==1&&!c.offer(b,day,base+200)&&!c.offer(hunter,day,base+900));
        check(c.reserve(b,day,base+900));
        var held=c.job(b);check(!c.reserve(a,day,base+901));
        check(c.cancel(b,held)&&c.protein()==8&&c.cash()==cash-4);
        batch(c,b,day,base+1000);
        // Restart mid-shift must preserve the production count and cooldown.
        s=new ResidentStore(file);e=new ResidentEconomy(s);c=new Canteen(s,e);
        check(c.batches(base+1200)==2&&!c.offer(a,day,base+1200));
        batch(c,a,day,base+2000);
        check(c.rations()==6&&c.batches(base+3000)==3&&!c.offer(b,day,base+3000));
        check(c.protein()==4&&c.cash()==cash-12&&e.credits(a)==8&&e.credits(b)==4);
        batch(c,b,day,base+6000);
        check(c.rations()==8&&c.batches(base+6000)==1);
        batch(c,a,day,base+7000);
        check(c.rations()==10&&c.protein()==0&&c.cash()==cash-20&&e.remaining(a,day)==0&&e.remaining(b,day)==1);
        check(!c.offer(b,day,base+8000)&&!c.offer(b,day,base+12000));
        Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_KITCHEN_CAPACITY_PASS checks="+checks+" batches=5 rations=10");
    }
}
