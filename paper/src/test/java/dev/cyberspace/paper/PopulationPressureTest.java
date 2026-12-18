package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;
import static dev.cyberspace.paper.ResidentRoutine.Role.*;
/** Diagnostic earned-wallet scenario from empty storage. Shared node cooldowns,
 * genuine public wages, private trades and observed supply; no fixture grants.
 * Domain transactions do not certify real client travel or combat. */
public final class PopulationPressureTest{
    static int checks;
    static final int REAL_DAY=(int)Math.floorDiv(System.currentTimeMillis(),86_400_000L);
    static void check(boolean ok){if(!ok)throw new AssertionError("check "+(checks+1));checks++;}
    record Pressure(int people,int foodMisses,int foodBarters,int foodSupply,int foodNoCash,int foodNoStock,int waterMisses,int unableToPay,int noDraw,int barters,int operatorWages,int drawBlocks,int meals,int crops,int produced,int npcMeals,int minHunger,int minThirst,int pumpRepairs,int partsPurchases,int publicRepairs,int reimbursedRepairs,int privateServings,int wasteWages,int marketIncome,int freightRuns,int freightWages,int mixedBatches,int finalCash,int poor,int marketStock,int utilityCash,int southDraws,int southBatches,int southScreens,int annexRations,int annexCrops,int coopDeliveries,int coopWages,int pumpOrders,int pumpDeliveries,int pumpBrokerWages,int pumpCourierWages,int offHoursFoodMisses,int lockerLoads,int lockerSales,int lockerSellerWages,int lockerBrokered,int lockerCommissions,int nightDeliveries,int earlyNightDeliveries){}
    private static boolean hydraulicPending(ResidentStore s){return s.global("pump_freight_phase")!=0;}
    static long now=1000;static int cursor;
    static void gather(ResidentEconomy e,UUID p,ResidentEconomy.Material material,int wanted)throws Exception{
        String[] nodes=material==ResidentEconomy.Material.SCRAP?new String[]{"0","1","2","3","4","5"}:new String[]{"el0","el1","el2"};
        int attempts=0;while(e.count(p,material,false)<wanted&&attempts++<80){String node=nodes[cursor++%nodes.length];now=Math.max(now,e.due(node));check(e.recover(p,material,node,now,25,REAL_DAY)>0);now+=10000;}
        check(e.count(p,material,false)>=wanted);
    }
    static List<UUID> poorest(List<UUID> ids,ResidentEconomy e){return ids.stream().sorted(Comparator.comparingInt(e::credits).thenComparing(UUID::compareTo)).toList();}
    static Pressure run(int people,boolean expand,int days)throws Exception{return run(people,expand,days,false);}
    static Pressure run(int people,boolean expand,int days,boolean earlyReceipt)throws Exception{
        Path dir=Files.createTempDirectory("nd-demand-"+people),file=dir.resolve("ledger");
        ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Canteen c=new Canteen(s,e);
        UtilityService u=new UtilityService(s,e);SewerFood sewer=new SewerFood(s,e);
        List<UUID> ids=new ArrayList<>(),cooks=new ArrayList<>(),hunters=new ArrayList<>(),couriers=new ArrayList<>(),mechanics=new ArrayList<>(),growers=new ArrayList<>(),traders=new ArrayList<>(),suppliers=new ArrayList<>(),electronicWorkers=new ArrayList<>();
        var roles=List.of(COOK,COOK,RECOVERY,LOGISTICS,CHEMIST,CHEMIST,MECHANIC,COOK,COOK,RECOVERY,RECOVERY,TRADER);
        // Staggered preparation from empty disk. No account or item grants.
        // The measured active session begins after onboarding; node cooldowns
        // are shared throughout preparation and the subsequent production run.
        for(int i=0;i<people;i++){
            UUID p=new UUID(people,i+1);ids.add(p);
            check(e.credits(p)==0&&e.start(p));gather(e,p,ResidentEconomy.Material.SCRAP,4);
            var role=roles.get(i%roles.size());check(e.favor(p,REAL_DAY)&&e.claim(p)&&e.choose(p,role));
            switch(role){case COOK->cooks.add(p);case RECOVERY->{hunters.add(p);suppliers.add(p);electronicWorkers.add(p);}case LOGISTICS->couriers.add(p);case MECHANIC->{mechanics.add(p);electronicWorkers.add(p);}case CHEMIST->growers.add(p);case TRADER->{suppliers.add(p);traders.add(p);}default->throw new AssertionError("unexpected role");}
            check(u.recycleBottle(p,u.bottleQuote(p))&&s.get(p,"bottle")==1);
        }
        check(e.stock(ResidentEconomy.Material.SCRAP)==12&&s.global("welcome_repair")==2*people-6);
        int marketIncome=0,wasteWages=0,freightRuns=0,freightWages=0,mixedBatches=0;
        for(UUID p:ids){var q=e.quote(p,ResidentEconomy.Material.SCRAP,false,false,1);if(q!=null){check(e.trade(p,q));marketIncome+=q.total();}}
        // Finish a real wrench and earn actual originals for the upcoming
        // repair work. Three additional workers can sell electronic salvage.
        for(UUID p:electronicWorkers){
            gather(e,p,ResidentEconomy.Material.SCRAP,2);check(e.craftWrench(p));
            if(mechanics.contains(p)){gather(e,p,ResidentEconomy.Material.SCRAP,days);gather(e,p,ResidentEconomy.Material.COMPONENT,Math.max(2,days/2));}
            else gather(e,p,ResidentEconomy.Material.COMPONENT,2);
        }
        for(UUID p:poorest(ids,e)){if(mechanics.contains(p))continue;var q=e.quote(p,ResidentEconomy.Material.COMPONENT,false,false,1);if(q!=null){check(e.trade(p,q));marketIncome+=q.total();}}
        long sessionStart=now+180000;
        int pumpRepairs=0,partsPurchases=0,publicRepairs=0,reimbursedRepairs=0,privateServings=0;
        int initial=c.rations(),produced=0,meals=0,npcMeals=0,foodMisses=0,foodBarters=0,foodSupply=0,foodNoCash=0,foodNoStock=0,waterMisses=0,unableToPay=0,noDraw=0,barters=0,drawBlocks=0,crops=0,minHunger=20,minThirst=20;
        int huntTurn=0,plotTurn=0,southDraws=0,southBatches=0,southScreens=0,annexRations=0,annexCrops=0,coopDeliveries=0,coopWages=0,pumpOrders=0,pumpDeliveries=0,pumpBrokerWages=0,pumpCourierWages=0,offHoursFoodMisses=0,lockerLoads=0,lockerSales=0,lockerSellerWages=0,lockerBrokered=0,lockerCommissions=0,nightDeliveries=0,earlyNightDeliveries=0;
        for(int day=0;day<days;day++){
            NightSupply supply=new NightSupply(s,e);UrbanServices urban=new UrbanServices(s,e);CivicGarden civic=new CivicGarden(s,e);var locker=c.locker();
            UUID courier=couriers.get(day%couriers.size()),mechanic=mechanics.get(day%mechanics.size());
            int base=24000*day,southStart=u.south().left(day);
            for(int offset=0;offset<24000;offset+=100){
                int tick=base+offset;
                boolean central=offset>=6000&&offset<18000,night=Canteen.nightShift(tick);
                c.expire(tick);u.expireOperator(tick);if(offset%600==0&&u.operator(tick)==null)for(UUID p:poorest(growers,e))if(u.operatorEligible(p,tick)){check(u.takeOperator(p,tick));break;}supply.expire(tick);c.dispatch().expire(tick);e.expire(tick);var waste=u.waste();waste.expire(tick);var freight=e.surplus();freight.expire(tick);var hydraulic=u.freight();hydraulic.expire(tick);
                if(offset==6000){
                    int n=e.deliveryOffer(courier,REAL_DAY);if(n>0&&e.reserveDelivery(courier,n,REAL_DAY,tick))check(e.pickup(courier,e.delivery(courier),tick));
                    for(int slot=0;slot<6;slot++){
                        UUID hunter=hunters.get(huntTurn++%hunters.size());
                        check(sewer.admit(slot,tick,99)&&sewer.hunt(hunter,slot,sewer.generation(slot),tick,REAL_DAY));
                        var quote=sewer.quote(hunter);if(quote!=null)check(sewer.sell(hunter,quote,REAL_DAY));
                    }
                    for(UUID p:growers){if(s.get(p,"seed")==0&&e.credits(p)>=2&&u.packs()>0){boolean owner=false;for(int k:new int[]{0,1,4,5})owner|=u.owns(p,k,u.plot(k));if(!owner)check(u.buyKit(p,u.packs(),e.credits(p)));}}
                }
                if(offset==6600&&e.delivery(courier)!=null)check(e.deliver(courier,e.delivery(courier),REAL_DAY,tick));
                for(UUID driver:couriers){var freightLot=freight.custody(driver);if(freightLot!=null&&tick>=freightLot.ready()){check(freight.deliver(driver,freightLot,tick));freightRuns++;freightWages+=freightLot.wage();}}
                if(central&&offset%600==0)for(UUID driver:poorest(couriers,e)){var offer=freight.quote(driver,tick);if(offer!=null){check(freight.pickup(driver,offer,tick));break;}}
                if(offset==7200&&e.mechanicOffer(mechanic,REAL_DAY,tick))e.reserveMechanic(mechanic,REAL_DAY,tick);
                for(UUID worker:mechanics){var kit=e.mechanic(worker);if(kit!=null&&tick>=kit.ready())e.completeMechanic(worker,kit,REAL_DAY,tick);}
                if(central&&offset%1800==0){
                    int i=0;List<UUID> candidates=new ArrayList<>();
                    for(UUID p:poorest(suppliers,e))if(e.count(p,ResidentEconomy.Material.SCRAP,false)<2&&candidates.size()<2)candidates.add(p);
                    for(UUID p:poorest(ids,e))if(!candidates.contains(p))candidates.add(p);
                    for(UUID p:candidates){if(i>=6)break;if(e.count(p,ResidentEconomy.Material.SCRAP,false)>=8)continue;String node=Integer.toString(i++);long real=sessionStart+(long)tick*50;check(e.recover(p,ResidentEconomy.Material.SCRAP,node,real,35,REAL_DAY)>0);}
                }
                if(central&&offset%3600==0){int i=0;for(int j=0;j<electronicWorkers.size()&&i<3;j++){UUID p=electronicWorkers.get((day*3+offset/3600+j)%electronicWorkers.size());if(!e.wrenchEquipped(p)||e.count(p,ResidentEconomy.Material.COMPONENT,false)>=4)continue;String node="el"+(i++);long real=sessionStart+(long)tick*50;check(e.recover(p,ResidentEconomy.Material.COMPONENT,node,real,45,REAL_DAY)>0);}}
                if(central&&offset%1200==600){
                    for(UUID p:poorest(ids,e)){if(e.credits(p)>=30)continue;
                        for(var material:ResidentEconomy.Material.values()){
                            if((mechanics.contains(p)||hunters.contains(p)||traders.contains(p)&&e.count(p,ResidentEconomy.Material.COMPONENT,false)>0)&&e.count(p,material,false)<=(material==ResidentEconomy.Material.SCRAP?2:1))continue;
                            var quote=e.quote(p,material,false,false,1);if(quote!=null){check(e.trade(p,quote));marketIncome+=quote.total();break;}
                        }
                    }
                }
                // Physical U02 procurement: accepted market orders move
                // real stock and existing treasury, then require courier transit.
                for(UUID driver:couriers){
                    var lot=hydraulic.custody(driver);
                    if(lot!=null&&tick>=lot.ready()&&hydraulic.deliver(driver,lot,tick)){pumpDeliveries++;pumpCourierWages+=PumpFreight.COURIER;}
                }
                if(expand&&central&&offset%600==0&&couriers.stream().anyMatch(driver->hydraulic.available(driver,tick))){
                    for(UUID broker:poorest(traders,e)){var order=hydraulic.order(broker,tick);if(order!=null){check(hydraulic.procure(broker,order,tick));pumpOrders++;pumpBrokerWages+=PumpFreight.BROKER;break;}}
                    for(UUID driver:poorest(couriers,e)){var offer=hydraulic.quote(driver,tick);if(offer!=null){check(hydraulic.pickup(driver,offer,tick));break;}}
                }
                if(offset%600==0){
                    for(UUID p:ids){var claim=waste.claim(p);if(claim!=null&&tick>=claim.ready()&&waste.deliver(p,claim,tick)){wasteWages+=claim.pay();}}
                    for(UUID p:poorest(ids,e)){if(e.credits(p)>=30)continue;var q=waste.quote(p,tick);if(q!=null)check(waste.pickup(p,q,tick));}
                }
                if(offset==12000)for(UUID driver:poorest(couriers,e)){var q=supply.quote(driver,tick,REAL_DAY);if(q!=null){check(supply.pickup(driver,q,tick,REAL_DAY));break;}}
                // The established fixture retains its historical decision to
                // arrive at opening. A separate diagnostic uses the new early
                // storeroom handoff, never conflating the two schedules.
                if(earlyReceipt)for(UUID driver:couriers){
                    var lot=supply.custody(driver);if(lot!=null&&tick>=lot.ready()&&supply.deliver(driver,lot,tick,REAL_DAY)){
                        nightDeliveries++;if(offset<18000)earlyNightDeliveries++;
                    }
                }
                if(offset==16800)supply.npcPickup(tick);
                if(offset==18000){
                    if(supply.npcCarrying())check(supply.npcDeliver(tick));
                    else for(UUID driver:couriers)if(supply.custody(driver)!=null){check(supply.deliver(driver,supply.custody(driver),tick,REAL_DAY));nightDeliveries++;break;}
                    UUID hunter=hunters.get(huntTurn++%hunters.size());
                    for(int slot=6;slot<8;slot++)check(sewer.admit(slot,tick,99)&&sewer.hunt(hunter,slot,sewer.generation(slot),tick,REAL_DAY));
                    var q=urban.quote(hunter,UrbanServices.Kind.FOOD,tick,REAL_DAY);if(q!=null)check(urban.settle(hunter,q,tick,REAL_DAY));
                }
                if(central)sewer.process(tick);else if(night)sewer.processNight(tick);
                if(expand){
                    var south=u.south();
                    for(UUID supplier:poorest(suppliers,e)){var screen=south.screenQuote(supplier,tick);if(screen!=null){check(south.supply(supplier,screen,tick));southScreens++;break;}}
                    for(UUID worker:poorest(mechanics,e)){var service=south.serviceQuote(worker,tick);if(service!=null){check(south.service(worker,service,tick));break;}}
                    
                    // Brokers buy actual electronic originals at a negotiated price
                    // only while the market is oversupplied and a pump kit is needed.
                    if(offset%600==0&&!u.pumpKit()&&u.usedDraws(day)>=u.partsTrigger(day)&&u.pumpCycles(day)<UtilityService.MAX_PUMP_CYCLES&&s.global("utility_cash")>=40){
                        for(UUID trader:poorest(traders,e)){
                            if(e.count(trader,ResidentEconomy.Material.SCRAP,false)<2||e.count(trader,ResidentEconomy.Material.COMPONENT,false)>0||e.credits(trader)<15||e.stock(ResidentEconomy.Material.COMPONENT)<6)continue;
                            MaterialExchange exchange=new MaterialExchange(s,e);
                            for(UUID hunter:hunters)if(e.count(hunter,ResidentEconomy.Material.COMPONENT,false)>=2){
                                var offer=exchange.offer(hunter,trader,"component",1,15,tick);if(offer!=null&&exchange.accept(trader,offer,tick))break;
                            }
                        }
                    }
                    // Give a collected lot time to reach U02, but never let
                    // its custody prevent direct emergency purchases at low supply.
                    boolean kitEnRoute=couriers.stream().anyMatch(driver->hydraulic.custody(driver)!=null);
                    if(!kitEnRoute||u.left(day)<=3)for(UUID supplier:poorest(suppliers,e)){
                        var parts=u.partsQuote(supplier,tick);if(parts!=null){check(u.supplyParts(supplier,parts,tick));partsPurchases++;break;}}
                    for(UUID worker:poorest(mechanics,e)){var pump=u.pumpQuote(worker,tick,REAL_DAY);
                    if(pump!=null){check(u.servicePump(worker,pump,tick,REAL_DAY));pumpRepairs++;if(pump.publicKit())publicRepairs++;else if(!pump.paidJob())reimbursedRepairs++;break;}}
                    if((central||night)&&offset>=7200&&offset<=22200&&offset%600==0){
                        UUID cook=cooks.get((day+offset/1200)%cooks.size());
                        for(UUID candidate:cooks)if(c.job(candidate)==null&&(c.job(cook)!=null||s.get(candidate,Canteen.PACKED_KEY)<s.get(cook,Canteen.PACKED_KEY)))cook=candidate;
                        UUID seller=e.credits(cook)>=10?poorest(hunters,e).get(0):cook;
                        int first=(offset/600)%2==0?8:4;
                        for(int slot=first;slot<first+2;slot++)check(sewer.admit(slot,tick,99)&&sewer.hunt(seller,slot,sewer.generation(slot),tick,REAL_DAY));
                        MaterialExchange trade=new MaterialExchange(s,e);
                        var offer=seller.equals(cook)?null:trade.offer(seller,cook,"rat_body",2,8,tick);
                        if(offer!=null)check(trade.accept(cook,offer,tick));
                        if(e.credits(cook)<2){var sale=sewer.quote(cook);if(sale!=null)check(sewer.sell(cook,sale,REAL_DAY));}
                        if(e.credits(cook)>=6&&s.get(cook,"rat_body")>=2&&c.mixedQuote(cook,tick,night)==null){
                            for(int g=1;g<=3;g++){
                                if(s.get(cook,"beet"+g)>=2)break;
                                boolean bought=false;
                                for(UUID grower:growers){if(s.get(grower,"beet"+g)<2)continue;
                                    var veg=trade.offer(grower,cook,"beet"+g,2,4,tick);
                                    if(veg!=null&&trade.accept(cook,veg,tick)){bought=true;break;}}
                                if(bought)break;
                            }
                        }
                        var prep=c.mixedQuote(cook,tick,night);if(prep==null)prep=c.privateQuote(cook,tick,night);
                        if(prep!=null){check(c.preparePrivate(cook,prep,tick,night));produced+=prep.quantity();privateServings+=prep.quantity();if(prep.grade()>0)mixedBatches++;}
                    }
                }
                // A genuine unmet-stock signal makes a second production location worth
                // the journey. No extra hunting slots or fictitious crop grants.
                if(expand&&central&&offset>=7200&&offset%600==0&&foodNoStock>=4&&c.rations()<=8){
                    UUID cook=null;
                    for(UUID candidate:cooks)if(c.job(candidate)==null&&e.credits(candidate)>=2&&(cook==null||s.get(candidate,Canteen.PACKED_KEY)<s.get(cook,Canteen.PACKED_KEY)))cook=candidate;
                    if(cook!=null){
                        MaterialExchange trade=new MaterialExchange(s,e);
                        if(s.get(cook,"rat_body")<2){
                            UUID seller=cook;
                            if(e.credits(cook)>=10)for(UUID hunter:poorest(hunters,e))if(e.fitsExtra(hunter,"rat_body",2)){seller=hunter;break;}
                            int first=(offset/600)%2==0?0:2;
                            for(int slot=first;slot<first+2;slot++)if(e.fitsExtra(seller,"rat_body",1)&&tick>=sewer.respawn(slot)){
                                check(sewer.admit(slot,tick,99)&&sewer.hunt(seller,slot,sewer.generation(slot),tick,REAL_DAY));
                            }
                            if(!seller.equals(cook)){
                                var bodies=trade.offer(seller,cook,"rat_body",2,8,tick);
                                if(bodies!=null)check(trade.accept(cook,bodies,tick));
                            }
                        }
                        if(e.credits(cook)>=6&&s.get(cook,"rat_body")>=2&&c.annexMixedQuote(cook,tick)==null){
                            boolean bought=false;
                            for(int g=1;g<=3&&!bought;g++)for(UUID grower:poorest(growers,e)){
                                if(s.get(grower,"beet"+g)<2)continue;
                                var veg=trade.offer(grower,cook,"beet"+g,2,4,tick);
                                if(veg!=null&&trade.accept(cook,veg,tick)){bought=true;break;}
                            }
                        }
                        var prep=c.annexMixedQuote(cook,tick);if(prep==null)prep=c.annexQuote(cook,tick);
                        if(prep!=null){check(c.prepareAnnex(cook,prep,tick));produced+=prep.quantity();privateServings+=prep.quantity();annexRations+=prep.quantity();if(prep.grade()>0)mixedBatches++;}
                    }
                }
                // Only consign real food if the public pantry is critically low and a
                // courier can actually collect. Simulated transit uses the same
                // minimum active-clock interval as the runtime handoff.
                if(expand&&central&&offset%600==0&&foodNoStock>=4){
                    var dispatch=c.dispatch();
                    for(UUID driver:couriers){
                        var lot=dispatch.custody(driver);
                        if(lot!=null&&tick>=lot.ready()&&dispatch.deliver(driver,lot,tick)){coopDeliveries++;coopWages+=FosaDispatch.COURIER_PAY;foodSupply+=FosaDispatch.LOT;}
                    }
                    boolean available=couriers.stream().anyMatch(driver->dispatch.eligible(driver,tick));
                    if(available)for(UUID producer:poorest(cooks,e)){
                        if(s.get(producer,Canteen.PACKED_KEY)<5)continue;
                        var quote=dispatch.producer(producer,tick);if(quote!=null){check(dispatch.consign(producer,quote,tick));break;}
                    }
                    for(UUID driver:poorest(couriers,e)){var offer=dispatch.quote(driver,tick);if(offer!=null){check(dispatch.pickup(driver,offer,tick));break;}}
                }
                if((central||night)&&offset%600==0)for(UUID trader:poorest(traders,e)){
                    if(e.credits(trader)<8||s.get(trader,Canteen.PACKED_KEY)>=3||c.rationsAt(tick)>(night?4:8)||c.cash()<40)continue;
                    MaterialExchange exchange=new MaterialExchange(s,e);
                    for(UUID cook:poorest(cooks,e))if(s.get(cook,Canteen.PACKED_KEY)>=4){
                        var order=exchange.offer(cook,trader,Canteen.PACKED_KEY,2,8,tick);if(order!=null&&exchange.accept(trader,order,tick)){var resell=c.rationSupply(trader,tick,night);if(resell!=null){check(c.supplyRations(trader,resell,tick,night));foodSupply+=2;}break;}
                    }
                }
                if((central||night)&&offset%600==0)for(UUID p:poorest(cooks,e)){
                    int held=s.get(p,Canteen.PACKED_KEY);if(held<3||e.credits(p)>=20&&held<5)continue;
                    var quote=c.rationSupply(p,tick,night);if(quote!=null){check(c.supplyRations(p,quote,tick,night));foodSupply+=2;}
                }
                if(central||night){
                    for(UUID p:cooks){
                        var job=c.job(p);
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
                    for(int i:new int[]{0,1,4,5}){
                        if(i>=4&&foodNoStock<4)continue;
                        var plot=u.plot(i);
                        if(plot!=null&&tick>=plot.ready())for(UUID p:growers)if(u.owns(p,i,plot)&&u.harvest(p,i,plot,tick,REAL_DAY)){crops+=plot.yield();if(i>=4)annexCrops+=plot.yield();break;}
                        if(u.plot(i)==null)for(int j=0;j<growers.size();j++){
                            UUID p=growers.get((plotTurn+j)%growers.size());
                            if(s.get(p,"seed")>0&&e.credits(p)>=u.fee()&&(u.left(day)>0||u.south().left(day)>0)&&(u.draw(p,day)||u.south().draw(p,tick))&&u.filterWithOperator(p,u.fee(),u.operator(tick),tick)){check(u.plant(p,i,tick,false,99));plotTurn=(plotTurn+j+1)%growers.size();break;}
                        }
                    }
                }
                // Owners can stage real surplus food without a trader
                // financing the inventory. Approval is a distinct profession
                // action and its commission only settles on actual sale.
                if(expand&&offset>=12000&&offset<17400&&offset%600==0&&offHoursFoodMisses>=4){
                    for(UUID broker:poorest(traders,e)){
                        if(s.get(broker,"night_locker_broker_id")!=0||s.get(broker,"night_locker_broker_day")>day)continue;
                        if(locker.brokerQuote(broker,tick)==null&&locker.stock()<=NightLocker.CAP-NightLocker.LOT)
                            for(UUID cook:poorest(cooks,e)){
                                int held=s.get(cook,Canteen.PACKED_KEY);
                                if(held<2||held==2&&c.needs(cook).hunger()<=16||c.needs(cook).hunger()<=12)continue;
                                var q=locker.deposit(cook,tick);if(q!=null){check(locker.load(cook,q,tick));lockerLoads++;break;}
                            }
                        var q=locker.brokerQuote(broker,tick);if(q!=null){check(locker.broker(broker,q,tick));lockerBrokered++;}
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
                            if(u.left(day)==0&&u.south().left(day)==0)drawBlocks++;
                            if(s.get(p,"clean_water")>0||s.get(p,"raw_water")>0&&u.filterWithOperator(p,u.fee(),u.operator(tick),tick)||(u.draw(p,day)||u.south().draw(p,tick))&&u.filterWithOperator(p,u.fee(),u.operator(tick),tick))
                                drank=c.drinkBottle(p,false,0,0).consumed();
                            if(!drank){var barter=u.barterQuote(p,day);if(barter!=null&&u.filterBarter(p,barter,day)){barters++;drank=c.drinkBottle(p,false,0,0).consumed();}}
                            if(!drank&&(central||night)){
                                var q=night?c.nightQuote(p,Canteen.Purchase.WATER,tick):c.quote(p,Canteen.Purchase.WATER,day);
                                drank=q!=null&&(night?c.consumeNight(p,q,tick):c.consume(p,q,day));
                            }
                            if(!drank&&(central||night)){
                                var q=night?c.nightQuote(p,Canteen.Purchase.RELIEF,tick):c.quote(p,Canteen.Purchase.RELIEF,day);
                                if(q!=null&&q.drink()&&(night?c.consumeNight(p,q,tick):c.consume(p,q,day))){drank=true;if(q.food())meals++;}
                            }
                            if(!drank){waterMisses++;if(e.credits(p)<u.fee())unableToPay++;if(u.left(day)==0&&u.south().left(day)==0&&s.get(p,"raw_water")==0&&s.get(p,"clean_water")==0)noDraw++;}
                        }
                        if(c.needs(p).hunger()<=12){
                            boolean ate=false;
                            if(c.eatPacked(p)){meals++;ate=true;}
                            if(!ate)for(int grade=1;grade<=3&&!ate;grade++)ate=c.eatProduce(p,grade);
                            if(!ate){
                                // Genuine peer sale of surplus vegetables at 2 cr (water cost recovered).
                                for(UUID grower:growers){
                                    if(ate)break;if(grower.equals(p)||s.get(grower,"beet1")<2)continue;
                                    MaterialExchange trade=new MaterialExchange(s,e);var offer=trade.offer(grower,p,"beet1",1,2,tick);
                                    if(offer!=null&&trade.accept(p,offer,tick))ate=c.eatProduce(p,1);
                                }
                            }
                            if(!ate&&expand){
                                for(UUID cook:cooks){
                                    if(ate)break;if(cook.equals(p)||s.get(cook,Canteen.PACKED_KEY)<2)continue;
                                    MaterialExchange trade=new MaterialExchange(s,e);
                                    var offer=trade.offer(cook,p,Canteen.PACKED_KEY,1,6,tick);
                                    if(offer!=null&&trade.accept(p,offer,tick)&&c.eatPacked(p)){ate=true;meals++;}
                                }
                            }
                            if(!ate&&NightLocker.salesShift(tick)){
                                var q=locker.quote(p,tick);
                                if(q!=null&&locker.buy(p,q,tick)){lockerSales++;lockerSellerWages+=NightLocker.SELLER_PAY;if(q.broker()!=null)lockerCommissions+=NightLocker.COMMISSION;check(c.eatPacked(p));meals++;ate=true;}
                            }
                            if(!ate&&(central||night)){
                                var q=night?c.nightQuote(p,Canteen.Purchase.RATION,tick):c.quote(p,Canteen.Purchase.RATION,day);
                                if(q!=null&&(night?c.consumeNight(p,q,tick):c.consume(p,q,day))){ate=true;meals++;}
                            }
                            if(!ate&&(central||night)){
                                var barter=c.mealBarter(p,tick,night);if(barter!=null&&c.barterMeal(p,barter,tick,night)){ate=true;meals++;foodBarters++;}
                            }
                            if(!ate&&(central||night)){
                                var q=night?c.nightQuote(p,Canteen.Purchase.RELIEF,tick):c.quote(p,Canteen.Purchase.RELIEF,day);
                                if(q!=null&&q.food()&&(night?c.consumeNight(p,q,tick):c.consume(p,q,day))){ate=true;meals++;}
                            }
                            if(!ate){foodMisses++;if(!central&&!night)offHoursFoodMisses++;if(e.credits(p)<5)foodNoCash++;if(c.rationsAt(tick)==0)foodNoStock++;}
                        }
                        minHunger=Math.min(minHunger,c.needs(p).hunger());minThirst=Math.min(minThirst,c.needs(p).thirst());
                    }
                }
                if(offset==20000){check(c.restock(day)&&!c.restock(day));check(u.restock(day));check(e.export(day)&&!e.export(day));}
                int held=0;for(UUID p:ids)held+=s.get(p,Canteen.PACKED_KEY);
                check(initial+produced==c.rations()+c.nightRations()+NightSupply.incomingRations(s)+FosaDispatch.incoming(s)+locker.stock()+held+meals+npcMeals);
                check(c.cash()>=0&&c.rations()<=30&&c.nightRations()+NightSupply.incomingRations(s)<=NightSupply.RATION_CAP&&u.left(day)>=0);
            }
            southDraws+=u.south().used(day);southBatches+=u.south().batches(day);
            check(southStart+SouthIntake.BATCH*u.south().batches(day)==u.south().used(day)+u.south().left(day)&&u.south().batches(day)<=SouthIntake.MAX_BATCHES&&u.south().left(day)<=SouthIntake.MAX_STOCK);
            check(lockerLoads*NightLocker.LOT-lockerSales==locker.stock()&&lockerSellerWages==lockerSales*NightLocker.SELLER_PAY&&lockerBrokered<=lockerLoads&&lockerCommissions<=lockerBrokered*NightLocker.LOT*NightLocker.COMMISSION);
            System.out.println("ND_POPULATION_LOCKER day="+day+" loads="+lockerLoads+" sales="+lockerSales+" held="+locker.stock()+" closedMisses="+offHoursFoodMisses+" brokered="+lockerBrokered+" commissions="+lockerCommissions);
            check(pumpDeliveries<=pumpOrders&&pumpOrders<=2*(day+1)&&pumpBrokerWages==pumpOrders*PumpFreight.BROKER&&pumpCourierWages==pumpDeliveries*PumpFreight.COURIER);
            check(pumpOrders-pumpDeliveries==(hydraulicPending(s)?1:0));
            System.out.println("ND_POPULATION_HYDRAULIC day="+day+" clients="+u.drawClients(day)+" highMarker="+s.global("pump_high_demand_day")+" orders="+pumpOrders+" delivered="+pumpDeliveries+" pending="+hydraulicPending(s));
            System.out.println("ND_POPULATION_SOUTH day="+day+" batches="+u.south().batches(day)+" draws="+u.south().used(day));
            System.out.println("ND_POPULATION_DAY "+day+" cash="+ids.stream().map(e::credits).toList()+" utility="+s.global("utility_cash")+" market="+e.stock(ResidentEconomy.Material.SCRAP)+"/"+e.stock(ResidentEconomy.Material.COMPONENT)+" misses="+foodMisses+"/"+waterMisses+" waste="+wasteWages+" freight="+freightRuns+" mixed="+mixedBatches);
            s=new ResidentStore(file);e=new ResidentEconomy(s);c=new Canteen(s,e);u=new UtilityService(s,e);sewer=new SewerFood(s,e);
            for(UUID p:ids)check(e.credits(p)>=0&&e.used(p)<=e.capacity(p));
        }
        int finalCash=ids.stream().mapToInt(e::credits).sum(),poor=0;for(UUID p:ids)if(e.credits(p)<4)poor++;
        int stock=e.stock(ResidentEconomy.Material.SCRAP),utilityCash=s.global("utility_cash"),operatorWages=s.global("utility_operator_wages");
        // A total wallet balance conceals the labor bottleneck. Report the
        // distribution separately; this is diagnostic, not a salary grant.
        final ResidentEconomy finalEconomy=e;
        for(var role:ResidentEconomy.Career.values()){
            var members=ids.stream().filter(id->finalEconomy.career(id)==role).toList();
            if(members.isEmpty())continue;
            var balances=members.stream().map(finalEconomy::credits).sorted().toList();
            int cash=balances.stream().mapToInt(Integer::intValue).sum();
            long low=balances.stream().filter(value->value<4).count();
            System.out.println("ND_POPULATION_CAREER people="+people+" role="+role.name()+" count="+members.size()+" cash="+cash+" low="+low+" min="+balances.getFirst()+" max="+balances.getLast());
        }
        Files.delete(file);Files.delete(dir);
        return new Pressure(people,foodMisses,foodBarters,foodSupply,foodNoCash,foodNoStock,waterMisses,unableToPay,noDraw,barters,operatorWages,drawBlocks,meals,crops,produced,npcMeals,minHunger,minThirst,pumpRepairs,partsPurchases,publicRepairs,reimbursedRepairs,privateServings,wasteWages,marketIncome,freightRuns,freightWages,mixedBatches,finalCash,poor,stock,utilityCash,southDraws,southBatches,southScreens,annexRations,annexCrops,coopDeliveries,coopWages,pumpOrders,pumpDeliveries,pumpBrokerWages,pumpCourierWages,offHoursFoodMisses,lockerLoads,lockerSales,lockerSellerWages,lockerBrokered,lockerCommissions,nightDeliveries,earlyNightDeliveries);
    }
    public static void main(String[] args)throws Exception{
        Pressure earned=run(24,true,4);
        System.out.println("ND_PAPER_POPULATION_PRESSURE "+earned);
        check(earned.people==24&&earned.marketIncome>0&&earned.privateServings>0&&earned.freightRuns==8&&earned.pumpRepairs>=12);
        // Bounds from the earned-resident pressure run, not a claim of
        // human-client capacity. Keep some headroom for legitimate tuning.
        check(earned.foodMisses<=10&&earned.waterMisses<=20&&earned.noDraw<=10);
        check(earned.minHunger>=10&&earned.minThirst>=10&&earned.poor<=8);
        check(earned.foodSupply>0&&earned.operatorWages>0&&earned.mixedBatches>0);
        // Under this specific earned demand curve neither extension is needed.
        check(earned.southDraws==0&&earned.southBatches==0&&earned.annexRations==0&&earned.annexCrops==0&&earned.coopDeliveries==0&&earned.pumpOrders==0&&earned.pumpDeliveries==0&&earned.lockerLoads==0&&earned.lockerSales==0&&earned.earlyNightDeliveries==0);
        System.out.println("ND_PAPER_POPULATION_PRESSURE_PASS checks="+checks);
    }
}
