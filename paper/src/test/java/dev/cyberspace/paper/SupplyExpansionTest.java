package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;
/** Controlled material fixture; actual repair, extraction, filtration and
 * private prep settle against the ledger and survive restart. */
public final class SupplyExpansionTest{
    static int checks;
    static void check(boolean b){if(!b)throw new AssertionError("check "+(checks+1));checks++;}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-supply-expansion"),file=dir.resolve("ledger");
        ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Canteen c=new Canteen(s,e);UtilityService u=new UtilityService(s,e);
        UUID m=new UUID(1,1),cook=new UUID(1,2),other=new UUID(1,3);
        check(s.transact(m,Map.of(),Map.of("intro",3,"credits",20,"scrap",4,"component",2),Map.of(),Map.of())&&e.choose(m,MECHANIC));
        check(s.transact(cook,Map.of(),Map.of("intro",3,"credits",100,"rat_body",6,"bottle",1),Map.of(),Map.of())&&e.choose(cook,COOK));
        check(s.transact(other,Map.of(),Map.of("intro",3,"credits",100,"rat_body",2),Map.of(),Map.of())&&e.choose(other,RECOVERY));
        check(u.drawCapacity(0)==32&&u.pumpQuote(m,7000,20)==null);
        for(int i=0;i<20;i++){
            c.advance(cook,60,60);check(u.draw(cook,0)&&u.filter(cook,u.fee())&&c.drinkBottle(cook,false,0,0).consumed());
        }
        int funds=s.global("utility_cash"),stock=c.waterStock();
        var q=u.pumpQuote(m,10000,20);
        check(q!=null&&!u.servicePump(other,q,10000,20)&&!u.servicePump(m,q,34000,20));
        check(u.servicePump(m,q,10000,20)&&!u.servicePump(m,q,10001,20)&&u.drawCapacity(0)==56&&u.left(0)==36);
        check(s.global("utility_cash")==funds-40&&e.credits(m)==60&&s.get(m,"scrap")==2&&s.get(m,"component")==1&&e.remaining(m,20)==2&&c.waterStock()==stock);
        check(u.drawCapacity(1)==32&&u.left(1)==32);
        s=new ResidentStore(file);e=new ResidentEconomy(s);c=new Canteen(s,e);u=new UtilityService(s,e);
        check(u.drawCapacity(0)==56&&u.left(0)==36&&u.pumpQuote(m,11000,20)==null);
        int r=c.rations(),nr=c.nightRations(),cash=c.cash(),balance=e.credits(cook),xp=e.xp(cook),px=e.professionalXp(cook),quota=e.remaining(cook,20);
        var meal=c.privateQuote(cook,11000,false);
        check(meal!=null&&c.privateQuote(other,11000,false)==null&&!c.preparePrivate(other,meal,11000,false)&&!c.preparePrivate(cook,meal,18000,true));
        check(c.preparePrivate(cook,meal,11000,false)&&!c.preparePrivate(cook,meal,11001,false)&&c.privateQuote(cook,11599,false)==null);
        check(s.get(cook,"rat_body")==4&&s.get(cook,Canteen.PACKED_KEY)==2&&c.cash()==cash+2&&e.credits(cook)==balance-2);
        check(c.rations()==r&&c.nightRations()==nr&&e.xp(cook)==xp&&e.professionalXp(cook)==px&&e.remaining(cook,20)==quota);
        s=new ResidentStore(file);e=new ResidentEconomy(s);c=new Canteen(s,e);
        check(c.privateQuote(cook,11599,false)==null&&c.preparePrivate(cook,c.privateQuote(cook,11600,false),11600,false));
        check(c.preparePrivate(cook,c.privateQuote(cook,18000,true),18000,true)&&c.privateQuote(cook,18600,true)==null);
        check(s.get(cook,Canteen.PACKED_KEY)==6&&s.get(cook,"rat_body")==0&&c.cash()==cash+6&&e.credits(cook)==balance-6&&c.rations()==r&&c.nightRations()==nr);
        // A mixed batch consumes exactly 2 same-grade vegetables and 2 bodies;
        // no additional fee, XP or public supplies, and shares bench cooldown.
        check(s.transact(cook,Map.of(),Map.of("rat_body",2,"beet1",1,"beet2",2),Map.of(),Map.of()));
        var blended=c.mixedQuote(cook,19000,true);
        check(blended!=null&&blended.grade()==2&&blended.quantity()==4&&!c.preparePrivate(other,blended,19000,true));
        check(c.preparePrivate(cook,blended,19000,true)&&!c.preparePrivate(cook,blended,19001,true));
        check(s.get(cook,"rat_body")==0&&s.get(cook,"beet1")==1&&s.get(cook,"beet2")==0&&s.get(cook,Canteen.PACKED_KEY)==10);
        check(c.cash()==cash+8&&e.credits(cook)==balance-8&&c.rations()==r&&c.nightRations()==nr&&e.xp(cook)==xp&&e.remaining(cook,20)==quota&&c.privateQuote(cook,19599,true)==null);
        // A separate shortage fixture represents a mechanic who used all paid jobs
        // before this active day. Only the original bid value is reimbursed.
        int originalXp=e.xp(m),professional=e.professionalXp(m),jobs=e.completedJobs(m),wallet=e.credits(m);
        check(s.transact(m,Map.of(),Map.of("quota_day",20,"ordinary",3),Map.of(),Map.of("draw_day",2,"draw_count",20,"utility_cash",UtilityService.PUMP_REIMBURSE)));
        u=new UtilityService(s,e);var refund=u.pumpQuote(m,34000,20);
        check(refund!=null&&!refund.paidJob()&&refund.pay()==UtilityService.PUMP_REIMBURSE&&u.servicePump(m,refund,34000,20));
        check(e.credits(m)==wallet+UtilityService.PUMP_REIMBURSE&&e.xp(m)==originalXp&&e.professionalXp(m)==professional&&e.completedJobs(m)==jobs&&e.remaining(m,20)==0&&u.drawCapacity(1)==56&&s.global("utility_cash")==0);
        // Genuine purchase separates material supplier and mechanic. The
        // wage is escrowed until the kit is consumed, even without daily quota.
        check(s.transact(other,Map.of(),Map.of("scrap",2,"component",1),Map.of("utility_cash",0),Map.of("utility_cash",100,"draw_day",3,"draw_count",16)));
        var parts=u.partsQuote(other,58000);int supplierWallet=e.credits(other);
        check(parts!=null&&!u.supplyParts(m,parts,58000)&&u.supplyParts(other,parts,58000)&&!u.supplyParts(other,parts,58001));
        check(e.credits(other)==supplierWallet+30&&s.get(other,"scrap")==0&&s.get(other,"component")==0&&s.global("utility_cash")==60&&u.pumpKit()&&s.global("pump_parts_escrow")==10);
        check(u.pumpQuote(m,58000,20)==null);
        check(s.transact(other,Map.of(),Map.of(),Map.of("draw_count",16),Map.of("draw_count",20)));
        s=new ResidentStore(file);e=new ResidentEconomy(s);u=new UtilityService(s,e);int mw=e.credits(m);
        var publicPump=u.pumpQuote(m,59000,20);check(publicPump!=null&&publicPump.publicKit()&&!publicPump.paidJob()&&publicPump.pay()==10);
        check(u.servicePump(m,publicPump,59000,20)&&!u.servicePump(m,publicPump,59001,20)&&u.drawCapacity(2)==56&&!u.pumpKit()&&s.global("pump_parts_escrow")==0&&s.global("utility_cash")==60&&e.credits(m)==mw+10);
        // Barter consumes the actual original metal and raw water instead
        // of money. The resident cannot exceed two exchanges within a day.
        UUID poor=new UUID(1,4);check(s.transact(poor,Map.of(),Map.of("intro",3,"scrap",3,"raw_water",3),Map.of(),Map.of()));
        int uc=s.global("utility_cash");var barter=u.barterQuote(poor,2);
        check(barter!=null&&!u.filterBarter(other,barter,2)&&!u.filterBarter(poor,barter,3)&&u.filterBarter(poor,barter,2)&&!u.filterBarter(poor,barter,2));
        check(u.filterBarter(poor,u.barterQuote(poor,2),2)&&u.barterQuote(poor,2)==null&&u.barterQuote(poor,1)==null);
        check(s.get(poor,"clean_water")==2&&s.get(poor,"raw_water")==1&&s.get(poor,"scrap")==1&&e.credits(poor)==0&&s.global("utility_cash")==uc);
        s=new ResidentStore(file);e=new ResidentEconomy(s);u=new UtilityService(s,e);
        check(u.barterQuote(poor,2)==null&&u.filterBarter(poor,u.barterQuote(poor,3),3)&&s.get(poor,"clean_water")==3&&s.get(poor,"scrap")==0&&s.global("utility_cash")==uc);
        Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_SUPPLY_EXPANSION_PASS checks="+checks);
    }
}
