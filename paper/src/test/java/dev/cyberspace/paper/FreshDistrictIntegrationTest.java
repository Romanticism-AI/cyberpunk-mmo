package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;
import static dev.cyberspace.paper.ResidentEconomy.Material.*;
import static dev.cyberspace.paper.DistrictCampaign.Site.*;
/** Actual domain entry points from empty disk: no fixture grants or direct ledger mutations. */
public final class FreshDistrictIntegrationTest{
    static int checks;static long now=1000;static final int DAY=20;
    static void check(boolean ok){if(!ok)throw new AssertionError("check "+(checks+1));checks++;}
    static void gather(ResidentEconomy e,UUID p,ResidentEconomy.Material m,int minimum)throws Exception{
        int attempts=0;while(e.count(p,m,false)<minimum&&attempts++<20){
            check(e.recover(p,m,m==SCRAP?"0":"el0",now,0,DAY)>0);now+=180000;
        }
        check(e.count(p,m,false)>=minimum);
    }
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-fresh-integration"),file=dir.resolve("ledger");
        ResidentStore s=new ResidentStore(file);DistrictClock clock=new DistrictClock(s);clock.startAtOpening();
        ResidentEconomy e=new ResidentEconomy(s);Canteen food=new Canteen(s,e);UtilityService utility=new UtilityService(s,e);
        SewerFood sewer=new SewerFood(s,e);DistrictCampaign story=new DistrictCampaign(s,e);
        MaterialExchange trade=new MaterialExchange(s,e);Clinic clinic=new Clinic(s,e);
        Map<ResidentEconomy.Career,UUID> ids=new EnumMap<>(ResidentEconomy.Career.class);
        for(var c:ResidentEconomy.Career.values()){
            UUID p=new UUID(1,c.ordinal()+1);ids.put(c,p);
            check(e.credits(p)==0&&e.start(p));gather(e,p,SCRAP,2);
            check(e.favor(p,DAY)&&e.claim(p)&&e.choose(p,c));
        }
        UUID r=ids.get(RECOVERY),l=ids.get(LOGISTICS),tr=ids.get(TRADER),m=ids.get(MECHANIC),ch=ids.get(CHEMIST),cook=ids.get(COOK),doc=ids.get(RIPPERDOC);
        check(story.report(r,MARKET)&&story.report(l,WORKSHOP)&&story.report(tr,FILTER));
        gather(e,r,SCRAP,6);check(e.craftWrench(r));gather(e,r,COMPONENT,3);
        check(story.registerWork(r));
        int qty=e.deliveryOffer(l,DAY);check(qty==4&&e.reserveDelivery(l,qty,DAY,7000)&&e.pickup(l,e.delivery(l),7010)&&e.deliver(l,e.delivery(l),DAY,7100));
        check(e.credits(l)==40&&story.registerWork(l));
        gather(e,tr,SCRAP,3);var sale=e.quote(tr,SCRAP,false,false,3);
        check(sale!=null&&e.trade(tr,sale)&&story.registerWork(tr)&&story.stage()==DistrictCampaign.Stage.RELAY);
        check(e.credits(tr)>0&&e.professionalXp(tr)>0);
        gather(e,r,SCRAP,2);check(story.deposit(r)&&story.pickup(l,7200)&&story.deliver(l,7300)&&story.calibrate(ch));
        check(story.vote(r,DistrictCampaign.Route.CIVIC)&&story.vote(l,DistrictCampaign.Route.COMMERCIAL)&&story.vote(tr,DistrictCampaign.Route.CIVIC)&&story.stage()==DistrictCampaign.Stage.OPEN);
        // Real seller and buyer, no injection: use logistics wage to purchase recovered electronics.
        int seller=e.credits(r),buyer=e.credits(l);
        var offer=trade.offer(r,l,"component",1,18,7400);check(offer!=null&&trade.accept(l,offer,7401));
        check(e.credits(r)==seller+18&&e.credits(l)==buyer-18&&e.count(l,COMPONENT,false)==1);
        // Mechanic consumes actual workshop inputs and gets paid for one manufactured kit.
        check(e.reserveMechanic(m,DAY,7500));var order=e.mechanic(m);
        check(e.completeMechanic(m,order,DAY,order.ready())&&e.credits(m)==14&&e.professionalXp(m)>0);
        // Chemist funds a bottle and filtration through actual recovery sales, then uses a real colony pile.
        gather(e,ch,SCRAP,3);check(e.trade(ch,e.quote(ch,SCRAP,false,false,3)));
        check(utility.buyKit(ch,utility.packs(),e.credits(ch))&&utility.draw(ch,0)&&utility.filter(ch,utility.fee()));
        check(sewer.admit(0,8000,0));int due=sewer.due(0);
        check(sewer.drop(0,sewer.generation(0),due,1,0)&&sewer.gather(ch,0,sewer.pile(0),due,DAY)&&utility.serum(ch,DAY));
        check(utility.training(ch)==3&&e.professionalXp(ch)>0);
        // Reduce finite ration stock through genuine purchases, then manufacture the next batch.
        gather(e,cook,SCRAP,3);check(e.trade(cook,e.quote(cook,SCRAP,false,false,3)));
        for(int i=0;i<2;i++){food.advance(cook,60,60);food.advance(cook,60,60);check(food.consume(cook,food.quote(cook,Canteen.Purchase.RATION,0),0));}
        check(food.rations()==18&&food.reserve(cook,DAY,9000));var kitchen=food.job(cook);
        check(food.finish(cook,kitchen,DAY,kitchen.ready())&&food.rations()==20&&e.professionalXp(cook)>0);
        // Clinical training starts with recovered originals; no admin-produced implants.
        gather(e,doc,SCRAP,6);check(e.craftWrench(doc));gather(e,doc,COMPONENT,2);gather(e,doc,SCRAP,4);
        check(clinic.practice(doc,"arm_r1",clinic.training(doc),clinic.stock("arm_r1"),DAY));
        check(clinic.practice(doc,"eye_scrap",clinic.training(doc),clinic.stock("eye_scrap"),DAY)&&clinic.qualified(doc)&&e.professionalXp(doc)>0);
        for(var c:ResidentEconomy.Career.values()){UUID p=ids.get(c);check(e.career(p)==c&&e.professionalXp(p)>0&&e.used(p)<=e.capacity(p));}
        ResidentStore saved=new ResidentStore(file);ResidentEconomy restored=new ResidentEconomy(saved);
        check(new DistrictCampaign(saved,restored).stage()==DistrictCampaign.Stage.OPEN&&restored.credits(l)==e.credits(l)&&new Clinic(saved,restored).qualified(doc));
        Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_FRESH_DISTRICT_PASS checks="+checks+" careers="+ids.size());
    }
}
