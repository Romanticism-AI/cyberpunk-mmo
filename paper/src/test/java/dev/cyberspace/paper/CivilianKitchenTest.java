package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;
public final class CivilianKitchenTest{
    static int checks;
    static void check(boolean ok){if(!ok)throw new AssertionError("check "+(checks+1));checks++;}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-civilian-kitchen"),file=dir.resolve("ledger");
        ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Canteen c=new Canteen(s,e);
        UUID cook=UUID.randomUUID();check(s.transact(cook,Map.of(),Map.of("intro",3),Map.of(),Map.of("rations",0,"night_protein",4))&&e.choose(cook,COOK));
        check(!c.civilianCook(16799)&&c.reserve(cook,20,16800)&&!c.civilianCook(16900));
        check(c.cancel(cook,c.job(cook))&&c.civilianCook(16900)&&!c.offer(cook,20,16901));
        check(c.rations()==0&&c.protein()==2&&c.cash()==96&&!c.civilianCook(16999));
        s=new ResidentStore(file);e=new ResidentEconomy(s);c=new Canteen(s,e);
        check(c.civilianCook(17000)&&!c.civilianCook(17800)&&c.rations()==2&&c.batches(17000)==1&&e.credits(cook)==0);
        check(!c.civilianCook(21999)&&c.civilianCook(22000)&&c.nightProtein()==2&&c.cash()==92);
        // Unstaffed remainder of shift: expiry returns precisely the local input and wage.
        c.expire(23000);check(c.nightProtein()==4&&c.nightRations()==0&&c.cash()==96&&s.global("kitchen_reserved")==0);
        check(c.civilianCook(46000)&&c.civilianCook(46100)&&c.nightRations()==2&&c.nightProtein()==2&&c.cash()==92);
        check(!c.civilianCook(46800)&&e.credits(cook)==0&&e.professionalXp(cook)==0);
        // Incoming lot occupies capacity before arrival; cooking cannot strand it.
        check(s.transact(cook,Map.of(),Map.of(),Map.of(),Map.of("night_rations",8,"night_supply_phase",1,"night_supply_rations",4)));
        check(!c.offer(cook,21,66000));
        Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_CIVILIAN_KITCHEN_PASS checks="+checks);
    }
}
