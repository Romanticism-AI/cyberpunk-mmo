package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;
import static dev.cyberspace.paper.ResidentRoutine.Role.*;
/** Simulated staffed domain economy, not a bot/client test. All food flows
 * use domain actions. Identical worker capacity at 6 vs 12 residents exposes
 * congestion instead of scaling goods magically with online population. */
public final class DistrictDemandTest{
    static int checks;
    static final int REAL_DAY=20;
    static void check(boolean ok){if(!ok)throw new AssertionError("check "+(checks+1));checks++;}
    record Pressure(int people,int foodMisses,int waterMisses,int drawBlocks,int meals,int crops,int produced,int npcMeals,int minHunger,int minThirst,int pumpRepairs,int reimbursedRepairs,int privateServings){}
    static Pressure run(int people,boolean expand,int days)throws Exception{
        Path dir=Files.createTempDirectory("nd-demand-"+people),file=dir.resolve("ledger");
        ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Canteen c=new Canteen(s,e);
        UtilityService u=new UtilityService(s,e);SewerFood sewer=new SewerFood(s,e);
        List<UUID> ids=new ArrayList<>();var roles=List.of(COOK,COOK,RECOVERY,LOGISTICS,CHEMIST,CHEMIST);
        // Instrumented pressure fixture: purchasing power and one reusable bottle
        // supplied once so stock/processing capacity is isolated from initial income.
        // No later credits, food, materials, seeds or hydrating effects are injected.
        for(int i=0;i<people;i++){
            UUID p=new UUID(people,i+1);ids.add(p);
            check(s.transact(p,Map.of(),Map.of("intro",3,"credits",150,"bottle",1),Map.of(),Map.of())&&e.choose(p,expand&&i>=6?List.of(MECHANIC,COOK,COOK,RECOVERY,RECOVERY,CHEMIST).get(i-6):roles.get(i%roles.size())));
        }
        if(expand){
            UUID mechanic=ids.get(6);long now=1000;
            for(int i=0;e.count(mechanic,ResidentEconomy.Material.SCRAP,false)<6&&i<20;i++){check(e.recover(mechanic,ResidentEconomy.Material.SCRAP,"0",now,0,REAL_DAY)>0);now+=180000;}
            check(e.craftWrench(mechanic));
            for(int i=0;e.count(mechanic,ResidentEconomy.Material.SCRAP,false)<2*days&&i<20;i++){check(e.recover(mechanic,ResidentEconomy.Material.SCRAP,"0",now,0,REAL_DAY)>0);now+=180000;}
            for(int i=0;e.count(mechanic,ResidentEconomy.Material.COMPONENT,false)<days&&i<20;i++){check(e.recover(mechanic,ResidentEconomy.Material.COMPONENT,"el0",now,0,REAL_DAY)>0);now+=180000;}
            check(e.count(mechanic,ResidentEconomy.Material.SCRAP,false)>=2*days&&e.count(mechanic,ResidentEconomy.Material.COMPONENT,false)>=days);
        }
        int pumpRepairs=0,reimbursedRepairs=0,privateServings=0;
        int initial=c.rations(),produced=0,meals=0,npcMeals=0,foodMisses=0,waterMisses=0,drawBlocks=0,crops=0,minHunger=20,minThirst=20;
        UUID hunter=ids.get(2),courier=ids.get(3);
        for(int day=0;day<days;day++){
            NightSupply supply=new NightSupply(s,e);UrbanServices urban=new UrbanServices(s,e);CivicGarden civic=new CivicGarden(s,e);
            int base=24000*day;
            for(int offset=0;offset<24000;offset+=100){
                int tick=base+offset;
                boolean central=offset>=6000&&offset<18000,night=Canteen.nightShift(tick);
                c.expire(tick);supply.expire(tick);
                if(offset==6000){
                    for(int slot=0;slot<6;slot++){
                        check(sewer.admit(slot,tick,99)&&sewer.hunt(hunter,slot,sewer.generation(slot),tick,REAL_DAY));
                        var quote=sewer.quote(hunter);if(quote!=null)check(sewer.sell(hunter,quote,REAL_DAY));
                    }
                    if(day==0)for(int i=4;i<6;i++){
                        UUID p=ids.get(i);check(u.buyKit(p,u.packs(),e.credits(p)));
                    }
                }
                if(offset==12000){var q=supply.quote(courier,tick,REAL_DAY);if(q!=null)check(supply.pickup(courier,q,tick,REAL_DAY));}
                if(offset==16800)supply.npcPickup(tick);
                if(offset==18000){
                    if(supply.npcCarrying())check(supply.npcDeliver(tick));
                    else if(supply.custody(courier)!=null)check(supply.deliver(courier,supply.custody(courier),tick,REAL_DAY));
                    for(int slot=6;slot<8;slot++)check(sewer.admit(slot,tick,99)&&sewer.hunt(hunter,slot,sewer.generation(slot),tick,REAL_DAY));
                    var q=urban.quote(hunter,UrbanServices.Kind.FOOD,tick,REAL_DAY);if(q!=null)check(urban.settle(hunter,q,tick,REAL_DAY));
                }
                if(central)sewer.process(tick);else if(night)sewer.processNight(tick);
                if(expand){
                    UUID mechanic=ids.get(6);var pump=u.pumpQuote(mechanic,tick,REAL_DAY);
                    if(pump!=null){check(u.servicePump(mechanic,pump,tick,REAL_DAY));pumpRepairs++;if(!pump.paidJob())reimbursedRepairs++;}
                    if((central||night)&&offset>=7200&&offset<=21600&&offset%2400==0){
                        UUID seller=ids.get(9+(offset/2400)%2),cook=ids.get(7+(offset/2400)%2);
                        for(int slot=8;slot<10;slot++)check(sewer.admit(slot,tick,99)&&sewer.hunt(seller,slot,sewer.generation(slot),tick,REAL_DAY));
                        MaterialExchange trade=new MaterialExchange(s,e);
                        var offer=trade.offer(seller,cook,"rat_body",2,8,tick);
                        if(offer!=null)check(trade.accept(cook,offer,tick));
                        var prep=c.privateQuote(cook,tick,night);
                        if(prep!=null){check(c.preparePrivate(cook,prep,tick,night));produced+=2;privateServings+=2;}
                    }
                }
                if(central||night){
                    for(int i=0;i<2;i++){
                        UUID p=ids.get(i);var job=c.job(p);
                        if(job!=null&&tick>=job.ready()&&c.finish(p,job,REAL_DAY,tick))produced+=2;
                        else if(job==null&&c.offer(p,REAL_DAY,tick))c.reserve(p,REAL_DAY,tick);
                    }
                    if(c.civilianCookDue(tick)){
                        int before=c.rations()+c.nightRations();
                        check(c.civilianCook(tick));produced+=c.rations()+c.nightRations()-before;
                    }
                }
                if(offset>=10800&&offset<14800)for(var role:List.of(INES,RUI,NIKA,DANTE)){
                    if(civic.mealDue(role,tick)){int before=c.rations();check(civic.citizenMeal(role,tick));npcMeals+=before-c.rations();}
                }
                if(offset>=6000&&offset<18000&&offset%600==0){
                    for(int i=0;i<2;i++){
                        UUID p=ids.get(4+i);var plot=u.plot(i);
                        if(plot!=null&&tick>=plot.ready()&&u.harvest(p,i,plot,tick,REAL_DAY))crops+=plot.yield();
                        if(u.plot(i)==null&&s.get(p,"seed")>0&&u.left(day)>0&&u.draw(p,day)&&u.filter(p,u.fee()))check(u.plant(p,i,tick,false,99));
                    }
                }
                // One purchase at 15:36 or 21:36 if the resident has no packed
                // ration. Reserve walk-in service, let scarcity remain real.
                if(offset==15600||offset==21600)for(UUID p:ids){
                    if(s.get(p,Canteen.PACKED_KEY)==0){var q=c.packedQuote(p,tick,night);if(q!=null)check(c.pack(p,q,tick,night));}
                }
                if(offset%1200==0){
                    Map<UUID,Canteen.Elapsed> times=new LinkedHashMap<>();
                    for(int i=0;i<people;i++)times.put(ids.get(i),new Canteen.Elapsed(60,i%3==0?15:0));
                    c.advanceAll(times);
                    for(UUID p:ids){
                        if(c.needs(p).thirst()<=12){
                            boolean drank=false;
                            if(u.left(day)==0)drawBlocks++;
                            if(s.get(p,"clean_water")>0||s.get(p,"raw_water")>0&&u.filter(p,u.fee())||u.draw(p,day)&&u.filter(p,u.fee()))
                                drank=c.drinkBottle(p,false,0,0).consumed();
                            if(!drank&&(central||night)){
                                var q=night?c.nightQuote(p,Canteen.Purchase.WATER,tick):c.quote(p,Canteen.Purchase.WATER,day);
                                drank=q!=null&&(night?c.consumeNight(p,q,tick):c.consume(p,q,day));
                            }
                            if(!drank)waterMisses++;
                        }
                        if(c.needs(p).hunger()<=12){
                            boolean ate=false;
                            if(c.eatPacked(p)){meals++;ate=true;}
                            if(!ate)for(int grade=1;grade<=3&&!ate;grade++)ate=c.eatProduce(p,grade);
                            if(!ate){
                                // Genuine peer sale of surplus vegetables at 1 cr.
                                for(int j=4;j<6&&!ate;j++){
                                    UUID grower=ids.get(j);if(grower.equals(p)||s.get(grower,"beet1")<2)continue;
                                    MaterialExchange trade=new MaterialExchange(s,e);var offer=trade.offer(grower,p,"beet1",1,1,tick);
                                    if(offer!=null&&trade.accept(p,offer,tick))ate=c.eatProduce(p,1);
                                }
                            }
                            if(!ate&&expand){
                                for(int j=7;j<=8&&!ate;j++){
                                    UUID cook=ids.get(j);if(cook.equals(p)||s.get(cook,Canteen.PACKED_KEY)<2)continue;
                                    MaterialExchange trade=new MaterialExchange(s,e);
                                    var offer=trade.offer(cook,p,Canteen.PACKED_KEY,1,6,tick);
                                    if(offer!=null&&trade.accept(p,offer,tick)&&c.eatPacked(p)){ate=true;meals++;}
                                }
                            }
                            if(!ate&&(central||night)){
                                var q=night?c.nightQuote(p,Canteen.Purchase.RATION,tick):c.quote(p,Canteen.Purchase.RATION,day);
                                if(q!=null&&(night?c.consumeNight(p,q,tick):c.consume(p,q,day))){ate=true;meals++;}
                            }
                            if(!ate)foodMisses++;
                        }
                        minHunger=Math.min(minHunger,c.needs(p).hunger());minThirst=Math.min(minThirst,c.needs(p).thirst());
                    }
                }
                if(offset==20000){check(c.restock(day)&&!c.restock(day));check(u.restock(day));}
                int held=0;for(UUID p:ids)held+=s.get(p,Canteen.PACKED_KEY);
                check(initial+produced==c.rations()+c.nightRations()+NightSupply.incomingRations(s)+held+meals+npcMeals);
                check(c.cash()>=0&&c.rations()<=30&&c.nightRations()+NightSupply.incomingRations(s)<=NightSupply.RATION_CAP&&u.left(day)>=0);
            }
            check(e.remaining(ids.get(0),REAL_DAY)>=0&&e.remaining(ids.get(1),REAL_DAY)>=0);
            s=new ResidentStore(file);e=new ResidentEconomy(s);c=new Canteen(s,e);u=new UtilityService(s,e);sewer=new SewerFood(s,e);
            for(UUID p:ids)check(e.credits(p)>=0&&e.used(p)<=e.capacity(p));
        }
        Files.delete(file);Files.delete(dir);
        return new Pressure(people,foodMisses,waterMisses,drawBlocks,meals,crops,produced,npcMeals,minHunger,minThirst,pumpRepairs,reimbursedRepairs,privateServings);
    }
    public static void main(String[] args)throws Exception{
        Pressure normal=run(6,false,3),overload=run(12,false,3),expanded=run(12,true,3),extended=run(12,true,4);
        System.out.println("ND_PAPER_DISTRICT_DEMAND normal="+normal+" overload="+overload+" expanded="+expanded+" extended="+extended);
        check(normal.minHunger>=8&&normal.minThirst>=8&&normal.crops>0&&normal.produced>0);
        check(overload.drawBlocks>0&&overload.waterMisses>normal.waterMisses&&overload.foodMisses>=normal.foodMisses);
        check(expanded.pumpRepairs==3&&expanded.privateServings>0&&expanded.waterMisses<overload.waterMisses&&expanded.foodMisses<overload.foodMisses);
        check(extended.pumpRepairs==4&&extended.reimbursedRepairs==1&&extended.minHunger>=8&&extended.minThirst>=8);
        System.out.println("ND_PAPER_DISTRICT_DEMAND_PASS checks="+checks);
    }
}
