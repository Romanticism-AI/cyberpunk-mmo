package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;
public final class NightSupplyFallbackTest{
    static int checks;
    static void check(boolean ok){if(!ok)throw new AssertionError("check "+(checks+1));checks++;}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-food-fallback"),file=dir.resolve("ledger");
        ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Canteen c=new Canteen(s,e);NightSupply n=new NightSupply(s,e);
        UUID p=UUID.randomUUID();check(s.transact(p,Map.of(),Map.of("intro",3),Map.of(),Map.of())&&e.choose(p,LOGISTICS));
        check(n.npcPlan(15599)==null&&n.npcPlan(15600).destination().equals(NightSupply.PICKUP)&&!n.npcPickup(16799));
        // Player claim always wins over NPC. Expired lot can be recovered without another debit.
        check(n.pickup(p,n.quote(p,16000,20),16000,20)&&n.npcPlan(16800)==null&&!n.npcPickup(16800));
        var lot=n.custody(p);check(n.release(p,lot)&&n.npcPickup(16800)&&!n.npcPickup(16801));
        check(n.npcCarrying()&&n.npcPlan(17000).destination().equals(NightSupply.DESTINATION)&&n.quote(p,17000,20)==null);
        check(c.rations()==16&&c.waterStock()==2&&c.cash()==94&&NightSupply.escrow(s)==6&&!n.npcDeliver(17999));
        // Restart and expiry keep exact goods, not a duplicate or cash refund.
        s=new ResidentStore(file);e=new ResidentEconomy(s);c=new Canteen(s,e);n=new NightSupply(s,e);
        check(n.npcCarrying()&&n.npcPlan(18000).destination().equals(NightSupply.DESTINATION));
        n.expire(23000);check(!n.npcCarrying()&&NightSupply.escrow(s)==6&&c.nightRations()==0);
        check(n.npcPickup(40800)&&n.npcDeliver(42000)&&!n.npcDeliver(42001));
        check(c.rations()==16&&c.nightRations()==4&&c.waterStock()==2&&c.nightWater()==2&&c.cash()==94&&e.credits(p)==0&&NightSupply.escrow(s)==0);
        check(n.npcPlan(64800)==null&&!n.npcPickup(64800));
        // Fresh isolated shortage: small emergency lot, central reserve protected.
        check(s.transact(p,Map.of(),Map.of(),Map.of(),Map.of("rations",9,"drinking",3,"night_rations",0,"night_drinking",0)));
        check(n.npcPickup(64800)&&n.npcDeliver(66000));
        check(c.rations()==8&&c.waterStock()==2&&c.nightRations()==1&&c.nightWater()==1&&c.cash()==88);
        check(n.npcPlan(88800)==null);
        Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_NIGHT_FALLBACK_PASS checks="+checks);
    }
}
