package dev.cyberspace.workshop;

import dev.cyberspace.Cyberspace;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Cyberspace.ID)
@PrefixGameTestTemplate(false)
public final class MetroFreightGameTests {
    private static WorkshopLedger fixture(GameTestHelper h,UUID... players){
        var reg=h.getLevel().registryAccess();
        var l=new WorkshopLedger();l.bindMap();l.enableInventory();l.enableSewer();l.enableBioFood();l.enableAgriculture();
        // Isolated synthetic ledger, never mutate an installed or production save.
        var tag=l.save(new CompoundTag(),reg);tag.putBoolean("AlphaInstalled",true);tag.putBoolean("UrbanEnabled",true);tag.putBoolean("MetroEnabled",true);
        l=WorkshopLedger.load(tag,reg);for(var id:players)l.alphaArrival(id);l.advance(true,false);return l;
    }
    private static WorkshopLedger reload(GameTestHelper h,WorkshopLedger l){var reg=h.getLevel().registryAccess();return WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);}
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroFreightCustody(GameTestHelper h){
        var a=UUID.randomUUID();var b=UUID.randomUUID();var lot=UUID.randomUUID();var l=fixture(h,a,b);
        var r=MetroFreight.Route.WEST;int cash=l.budget(),stock=l.merchantScrap(),dest=l.metroFoundry.scrap(),core=l.scrap(),merchant=l.merchantBudget();
        h.assertTrue(l.reserveDelivery(lot,a,2,r)&&l.reservedDeliveryBudget()==12+r.wage(2),"Real stock and budget reservation");
        h.assertTrue(!l.reserveDelivery(UUID.randomUUID(),a,1,MetroFreight.Route.EAST)&&!l.canAcceptJob(a,false),"One ordinary reservation");
        h.assertTrue(!l.pickUpDelivery(lot,a,"merchant")&&!l.pickUpDelivery(lot,b,r.origin)&&l.pickUpDelivery(lot,a,r.origin),"Correct account and physical route origin");
        h.assertTrue(l.merchantScrap()==stock-2&&!l.completeDelivery(lot,a,r.destination),"Custody not settlement");
        h.assertTrue(!l.inspectFreight(lot,b,r)&&!l.inspectFreight(lot,a,MetroFreight.Route.EAST)&&l.inspectFreight(lot,a,r),"Correct inspection and account");
        l=reload(h,l);var restored=l.activeDelivery(a);
        h.assertTrue(MetroFreight.route(restored)==r&&l.freightInspected(restored)&&!l.inspectFreight(lot,a,r),"Persisted route and inspection");
        h.assertTrue(!l.completeDelivery(lot,a,"workshop")&&l.completeDelivery(lot,a,r.destination)&&!l.completeDelivery(lot,a,r.destination),"No old station or replay");
        h.assertTrue(l.budget()==cash-12-r.wage(2)&&l.metroFoundry.scrap()==dest+2&&l.scrap()==core&&l.merchantBudget()==merchant+12&&l.credits(a)==r.wage(2)&&l.daily(a).ordinary()==1,"Conserved treasury, goods and quota");
        var second=UUID.randomUUID();h.assertTrue(l.reserveDelivery(second,b,1,MetroFreight.Route.EAST)&&l.pickUpDelivery(second,b,MetroFreight.Route.EAST.origin),"Second itinerary");
        int after=l.merchantScrap();
        h.assertTrue(!l.returnDelivery(second,b,"merchant",1)&&l.returnDelivery(second,b,MetroFreight.Route.EAST.origin,1)&&l.merchantScrap()==after+1,"Return only to original route");
        h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroPumpWear(GameTestHelper h){
        var u=new MetroUtility();u.imported(4);u.imported(4);u.imported(3);
        h.assertTrue(u.importLimit()==1&&!u.degraded()&&!u.repair(),"Wear only from actual imports");
        u.imported(1);h.assertTrue(u.degraded()&&u.importLimit()==1,"Emergency degraded capacity");
        var restored=new MetroUtility();restored.load(u.save());restored.imported(1);
        h.assertTrue(restored.wear()==12&&restored.repair()&&!restored.repair()&&restored.importLimit()==4,"Restart, bounded capacity and repair");
        var a=UUID.randomUUID();var l=fixture(h,a);
        l.welcome.start(a);l.welcome.complete(a,WelcomeContract.Path.TECHNICAL);l.welcome.claim(a);l.welcome.chooseFocus(a,WorkshopLedger.Profession.MECHANIC);
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);var row=new CompoundTag();row.putInt("XP",DistrictBalance.professionThreshold(2));row.putLong("Day",DistrictBalance.day());tag.getCompound("MechanicProgress").put(a.toString(),row);
        var wear=new CompoundTag();wear.putInt("Wear",12);tag.put("MetroUtility",wear);l=WorkshopLedger.load(tag,reg);
        var bag=new SimpleContainer(9);int cash=l.budget();h.assertTrue(!l.repairMetroPump(a,bag,9),"No free repair");
        bag.setItem(0,new ItemStack(WorkshopContent.REPAIR_KIT.get()));h.assertTrue(l.repairMetroPump(a,bag,9)&&bag.isEmpty()&&l.budget()==cash-MetroUtility.PAY&&l.credits(a)==MetroUtility.PAY,"Repair consumes kit and existing budget");
        l=reload(h,l);h.assertTrue(!l.metroUtility.degraded()&&!l.repairMetroPump(a,bag,9),"Repair persisted, no duplicate");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroFoundryProduction(GameTestHelper h){
        var a=UUID.randomUUID();var l=fixture(h,a);
        l.welcome.start(a);l.welcome.complete(a,WelcomeContract.Path.TECHNICAL);l.welcome.claim(a);l.welcome.chooseFocus(a,WorkshopLedger.Profession.MECHANIC);
        var bag=new SimpleContainer(9);int core=l.scrap(),cash=l.budget();
        h.assertTrue(!l.acceptFoundry(a,1)&&l.buyFoundryKit(a,bag,9)==WorkshopLedger.Trade.NO_STOCK,"No production or retail without physical stock");
        h.assertTrue(StarterGuide.ordinary(l,a,bag,9).stream().noneMatch(o->o.title().equals("Fundición")),"No fictitious foundry offer");
        l.metroFoundry.receive(2,1);
        h.assertTrue(StarterGuide.ordinary(l,a,bag,9).stream().anyMatch(o->o.title().equals("Fundición")&&o.target().equals(MetroFoundryService.BENCH)),"Live foundry offer directs to actual bench");
        h.assertTrue(l.acceptFoundry(a,1)&&l.budget()==cash-MetroFoundry.PAY&&!l.canAcceptJob(a,false)&&l.metroFoundry.scrap()==2,"Stock and wages reserved");
        var job=l.metroFoundry.job();l=reload(h,l);
        h.assertTrue(l.metroFoundry.job().equals(job)&&l.completeFoundry(a,job.id())&&!l.completeFoundry(a,job.id()),"Persisted reservation settles once");
        h.assertTrue(l.scrap()==core&&l.metroFoundry.scrap()==0&&l.metroFoundry.electronics()==0&&l.metroFoundry.kits()==1&&l.credits(a)==MetroFoundry.PAY,"Inputs transformed locally, no duplicate core stock");
        l=reload(h,l);h.assertTrue(l.metroFoundry.kits()==1&&l.buyFoundryKit(a,bag,9)==WorkshopLedger.Trade.NO_FUNDS,"Output persisted; retail cannot mint credit");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroMealDistribution(GameTestHelper h){
        var a=UUID.randomUUID();var l=fixture(h,a);
        l.welcome.start(a);l.welcome.complete(a,WelcomeContract.Path.LOGISTICS);l.welcome.claim(a);l.welcome.chooseFocus(a,WorkshopLedger.Profession.LOGISTICS);
        var r=MetroMeals.Route.FOUNDRY;int central=l.rations(),food=l.foodBudget(),cash=l.budget();
        h.assertTrue(l.mealShipmentOffer(a,r)&&l.rations()==central&&l.budget()==cash,"Read-only quote cannot buy stock");
        h.assertTrue(StarterGuide.ordinary(l,a,new SimpleContainer(9),9).stream().anyMatch(o->o.title().equals("Comidas · "+r.label)),"Canteen job discoverable");
        h.assertTrue(l.pickupMealShipment(a,r)&&l.rations()==central-4&&l.foodBudget()==food+12&&l.budget()==cash-12-r.wage&&!l.canAcceptJob(a,false),"Four real rations purchased once, wages funded");
        h.assertTrue(!l.mealShipmentOffer(a,r),"No duplicate offer while in custody");
        h.assertTrue(l.returnMealShipment(a)&&l.mealShipmentOffer(a,r)&&l.pickupMealShipment(a,r)&&l.rations()==central-4&&l.budget()==cash-12-r.wage,"Returned lot not repurchased");
        l=reload(h,l);
        h.assertTrue(l.metroMeals.carrying(a)&&!l.deliverMealShipment(a,MetroMeals.Route.DOCK)&&l.deliverMealShipment(a,r)&&!l.deliverMealShipment(a,r),"Destination and replay validated");
        h.assertTrue(l.metroMeals.stock(r)==4&&l.credits(a)==r.wage,"Physical local inventory");
        var bag=new SimpleContainer(9);h.assertTrue(l.buyRegionalMeal(a,bag,9,r)==WorkshopLedger.Trade.BOUGHT&&l.metroMeals.stock(r)==3&&l.rations()==central-4&&l.budget()==cash-12-r.wage+5,"Retail only consumes local stock");
        var m=l.metroMeals;var b=MetroMeals.Break.RHEA;m.beginDay(0);
        h.assertTrue(!m.serve(b,7999)&&m.serve(b,8000)&&!m.serve(b,8001)&&m.stock(r)==2,"Named worker consumes once during actual break");
        m.beginDay(1);h.assertTrue(m.missed(r)==0&&m.served(r)==0,"An absent employee is not a confirmed missed meal");
        var restored=new MetroMeals();restored.load(m.save(),WorkshopLedger.DAY);h.assertTrue(restored.stock(r)==2&&restored.missed(r)==0,"Local stock and observed history persist");
        var empty=new MetroMeals();empty.beginDay(0);h.assertTrue(empty.observe(MetroMeals.Break.RHEA,8000)&&!empty.observe(MetroMeals.Break.RHEA,8001)&&!empty.serve(MetroMeals.Break.RHEA,8001),"A physical visit with no food is observed exactly once");
        empty.beginDay(1);h.assertTrue(empty.missed(r)==1&&empty.missed(MetroMeals.Route.DOCK)==0,"Only observed unserved meal is counted");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroPumpKitChain(GameTestHelper h){
        var a=UUID.randomUUID();var b=UUID.randomUUID();var m=UUID.randomUUID();var l=fixture(h,a,b,m);
        for(var courier:new UUID[]{a,b}){
            l.welcome.start(courier);l.welcome.complete(courier,WelcomeContract.Path.LOGISTICS);l.welcome.claim(courier);l.welcome.chooseFocus(courier,WorkshopLedger.Profession.LOGISTICS);
        }
        l.welcome.start(m);l.welcome.complete(m,WelcomeContract.Path.TECHNICAL);l.welcome.claim(m);l.welcome.chooseFocus(m,WorkshopLedger.Profession.MECHANIC);
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);
        var row=new CompoundTag();row.putInt("XP",DistrictBalance.professionThreshold(2));row.putLong("Day",DistrictBalance.day());tag.getCompound("MechanicProgress").put(m.toString(),row);
        var wear=new CompoundTag();wear.putInt("Wear",12);tag.put("MetroUtility",wear);
        tag.getCompound("MetroFoundry").putInt("Kits",2);l=WorkshopLedger.load(tag,reg);
        int cash=l.budget();
        h.assertTrue(l.pumpKitOffer(a)&&StarterGuide.ordinary(l,a,new SimpleContainer(9),9).stream().anyMatch(o->o.title().equals("Repuesto de bombeo")),"Discoverable genuine demand");
        h.assertTrue(l.pickupPumpKit(a)&&l.metroFoundry.kits()==1&&l.budget()==cash-MetroKitFreight.WAGE&&l.credits(a)==0&&!l.canAcceptJob(a,false),"One kit removed, paid only on delivery");
        h.assertTrue(!l.pickupPumpKit(b)&&!l.deliverPumpKit(b),"Custody cannot be stolen by another account");
        l=reload(h,l);
        h.assertTrue(l.metroKitFreight.carrying(a)&&l.returnPumpKit(a)&&l.pickupPumpKit(b)&&l.metroFoundry.kits()==1&&l.budget()==cash-MetroKitFreight.WAGE,"Persisted and returned lot never repurchased");
        h.assertTrue(l.deliverPumpKit(b)&&!l.deliverPumpKit(b)&&l.metroKitFreight.stocked()&&l.credits(b)==MetroKitFreight.WAGE,"Single settlement and destination stock");
        l=reload(h,l);var bag=new SimpleContainer(9);
        h.assertTrue(l.repairMetroPump(m,bag,9)&&!l.metroKitFreight.stocked()&&!l.metroUtility.degraded()&&bag.isEmpty()&&l.credits(m)==MetroKitFreight.LABOR&&l.budget()==cash-MetroKitFreight.WAGE-MetroKitFreight.LABOR,"Local industrial kit consumed by independent mechanic");
        l=reload(h,l);h.assertTrue(!l.repairMetroPump(m,bag,9)&&!l.metroKitFreight.stocked(),"No repair replay after restart");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroGalleryCollective(GameTestHelper h){
        var s=UUID.randomUUID();var a=UUID.randomUUID();var b=UUID.randomUUID();var m=UUID.randomUUID();var l=fixture(h,s,a,b,m);
        l.welcome.start(s);l.welcome.complete(s,WelcomeContract.Path.RECOVERY);l.welcome.claim(s);l.welcome.chooseFocus(s,WorkshopLedger.Profession.RECOVERY);
        for(var courier:new UUID[]{a,b}){
            l.welcome.start(courier);l.welcome.complete(courier,WelcomeContract.Path.LOGISTICS);l.welcome.claim(courier);l.welcome.chooseFocus(courier,WorkshopLedger.Profession.LOGISTICS);
        }
        l.welcome.start(m);l.welcome.complete(m,WelcomeContract.Path.TECHNICAL);l.welcome.claim(m);l.welcome.chooseFocus(m,WorkshopLedger.Profession.MECHANIC);
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);
        var row=new CompoundTag();row.putInt("XP",DistrictBalance.professionThreshold(2));row.putLong("Day",DistrictBalance.day());tag.getCompound("MechanicProgress").put(m.toString(),row);
        var wear=new CompoundTag();wear.putInt("Wear",12);tag.put("MetroUtility",wear);
        tag.getCompound("MetroFoundry").putInt("Kits",2);l=WorkshopLedger.load(tag,reg);
        l.agriculture.importDrinks(2);
        h.assertTrue(!l.metroMicrozones.open()&&!l.galleryWaterOffer(a)&&!l.inspectGallery(a),"Closed gallery and no unqualified survey");
        h.assertTrue(l.inspectGallery(s)&&!l.inspectGallery(s)&&!l.metroMicrozones.open(),"One collective survey");
        l=reload(h,l);
        h.assertTrue(l.metroMicrozones.surveyed()&&l.pickupPumpKit(a)&&l.deliverPumpKit(a)&&l.metroMicrozones.supplied()&&!l.metroMicrozones.open(),"Actual pump delivery advances only the second milestone");
        h.assertTrue(l.repairMetroPump(m,new SimpleContainer(9),9)&&l.metroMicrozones.open(),"Independent mechanic consumes delivered kit, opens gallery");
        l=reload(h,l);int source=l.agriculture.drinkingStock(),cash=l.budget();
        h.assertTrue(l.metroMicrozones.open()&&l.metroMicrozones.stock()==0&&l.galleryWaterOffer(b),"Restored public depot begins empty");
        h.assertTrue(l.pickupGalleryWater(b)&&l.agriculture.drinkingStock()==source-2&&l.budget()==cash-MetroMicrozones.WAGE&&!l.canAcceptJob(b,false)&&!l.pickupGalleryWater(a),"Real stock, wages and one custody");
        l=reload(h,l);
        h.assertTrue(l.returnGalleryWater(b)&&l.pickupGalleryWater(b)&&l.agriculture.drinkingStock()==source-2&&l.budget()==cash-MetroMicrozones.WAGE,"Returned load does not charge twice");
        h.assertTrue(!l.deliverGalleryWater(a)&&l.deliverGalleryWater(b)&&!l.deliverGalleryWater(b)&&l.metroMicrozones.stock()==2,"Only correct courier settles once");
        var bag=new SimpleContainer(9);h.assertTrue(l.buyGalleryWater(b,bag,9)==WorkshopLedger.Trade.BOUGHT&&l.metroMicrozones.stock()==1&&l.agriculture.drinkingStock()==source-2,"Purchase debits regional stock only");
        h.assertTrue(reload(h,l).metroMicrozones.stock()==1,"Stock and collective opening persist");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroSortingCollective(GameTestHelper h){
        var s=UUID.randomUUID();var c=UUID.randomUUID();var t=UUID.randomUUID();var m=UUID.randomUUID();
        var l=fixture(h,s,c,t,m);
        var people=new UUID[]{s,c,t,m};var paths=new WelcomeContract.Path[]{WelcomeContract.Path.RECOVERY,WelcomeContract.Path.LOGISTICS,WelcomeContract.Path.LOGISTICS,WelcomeContract.Path.TECHNICAL};
        var skills=new WorkshopLedger.Profession[]{WorkshopLedger.Profession.RECOVERY,WorkshopLedger.Profession.LOGISTICS,WorkshopLedger.Profession.TRADER,WorkshopLedger.Profession.MECHANIC};
        for(int i=0;i<people.length;i++){var id=people[i];l.welcome.start(id);l.welcome.complete(id,paths[i]);l.welcome.claim(id);l.welcome.chooseFocus(id,skills[i]);}
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);
        for(var key:new String[]{"RecoveryProgress","MechanicProgress"}){var row=new CompoundTag();row.putInt("XP",DistrictBalance.professionThreshold(2));row.putLong("Day",DistrictBalance.day());tag.getCompound(key).put((key.equals("RecoveryProgress")?s:m).toString(),row);}
        tag.getCompound("CharacterXP").putInt(s.toString(),DistrictBalance.threshold(6));tag.getCompound("Balances").putInt(s.toString(),20);l=WorkshopLedger.load(tag,reg);
        var materials=new SimpleContainer(9);
        materials.setItem(0,ResourceQuality.harvested(WorkshopContent.SCRAP.get(),4,1,2));materials.setItem(1,ResourceQuality.harvested(WorkshopContent.ELECTRONICS.get(),2,1,2));
        h.assertTrue(!l.buySortingMaterials(t,materials,9)&&!l.inspectSorting(c)&&l.inspectSorting(s)&&!l.inspectSorting(s),"Order and specialty enforced");
        if(l.metroRecovery.shipment(MetroRecovery.Route.SUMP)==null)l.metroRecovery.replenish(1000);
        var route=MetroRecovery.Route.SUMP;
        h.assertTrue(l.pickupRegionalSupply(c,route)&&!l.deliverRegionalSupply(c,route)&&l.inspectRegionalSupply(c,route)&&l.deliverRegionalSupply(c,route)&&l.metroSorting.supplied(),"Actual regional manifest, scale and delivery");
        l=reload(h,l);int cash=l.budget();
        var fake=new SimpleContainer(9);fake.setItem(0,ResourceQuality.retail(WorkshopContent.SCRAP.get(),4,1,2));fake.setItem(1,materials.getItem(1).copy());
        h.assertTrue(!l.buySortingMaterials(t,fake,9)&&l.budget()==cash&&l.buySortingMaterials(t,materials,9)&&materials.isEmpty()&&l.budget()==cash-160&&!l.buySortingMaterials(t,materials,9),"Original material, real cost and no duplicate");
        l=reload(h,l);var kits=new SimpleContainer(9);kits.setItem(0,new ItemStack(WorkshopContent.REPAIR_KIT.get(),1));
        h.assertTrue(!l.installSorting(m,kits,9)&&!l.metroSorting.open(),"Insufficient actual repair kits");
        kits.setItem(0,new ItemStack(WorkshopContent.REPAIR_KIT.get(),2));
        h.assertTrue(l.installSorting(m,kits,9)&&kits.isEmpty()&&l.metroSorting.open()&&l.budget()==cash-305&&!l.installSorting(m,kits,9),"Permanent opening after four professions");
        l=reload(h,l);var batch=new SimpleContainer(9);batch.setItem(0,ResourceQuality.harvested(WorkshopContent.SCRAP.get(),3,0,2));
        h.assertTrue(!l.processSorting(t,batch,9,MetroSorting.Mode.CLEAN_CH)&&l.processSorting(s,batch,9,MetroSorting.Mode.CLEAN_CH)&&InventoryOps.count(batch,9,WorkshopContent.SCRAP.get())==2&&ResourceQuality.firstGrade(batch,9,WorkshopContent.SCRAP.get())==1,"Conserved processing: three contaminated to two standard");
        h.assertTrue(l.processSorting(s,batch,9,MetroSorting.Mode.SELECT_CH)&&InventoryOps.count(batch,9,WorkshopContent.SCRAP.get())==1&&ResourceQuality.firstGrade(batch,9,WorkshopContent.SCRAP.get())==2&&!l.processSorting(s,batch,9,MetroSorting.Mode.SELECT_CH),"Selection consumes units and cannot repeat on selected output");
        h.assertTrue(l.credits(s)==12&&l.budget()==cash-297&&reload(h,l).metroSorting.used(l.activeTicks())==2,"Fees and work history persistent");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroCalderasFood(GameTestHelper h){
        var a=UUID.randomUUID();var b=UUID.randomUUID();var l=fixture(h,a,b);
        l.welcome.start(a);l.welcome.complete(a,WelcomeContract.Path.LOGISTICS);l.welcome.claim(a);l.welcome.chooseFocus(a,WorkshopLedger.Profession.LOGISTICS);
        var route=MetroMeals.Route.CALDERAS;int central=l.rations(),cash=l.budget();
        h.assertTrue(MetroMeals.diners(route)==3&&l.metroMeals.marketShortage(6000)&&!l.metroMeals.marketShortage(5999)&&!l.metroMeals.marketShortage(15000),"Lunch shortage is timed and stock dependent");
        h.assertTrue(l.metroMeals.stock(route)==0&&l.pickupMealShipment(a,route)&&l.rations()==central-4&&l.budget()==cash-12-route.wage,"Real source and paid shipment");
        l=reload(h,l);
        h.assertTrue(!l.deliverMealShipment(a,MetroMeals.Route.FOUNDRY)&&l.deliverMealShipment(a,route)&&l.metroMeals.stock(route)==4&&!l.metroMeals.marketShortage(6000),"Delivery only to proper market; scarcity clears");
        var meals=l.metroMeals;meals.beginDay(0);
        h.assertTrue(meals.serve(MetroMeals.Break.TESS,8000)&&!meals.serve(MetroMeals.Break.TESS,8001)&&meals.serve(MetroMeals.Break.SIMON,10600)&&meals.serve(MetroMeals.Break.BASTIAN,13200)&&meals.served(route)==3&&meals.stock(route)==1&&meals.marketShortage(13200),"Three actual worker meals trigger shortage again");
        h.assertTrue(!meals.consume(route,2)&&meals.stock(route)==1,"No partial theft from one ration");
        meals.beginDay(1);h.assertTrue(meals.missed(route)==0&&meals.served(route)==0,"Daily meal history");
        var saved=meals.save();var restored=new MetroMeals();restored.load(saved,WorkshopLedger.DAY);h.assertTrue(restored.stock(route)==1,"Market stock persists separately");
        // A separate fixture is moved to the night phase; no fake global stock.
        var night=l.save(new CompoundTag(),h.getLevel().registryAccess());night.putLong("ActiveTicks",18000);var nightMeals=night.getCompound("MetroMeals");nightMeals.putIntArray("Stock",new int[]{0,0,4});nightMeals.putLong("Day",0);nightMeals.putInt("Served",0);nightMeals.putInt("Missed",0);
        var nightLedger=WorkshopLedger.load(night,h.getLevel().registryAccess());int before=nightLedger.rations();var loot=new SimpleContainer(9);
        h.assertTrue(nightLedger.metroTheft(b,loot,9,MetroCrime.Site.CALDERAS,false)&&nightLedger.rations()==before&&nightLedger.metroMeals.stock(route)==2&&MetroCrime.stolen(loot.getItem(0)),"Night raid withdraws real local rations, not central food");
        h.assertTrue(!nightLedger.metroTheft(a,loot,9,MetroCrime.Site.CALDERAS,false)&&nightLedger.metroMeals.stock(route)==2,"No repeated raid in same depot and day");
        var legacy=new CompoundTag();legacy.putIntArray("Stock",new int[]{2,3});legacy.putLong("Day",-1);var old=new MetroMeals();old.load(legacy,0);h.assertTrue(old.stock(route)==0&&old.stock(MetroMeals.Route.FOUNDRY)==2&&old.stock(MetroMeals.Route.DOCK)==3,"Old two-route ledger extends without stock creation");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroSubstationChain(GameTestHelper h){
        var s=UUID.randomUUID();var t=UUID.randomUUID();var m=UUID.randomUUID();var c=UUID.randomUUID();var other=UUID.randomUUID();
        var l=fixture(h,s,t,m,c,other);
        var people=new UUID[]{s,t,m,c,other};var paths=new WelcomeContract.Path[]{WelcomeContract.Path.RECOVERY,WelcomeContract.Path.LOGISTICS,WelcomeContract.Path.TECHNICAL,WelcomeContract.Path.LOGISTICS,WelcomeContract.Path.LOGISTICS};
        var skills=new WorkshopLedger.Profession[]{WorkshopLedger.Profession.RECOVERY,WorkshopLedger.Profession.TRADER,WorkshopLedger.Profession.MECHANIC,WorkshopLedger.Profession.LOGISTICS,WorkshopLedger.Profession.LOGISTICS};
        for(int i=0;i<people.length;i++){var id=people[i];l.welcome.start(id);l.welcome.complete(id,paths[i]);l.welcome.claim(id);l.welcome.chooseFocus(id,skills[i]);}
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);
        for(var key:new String[]{"RecoveryProgress","MechanicProgress"}){var row=new CompoundTag();row.putInt("XP",DistrictBalance.professionThreshold(2));row.putLong("Day",DistrictBalance.day());tag.getCompound(key).put((key.equals("RecoveryProgress")?s:m).toString(),row);}
        l=WorkshopLedger.load(tag,reg);int cash=l.budget();
        var parts=new SimpleContainer(9);parts.setItem(0,ResourceQuality.harvested(WorkshopContent.ELECTRONICS.get(),2,1,2));parts.setItem(1,ResourceQuality.harvested(WorkshopContent.SCRAP.get(),2,1,2));
        h.assertTrue(!l.inspectSubstation(t)&&l.inspectSubstation(s)&&!l.inspectSubstation(s)&&!l.supplySubstation(t,parts,9),"Real selected material required after independent survey");
        parts.setItem(0,ResourceQuality.harvested(WorkshopContent.ELECTRONICS.get(),2,2,2));
        h.assertTrue(l.supplySubstation(t,parts,9)&&parts.isEmpty()&&l.budget()==cash-130,"Selected parts and shielding consumed");
        l=reload(h,l);var kits=new SimpleContainer(9);kits.setItem(0,new ItemStack(WorkshopContent.REPAIR_KIT.get(),2));
        h.assertTrue(l.installSubstation(m,kits,9)&&kits.isEmpty()&&l.metroSubstation.open()&&l.budget()==cash-275&&!l.installSubstation(m,kits,9),"Permanent rehabilitation and cost");
        var batch=new SimpleContainer(9);batch.setItem(0,ResourceQuality.retail(WorkshopContent.ELECTRONICS.get(),3,1,1));
        h.assertTrue(!l.certifySubstationLot(t,batch,9),"No repurchased goods");
        batch.setItem(0,ResourceQuality.harvested(WorkshopContent.ELECTRONICS.get(),3,1,1));
        int before=l.metroFoundry.electronics();
        h.assertTrue(l.certifySubstationLot(t,batch,9)&&batch.isEmpty()&&l.metroSubstation.reserved()==3&&l.metroFoundry.electronics()==before&&l.budget()==cash-375,"Physical lot and escrow; no remote refill");
        h.assertTrue(l.pickupSubstation(c)&&!l.pickupSubstation(other)&&!l.canAcceptJob(c,false)&&!l.deliverSubstation(c),"Exclusive cargo and mandatory weighing");
        l=reload(h,l);h.assertTrue(l.returnSubstation(c)&&l.pickupSubstation(other)&&l.budget()==cash-375&&!l.inspectSubstationFreight(c),"Reassigned cargo is not purchased twice");
        h.assertTrue(l.inspectSubstationFreight(other)&&!l.inspectSubstationFreight(other)&&l.deliverSubstation(other)&&!l.deliverSubstation(other)&&l.metroFoundry.electronics()==before+3&&l.credits(other)==40&&l.metroSubstation.reserved()==0,"Single freight settlement and actual foundry receipt");
        l=reload(h,l);h.assertTrue(l.metroSubstation.open()&&!l.metroSubstation.prepared()&&l.metroFoundry.electronics()==before+3&&l.metroSubstation.wear()==1,"Persistent completion, actual wear and conserved components");
        // Exercise six actual checked lots through the state machine, not an elapsed-time failure.
        var station=new MetroSubstation();station.survey(s);station.supply(t);station.install(m);
        for(int i=0;i<MetroSubstation.WEAR_LIMIT;i++){
            h.assertTrue(station.prepare()&&station.pickup(c,6000)&&station.release(c)&&station.wear()==i,"Returning cargo is not wear");
            h.assertTrue(station.pickup(other,6000)&&station.inspect(other,6001)&&station.deliver(other,6002),"One checked shipment advances wear");
        }
        h.assertTrue(station.open()&&!station.operational()&&!station.prepare()&&station.wear()==6,"Six lots suspend certification, not public access");
        var exhausted=l.save(new CompoundTag(),reg);exhausted.getCompound("MetroSubstation").putInt("Wear",6);exhausted.putInt("Budget",400);l=WorkshopLedger.load(exhausted,reg);
        var repair=new SimpleContainer(9);
        h.assertTrue(!l.maintainSubstation(m,repair,9)&&!l.substationDemand(),"No free recalibration");
        repair.setItem(0,new ItemStack(WorkshopContent.REPAIR_KIT.get()));int maintenanceCash=l.budget();
        h.assertTrue(l.maintainSubstation(m,repair,9)&&repair.isEmpty()&&l.metroSubstation.operational()&&l.budget()==maintenanceCash-65&&!l.maintainSubstation(m,repair,9),"Maintenance consumes kit and real treasury once");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroTriageChain(GameTestHelper h){
        var med=UUID.randomUUID();var mech=UUID.randomUUID();var c=UUID.randomUUID();var alt=UUID.randomUUID();var patient=UUID.randomUUID();
        var l=fixture(h,med,mech,c,alt,patient);
        var people=new UUID[]{med,mech,c,alt,patient};var skills=new WorkshopLedger.Profession[]{WorkshopLedger.Profession.RIPPERDOC,WorkshopLedger.Profession.MECHANIC,WorkshopLedger.Profession.LOGISTICS,WorkshopLedger.Profession.LOGISTICS,WorkshopLedger.Profession.COOK};
        for(int i=0;i<people.length;i++){var id=people[i];l.welcome.start(id);l.welcome.complete(id,i<2?WelcomeContract.Path.TECHNICAL:i==4?WelcomeContract.Path.FOOD:WelcomeContract.Path.LOGISTICS);l.welcome.claim(id);l.welcome.chooseFocus(id,skills[i]);}
        h.assertTrue(!l.inspectTriage(med)&&!l.triageFreightOffer(c),"Ward initially closed; unaccredited medic cannot approve");
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);
        var row=new CompoundTag();row.putInt("XP",DistrictBalance.professionThreshold(2));row.putLong("Day",DistrictBalance.day());tag.getCompound("MechanicProgress").put(mech.toString(),row);
        tag.getCompound("ClinicalPractice").putInt(med.toString(),3);tag.getCompound("Balances").putInt(patient.toString(),60);l=WorkshopLedger.load(tag,reg);
        int cash=l.budget();var kits=new SimpleContainer(9);kits.setItem(0,new ItemStack(WorkshopContent.REPAIR_KIT.get(),2));
        h.assertTrue(!l.inspectTriage(mech)&&l.inspectTriage(med)&&!l.inspectTriage(med)&&l.installTriage(mech,kits,9)&&kits.isEmpty()&&l.budget()==cash-145,"Accredited survey and actual mechanical repair");
        l=reload(h,l);h.assertTrue(l.metroTriage.open()&&l.metroTriage.stock()==0&&!l.treatTriage(med,patient),"Open ward is not an infinite healing source");
        h.assertTrue(l.pickupTriage(c)&&l.budget()==cash-145-72&&!l.pickupTriage(alt)&&!l.deliverTriage(c)&&!l.canAcceptJob(c,false),"Import and freight prepaid exactly once, no unweighed delivery");
        l=reload(h,l);h.assertTrue(l.returnTriage(c)&&l.pickupTriage(alt)&&l.budget()==cash-217&&!l.inspectTriageFreight(c),"Same supply lot returned and reassigned");
        h.assertTrue(l.inspectTriageFreight(alt)&&l.deliverTriage(alt)&&!l.deliverTriage(alt)&&l.metroTriage.stock()==4&&l.credits(alt)==40,"Real local clinical stock and single payout");
        int available=l.budget();
        int beforeStock=l.metroTriage.stock(),beforePatient=l.credits(patient),beforeMedic=l.credits(med);
        h.assertTrue(l.triageWaiting.join(patient,l.activeTicks())&&!l.triageWaiting.join(alt,l.activeTicks()),"One live waiting patient without financial reservation");
        var waiting=MetroTriageWaiting.objective(l,med);var own=MetroTriageWaiting.objective(l,patient);
        h.assertTrue(waiting!=null&&own!=null&&waiting.target().equals(MetroTriage.BENCH)&&waiting.id().equals(own.id())&&MetroTriageWaiting.objective(l,mech)==null&&l.budget()==available&&l.metroTriage.stock()==beforeStock&&l.credits(patient)==beforePatient&&l.credits(med)==beforeMedic,"Waiting is visible only to qualified medic and patient; no payment or treatment");
        h.assertTrue(LinkMissionGuide.objectives(l,med).stream().anyMatch(o->o.id().equals(waiting.id())),"Clinical demand appears in optional navigation");
        l.triageWaiting.serving(patient,true);h.assertTrue(MetroTriageWaiting.objective(l,med)==null&&MetroTriageWaiting.objective(l,patient)!=null,"Serving request not advertised twice");
        l.triageWaiting.serving(patient,false);h.assertTrue(!l.triageWaiting.leave(alt)&&l.triageWaiting.leave(patient)&&MetroTriageWaiting.objective(l,med)==null,"Only owner can withdraw");
        h.assertTrue(l.triageWaiting.join(patient,l.activeTicks())&&!MetroTriageWaiting.objective(l,med).id().equals(waiting.id()),"New waiting ticket has new identity");
        l=reload(h,l);h.assertTrue(MetroTriageWaiting.objective(l,med)==null&&l.budget()==available&&l.metroTriage.stock()==beforeStock,"Live presence does not survive reload or create entitlement");
        h.assertTrue(!l.treatTriage(mech,patient)&&!l.treatTriage(med,med)&&l.treatTriage(med,patient)&&l.metroTriage.stock()==3&&l.credits(patient)==32&&l.credits(med)==9&&l.budget()==available+19,"Distinct accredited operator, actual cost and stock, conserved payment");
        h.assertTrue(l.treatTriage(med,patient)&&l.credits(patient)==4&&l.metroTriage.stock()==2&&!l.treatTriage(med,patient),"No treatment settlement when patient lacks funds");
        l=reload(h,l);h.assertTrue(l.metroTriage.stock()==2&&l.triageFreightOffer(c),"Genuine replenishment demand after two uses");
        var request=new MetroTriageService.Request(patient,1600);
        h.assertTrue(request.valid(patient,1000)&&request.valid(patient,1599)&&!request.valid(patient,1600)&&!request.valid(patient,999)&&!request.valid(c,1000),"Consent owner and expiration");
        h.assertTrue(!MetroTriage.injured(20,20)&&!MetroTriage.injured(17,20)&&MetroTriage.injured(16,20)&&!MetroTriage.injured(0,20),"No full-health or dead target treatment");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroBondedCustoms(GameTestHelper h){
        var c=UUID.randomUUID();var m=UUID.randomUUID();var t=UUID.randomUUID();var thief=UUID.randomUUID();
        var l=fixture(h,c,m,t,thief);var people=new UUID[]{c,m,t,thief};
        var skills=new WorkshopLedger.Profession[]{WorkshopLedger.Profession.LOGISTICS,WorkshopLedger.Profession.MECHANIC,WorkshopLedger.Profession.TRADER,WorkshopLedger.Profession.RECOVERY};
        for(int i=0;i<people.length;i++){var id=people[i];l.welcome.start(id);l.welcome.complete(id,i==1?WelcomeContract.Path.TECHNICAL:i==3?WelcomeContract.Path.RECOVERY:WelcomeContract.Path.LOGISTICS);l.welcome.claim(id);l.welcome.chooseFocus(id,skills[i]);}
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);
        var rank=new CompoundTag();rank.putInt("XP",DistrictBalance.professionThreshold(2));rank.putLong("Day",DistrictBalance.day());tag.getCompound("MechanicProgress").put(m.toString(),rank);
        var regional=tag.getCompound("MetroRecovery");var stocks=regional.getIntArray("Stock");stocks[5]=8;regional.putIntArray("Stock",stocks);var paid=new CompoundTag();paid.putInt("A",4);regional.getCompound("Shipments").put("DOCK",paid);l=WorkshopLedger.load(tag,reg);
        var route=MetroRecovery.Route.DOCK;int cash=l.budget();
        h.assertTrue(!l.metroCustoms.open()&&MetroCustoms.origin(l,route).equals(MetroRecovery.ORIGIN)&&l.pickupRegionalSupply(c,route)&&l.deliverRegionalSupply(c,route)&&l.metroCustoms.surveyed(),"Existing legal delivery proves demand for warehouse");
        var kits=new SimpleContainer(9);kits.setItem(0,new ItemStack(WorkshopContent.REPAIR_KIT.get(),2));
        h.assertTrue(l.installCustoms(m,kits,9)&&kits.isEmpty()&&l.budget()==cash-145&&MetroCustoms.origin(l,route).equals(MetroCustoms.STORE),"New origin activated by physical work");
        tag=l.save(new CompoundTag(),reg);regional=tag.getCompound("MetroRecovery");stocks=regional.getIntArray("Stock");stocks[5]=8;regional.putIntArray("Stock",stocks);regional.getCompound("Shipments").put("DOCK",paid.copy());l=WorkshopLedger.load(tag,reg);
        int merchant=l.merchantBudget();
        h.assertTrue(l.regionalSupplyOffer(c,route)==0&&!l.pickupRegionalSupply(c,route)&&!l.auditCustoms(m),"Retained shipment cannot bypass audit");
        l.factionPenalty(t,FactionAffinity.Faction.MILITECH,4);h.assertTrue(!l.auditCustoms(t),"Negative standing blocks authorized clearance");
        l.factionAward(t,FactionAffinity.Faction.MILITECH,4);h.assertTrue(l.auditCustoms(t)&&!l.auditCustoms(t)&&l.merchantBudget()==merchant-14,"One real funded audit");
        l=reload(h,l);h.assertTrue(l.metroCustoms.cleared()&&l.regionalSupplyOffer(c,route)==4,"Cleared manifest persists");
        tag=l.save(new CompoundTag(),reg);tag.putLong("ActiveTicks",18000);l=WorkshopLedger.load(tag,reg);var loot=new SimpleContainer(9);
        h.assertTrue(l.raidCustoms(thief,loot,9,true)&&MetroCrime.stolen(loot.getItem(0))&&l.security.flagged(thief,l.activeTicks())&&l.metroRecovery.shipment(route).quantity()==3&&l.merchantBudget()==merchant-12,"Night raid removes actual unit and refunds unused freight wage");
        h.assertTrue(!l.raidCustoms(c,loot,9,false)&&!l.metroTheft(thief,loot,9,MetroCrime.Site.PUERTO,false),"One port quota shared by old and new caches");
        tag=l.save(new CompoundTag(),reg);tag.putLong("ActiveTicks",30001);l=WorkshopLedger.load(tag,reg);
        int before=l.metroRecovery.stock(MetroRecovery.NODES.get(5).pos());
        var loss=l.metroIncidents.get(MetroCrime.Site.PUERTO);
        h.assertTrue(MetroIncidents.control(MetroCrime.Site.PUERTO,loss).equals(MetroCustoms.STORE)&&LinkMissionGuide.objectives(l,t,loot,9).stream().anyMatch(o->o.id().equals("loss_return:"+loss.key())&&o.target().equals(MetroCustoms.STORE)),"Bonded parcel navigation reaches the actual customs store");
        h.assertTrue(l.pickupRegionalSupply(c,route)&&l.deliverRegionalSupply(c,route)&&!l.metroCustoms.cleared()&&l.metroRecovery.stock(MetroRecovery.NODES.get(5).pos())==before+3,"Actual reduced delivery, clearance reset for next consignment");
        h.assertTrue(l.metroIncidents.get(MetroCrime.Site.PUERTO).bonded()&&l.restitute(t,loot,9,0,MetroCrime.Site.PUERTO)&&loot.isEmpty()&&l.metroRecovery.stock(MetroRecovery.NODES.get(5).pos())==before+4&&!l.metroIncidents.active(MetroCrime.Site.PUERTO,l.activeTicks()),"Bonded restitution restores T2 to actual node, not T1 or a second shipment");
        h.assertTrue(reload(h,l).metroCustoms.open(),"Permanent public warehouse");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroNeighborhoodWalkway(GameTestHelper h){
        var a=UUID.randomUUID();var b=UUID.randomUUID();var mechanic=UUID.randomUUID();var outsider=UUID.randomUUID();
        var l=fixture(h,a,b,mechanic,outsider);var people=new UUID[]{a,b,mechanic,outsider};
        for(var id:people){l.welcome.start(id);l.welcome.complete(id,WelcomeContract.Path.TECHNICAL);l.welcome.claim(id);l.welcome.chooseFocus(id,WorkshopLedger.Profession.MECHANIC);}
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);var rank=new CompoundTag();rank.putInt("XP",DistrictBalance.professionThreshold(2));rank.putLong("Day",DistrictBalance.day());tag.getCompound("MechanicProgress").put(mechanic.toString(),rank);
        for(var id:new UUID[]{a,b})tag.getCompound("Balances").putInt(id.toString(),1000);
        l=WorkshopLedger.load(tag,reg);
        h.assertTrue(!l.signWalkway(outsider)&&!l.signWalkway(a),"Only actual local residents can petition");
        h.assertTrue(l.rent(a,21)==WorkshopLedger.Housing.RENTED&&l.rent(b,53)==WorkshopLedger.Housing.RENTED,"Actual rental settlement");
        h.assertTrue(l.signWalkway(a)&&!l.signWalkway(a)&&l.signWalkway(b)&&l.metroWalkway.requested(),"Two distinct residents, no duplicate signature");
        l=reload(h,l);var kits=new SimpleContainer(9);kits.setItem(0,new ItemStack(WorkshopContent.REPAIR_KIT.get(),2));int industry=l.budget();
        // Verify a housing-fund shortage cannot be replaced by the operating treasury.
        tag=l.save(new CompoundTag(),reg);tag.putInt("HousingFunds",84);var shortFunds=WorkshopLedger.load(tag,reg);
        h.assertTrue(!shortFunds.repairWalkway(mechanic,kits,9,0)&&kits.getItem(0).getCount()==2,"Preserve twenty credit housing reserve");
        tag.putInt("HousingFunds",150);l=WorkshopLedger.load(tag,reg);int fund=l.housingFunds();
        h.assertTrue(!l.repairWalkway(mechanic,kits,9,1)&&l.repairWalkway(mechanic,kits,9,0)&&l.metroWalkway.completed()==1&&!l.metroWalkway.open()&&kits.getItem(0).getCount()==1&&l.housingFunds()==fund-65&&l.budget()==industry,"First repair is local and rent funded");
        l=reload(h,l);h.assertTrue(!l.repairWalkway(mechanic,kits,9,0)&&l.repairWalkway(mechanic,kits,9,1)&&l.metroWalkway.open()&&kits.isEmpty()&&l.housingFunds()==20&&l.budget()==industry,"Second independent segment, no duplicate or industry subsidy");
        h.assertTrue(reload(h,l).metroWalkway.open()&&l.credits(mechanic)==130,"Persistent public shortcut and paid labor");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroNightExchangeChain(GameTestHelper h){
        var t=UUID.randomUUID();var c=UUID.randomUUID();var other=UUID.randomUUID();var outsider=UUID.randomUUID();
        var l=fixture(h,t,c,other,outsider);
        for(var id:new UUID[]{t,c,other,outsider}){l.welcome.start(id);l.welcome.complete(id,WelcomeContract.Path.LOGISTICS);l.welcome.claim(id);l.welcome.chooseFocus(id,id.equals(t)||id.equals(outsider)?WorkshopLedger.Profession.TRADER:WorkshopLedger.Profession.LOGISTICS);}
        for(var id:new UUID[]{t,c,other})l.factionAward(id,FactionAffinity.Faction.CHATARREROS,12);
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);tag.putLong("ActiveTicks",18001);
        var s=tag.getCompound("SalvageExchange");s.putInt("Funds",60);s.putInt("Raw",10);s.putInt("Electronics",3);
        l=WorkshopLedger.load(tag,reg);int cash=l.salvageFunds(),industry=l.budget();
        var goods=new SimpleContainer(9);goods.setItem(0,ResourceQuality.harvested(WorkshopContent.SCRAP.get(),2,1,1));goods.setItem(1,MetroCrime.stolenStack(WorkshopContent.ELECTRONICS.get(),1));
        h.assertTrue(!l.sellNightExchange(t,goods,9)&&l.salvageFunds()==cash,"No legal provenance relabeling");
        goods.setItem(0,MetroCrime.stolenStack(WorkshopContent.SCRAP.get(),2));
        var night=MetroNightRows.rows(l,t,goods,9);
        h.assertTrue(FixerNet.View.decode(new FixerNet.View(true,0,night,MetroNightRows.DESK).encode()).rows().equals(night)&&FixerDesk.resolve(night,"mn_sell","lot:2:1:14:0")!=null,"Night quote on native menu");
        h.assertTrue(StarterGuide.ordinary(l,t,goods,9).stream().anyMatch(o->o.title().equals("Lote nocturno")&&o.target().equals(MetroNightExchange.DESK)),"Night offers no longer hidden by daytime guard");
        h.assertTrue(!l.sellNightExchange(outsider,goods,9)&&!l.sellNightExchange(c,goods,9)&&l.sellNightExchange(t,goods,9)&&goods.isEmpty(),"Known trader only, exactly three stolen units consumed");
        h.assertTrue(l.credits(t)==14&&l.salvageFunds()==cash-26&&l.salvageRaw()==10&&l.salvageElectronics()==3&&l.budget()==industry,"Purchase and courier wage financed from same faction account; no remote material");
        h.assertTrue(StarterGuide.ordinary(l,c,goods,9).stream().anyMatch(o->o.title().equals("Consignación nocturna")),"Night transport appears during correct shift");
        h.assertTrue(l.pickupNightFreight(c)&&!l.pickupNightFreight(other)&&!l.canAcceptJob(c,false)&&!l.deliverNightFreight(c),"Exclusive cargo and afternoon-only delivery");
        h.assertTrue(FixerDesk.resolve(MetroNightRows.rows(l,c,goods,9),"mn_return","return:"+l.metroNightExchange.deadline())!=null,"Native return retains exact custody identity");
        l=reload(h,l);h.assertTrue(l.returnNightFreight(c)&&l.pickupNightFreight(other)&&l.salvageFunds()==cash-26,"Reassigned lot is not paid twice");
        tag=l.save(new CompoundTag(),reg);tag.putLong("ActiveTicks",36001);l=WorkshopLedger.load(tag,reg);
        var contactRows=SalvageService.rows(l,t,goods,9);
        h.assertTrue(contactRows.stream().anyMatch(x->x.id().equals("night_contact"))&&FixerNet.View.decode(new FixerNet.View(true,l.credits(t),contactRows,"S02").encode()).rows().equals(contactRows),"Discovered night contact no longer invalidates S02 snapshot");
        var extra=new SimpleContainer(9);extra.setItem(0,MetroCrime.stolenStack(WorkshopContent.ELECTRONICS.get(),1));
        h.assertTrue(!l.metroFence(t,extra,9,0)&&!l.processSalvage()&&extra.getItem(0).getCount()==1,"Other S02 receipts and processing cannot consume reserved electronic capacity");
        h.assertTrue(!l.deliverNightFreight(c)&&l.deliverNightFreight(other)&&!l.deliverNightFreight(other)&&l.credits(other)==12&&l.salvageFunds()==cash-26&&l.salvageRaw()==12&&l.salvageElectronics()==4,"Real delivery and single wage from prepaid escrow");
        l=reload(h,l);h.assertTrue(!l.metroNightExchange.prepared()&&l.salvageRaw()==12&&l.salvageElectronics()==4,"Persistent conserved delivery");
        h.assertTrue(!MetroNightExchange.hours(17999)&&MetroNightExchange.hours(18000)&&MetroNightExchange.hours(23999)&&!MetroNightExchange.hours(24000),"Night shift exact boundaries");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroPlayerMarketSettlement(GameTestHelper h){
        var seller=UUID.randomUUID();var buyer=UUID.randomUUID();var other=UUID.randomUUID();var l=fixture(h,seller,buyer,other);
        for(var id:new UUID[]{seller,buyer,other}){l.welcome.start(id);l.welcome.complete(id,WelcomeContract.Path.LOGISTICS);l.welcome.claim(id);l.welcome.chooseFocus(id,id.equals(buyer)?WorkshopLedger.Profession.LOGISTICS:WorkshopLedger.Profession.TRADER);}
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);tag.getCompound("Balances").putInt(buyer.toString(),100);l=WorkshopLedger.load(tag,reg);
        var inv=new SimpleContainer(9);var original=ResourceQuality.harvested(WorkshopContent.ELECTRONICS.get(),3,2,2);inv.setItem(0,original.copy());
        h.assertTrue(!l.listPlayerMarket(buyer,inv,9,0,2,80)&&!l.listPlayerMarket(seller,inv,9,0,2,10000)&&inv.getItem(0).getCount()==3,"No unqualified seller or invalid price");
        h.assertTrue(l.listPlayerMarket(seller,inv,9,0,2,80)&&inv.getItem(0).getCount()==1&&!l.listPlayerMarket(seller,inv,9,0,1,40),"Exact selected parcel and one deposit per seller");
        var lot=l.metroPlayerMarket.own(seller);int id=lot.id(),cash=l.merchantBudget();l=reload(h,l);
        var full=new SimpleContainer(1);full.setItem(0,new ItemStack(net.minecraft.world.item.Items.STONE,64));
        h.assertTrue(!l.buyPlayerMarket(buyer,full,1,id)&&!l.buyPlayerMarket(seller,inv,9,id)&&l.credits(buyer)==100&&l.metroPlayerMarket.find(id,l.activeTicks())!=null,"No self purchase, no payment with full inventory");
        var dest=new SimpleContainer(9);
        h.assertTrue(l.buyPlayerMarket(buyer,dest,9,id)&&!l.buyPlayerMarket(buyer,dest,9,id)&&l.credits(buyer)==20&&l.credits(seller)==76&&l.merchantBudget()==cash+4&&ItemStack.matches(dest.getItem(0),original.copyWithCount(2)),"Exact components preserved, seller paid once, fee conserved");
        var bad=new SimpleContainer(9);bad.setItem(0,MetroCrime.stolenStack(WorkshopContent.SCRAP.get(),1));h.assertTrue(!l.listPlayerMarket(other,bad,9,0,1,5),"Stolen provenance rejected");
        h.assertTrue(l.listPlayerMarket(seller,inv,9,0,1,40),"New parcel after completed transaction");int next=l.metroPlayerMarket.own(seller).id();
        h.assertTrue(next>id&&!l.buyPlayerMarket(buyer,dest,9,id),"Never reuse stale listing identifier");
        tag=l.save(new CompoundTag(),reg);tag.putLong("ActiveTicks",6001+2L*WorkshopLedger.DAY);l=WorkshopLedger.load(tag,reg);
        h.assertTrue(l.metroPlayerMarket.active(l.activeTicks()).isEmpty()&&!l.buyPlayerMarket(buyer,dest,9,next)&&!l.reclaimPlayerMarket(seller,full,1),"Expired lot not purchasable, full bag cannot reclaim");
        h.assertTrue(l.reclaimPlayerMarket(seller,inv,9)&&ItemStack.matches(inv.getItem(0),original.copyWithCount(1))&&!l.reclaimPlayerMarket(seller,inv,9),"Expired parcel remains claimable exactly once");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroPlayerOrdersAndNativeRows(GameTestHelper h){
        var buyer=UUID.randomUUID();var seller=UUID.randomUUID();var other=UUID.randomUUID();var l=fixture(h,buyer,seller,other);
        for(var id:new UUID[]{buyer,seller,other}){l.welcome.start(id);l.welcome.complete(id,WelcomeContract.Path.LOGISTICS);l.welcome.claim(id);l.welcome.chooseFocus(id,id.equals(buyer)?WorkshopLedger.Profession.LOGISTICS:WorkshopLedger.Profession.TRADER);}
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);tag.getCompound("Balances").putInt(buyer.toString(),300);l=WorkshopLedger.load(tag,reg);
        int merchant=l.merchantBudget(),industry=l.budget();var goods=new SimpleContainer(9);
        var material=ResourceQuality.harvested(WorkshopContent.ELECTRONICS.get(),3,2,2);goods.setItem(0,material.copy());
        var rows=MetroMarketRows.rows(l,buyer,goods,9,0,true);
        var view=new FixerNet.View(true,l.credits(buyer),rows,"LONJA_DEPOSIT");
        h.assertTrue(FixerNet.View.decode(view.encode()).rows().equals(rows)&&rows.size()<=64,"Native protocol roundtrip and bounded menu");
        h.assertTrue(FixerDesk.resolve(rows,"pm_order_1_2_2_3","price:129")!=null&&DeskMenu.accepts("pm_requests","pm_order_1_2_2_3"),"Actual order quote and filter");
        h.assertTrue(!l.postPlayerOrder(buyer,1,2,2,3,10000)&&l.postPlayerOrder(buyer,1,2,2,3,129)&&!l.postPlayerOrder(buyer,0,1,1,1,6)&&l.credits(buyer)==171,"Funds reserved once and exact request");
        int id=l.metroPlayerOrders.own(buyer).id();l=reload(h,l);
        h.assertTrue(MetroPlayerOrders.bestSupply(l,seller,goods,9)!=null&&MetroPlayerOrders.bestSupply(l,buyer,goods,9)==null&&StarterGuide.ordinary(l,seller,goods,9).stream().anyMatch(o->o.target().equals(MetroPlayerMarket.DESK)),"Live funded player demand guides merchants");
        var offer=MetroMarketRows.rows(l,seller,goods,9,0,true);
        var fill=offer.stream().filter(x->x.id().equals("pm_fill_"+id)).findFirst().orElseThrow();
        h.assertTrue(fill.enabled()&&FixerDesk.resolve(offer,fill.id(),fill.key())!=null&&FixerDesk.resolve(offer,fill.id(),"forged")==null,"Enabled exact server-owned quote");
        var wrong=new SimpleContainer(9);wrong.setItem(0,ResourceQuality.retail(WorkshopContent.ELECTRONICS.get(),3,2,2));
        h.assertTrue(!l.fillPlayerOrder(seller,wrong,9,0,id)&&!l.fillPlayerOrder(buyer,goods,9,0,id),"No retail or self fulfillment");
        var changed=MetroMarketRows.rows(l,seller,goods,9,1,true);
        h.assertTrue(FixerDesk.resolve(changed,fill.id(),fill.key())==null,"Changed selected slot invalidates quote");
        h.assertTrue(l.fillPlayerOrder(seller,goods,9,0,id)&&goods.isEmpty()&&!l.fillPlayerOrder(other,goods,9,0,id)&&l.credits(seller)==122&&l.merchantBudget()==merchant+7&&l.budget()==industry,"Exactly funded settlement, no public money");
        h.assertTrue(!l.cancelPlayerOrder(buyer)&&l.metroPlayerOrders.own(buyer).filled(),"Filled request cannot refund");
        h.assertTrue(MetroPlayerOrders.objective(l,buyer).target().equals(MetroPlayerMarket.PICKUP)&&l.linkReceipts(buyer).stream().anyMatch(x->x.kind()==LinkReceipts.Kind.PLAYER_ORDER_READY&&x.credits()==0),"Ready parcel navigation and notification");
        var personal=new LinkPersonalData();
        var notices=DistrictInboxService.reachableNotices(l,personal,buyer);
        h.assertTrue(notices.stream().anyMatch(n->n.channel()==LinkInboxData.Channel.PLAYER_ORDER_READY&&n.sender().equals("Lonja"))&&DistrictInboxService.reachableNotices(l,personal,other).stream().noneMatch(n->n.channel()==LinkInboxData.Channel.PLAYER_ORDER_READY),"Private ready notification survives unknown contact and does not leak to other players");
        var ready=notices.stream().filter(n->n.channel()==LinkInboxData.Channel.PLAYER_ORDER_READY).findFirst().orElseThrow();
        h.assertTrue(personal.record(buyer,ready,l.activeTicks())&&!personal.record(buyer,ready,l.activeTicks())&&personal.known(buyer,LinkPersonalData.Contact.LONJA),"Contact introduction and deduplicated archival");
        l=reload(h,l);var full=new SimpleContainer(1);full.setItem(0,new ItemStack(net.minecraft.world.item.Items.STONE,64));
        h.assertTrue(!l.claimPlayerOrder(buyer,full,1)&&!l.claimPlayerOrder(other,goods,9),"No loss with full bag or wrong owner");
        var pickup=MetroMarketRows.rows(l,buyer,goods,9,0,false);
        h.assertTrue(FixerNet.View.decode(new FixerNet.View(true,171,pickup,"LONJA_PICKUP").encode()).rows().stream().anyMatch(x->x.id().equals("pm_claim")&&x.enabled()),"Native pickup available");
        h.assertTrue(l.claimPlayerOrder(buyer,goods,9)&&ItemStack.matches(goods.getItem(0),material)&&!l.claimPlayerOrder(buyer,goods,9),"Exact deposited item after reload");
        h.assertTrue(l.postPlayerOrder(buyer,0,1,1,3,18),"Next request");
        int next=l.metroPlayerOrders.own(buyer).id();tag=l.save(new CompoundTag(),reg);tag.putLong("ActiveTicks",6001+2L*WorkshopLedger.DAY);l=WorkshopLedger.load(tag,reg);
        h.assertTrue(next>id&&l.metroPlayerOrders.active(l.activeTicks()).isEmpty()&&!l.fillPlayerOrder(seller,goods,9,0,next)&&l.cancelPlayerOrder(buyer)&&l.credits(buyer)==171&&!l.cancelPlayerOrder(buyer),"Expired prepaid order returns all funds exactly once");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroRemoteHydration(GameTestHelper h){
        var l=fixture(h,UUID.randomUUID());
        var puerto=new net.minecraft.world.phys.Vec3(527.5,65,28.5);
        var calderas=new net.minecraft.world.phys.Vec3(-366.5,65,150.5);
        var beyond=new net.minecraft.world.phys.Vec3(900,65,900);
        boolean unloaded=UrbanDistrict.signalState(l.mapBound(),l.urbanEnabled(),false,false);
        boolean invalid=UrbanDistrict.signalState(l.mapBound(),l.urbanEnabled(),true,false);
        h.assertTrue(unloaded&&!invalid&&!UrbanDistrict.signalState(false,true,false,false)&&!UrbanDistrict.signalState(true,false,false,false),"Only validated installed urban district may use unloaded-core fallback");
        h.assertTrue(DistrictHydration.available(l,unloaded,puerto)&&DistrictHydration.available(l,unloaded,calderas)&&!DistrictHydration.available(l,unloaded,beyond)&&!DistrictHydration.available(l,invalid,puerto),"Distant district hydration keeps working without extending beyond map or accepting broken core");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroIncidentRestitution(GameTestHelper h){
        var thief=UUID.randomUUID();var helper=UUID.randomUUID();var l=fixture(h,thief,helper);
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);tag.putLong("ActiveTicks",18000);l=WorkshopLedger.load(tag,reg);
        var site=MetroCrime.Site.SUMIDERO;int stock=l.metroResidues.raidStock(site),cash=l.budget(),merchant=l.merchantBudget();
        var goods=new SimpleContainer(9);
        h.assertTrue(l.metroTheft(thief,goods,9,site,true)&&l.metroResidues.raidStock(site)==stock-2&&l.metroIncidents.active(site,l.activeTicks()),"Actual loss triggers local inspection");
        h.assertTrue(!l.restitute(thief,goods,9,0,site)&&l.security.flagged(thief,l.activeTicks()),"No night restitution or instant erasure of warning");
        h.assertTrue(UrbanEvents.notices(l).stream().anyMatch(n->n.channel()==LinkInboxData.Channel.METRO_LOSS),"Public notice for active real loss");
        var stolen=goods.getItem(0).copy();tag=l.save(new CompoundTag(),reg);tag.putLong("ActiveTicks",30000);l=WorkshopLedger.load(tag,reg);
        var unrelated=new SimpleContainer(9);unrelated.setItem(0,MetroCrime.stolenStack(WorkshopContent.SCRAP.get(),2));
        h.assertTrue(!l.restitute(helper,unrelated,9,0,site)&&!l.restitute(helper,goods,9,0,MetroCrime.Site.PUERTO),"Cannot launder unrelated goods or cross-site loss");
        String track="loss_return:"+l.metroIncidents.get(site).key();
        var personal=LinkMissionGuide.objectives(l,helper,goods,9).stream().filter(o->o.id().equals(track)).findFirst().orElseThrow();
        h.assertTrue(personal.target().equals(site.pos)&&personal.action().contains("2 u.")&&goods.getItem(0).getCount()==2,"Private case route is exact and read-only");
        h.assertTrue(LinkMissionGuide.objectives(l,helper,unrelated,9).stream().noneMatch(o->o.id().startsWith("loss_return:"))&&LinkMissionGuide.objectives(l,thief).stream().noneMatch(o->o.id().startsWith("loss_return:")),"No private route without matching carried goods");
        goods.setItem(0,stolen.copyWithCount(1));
        h.assertTrue(l.restitute(helper,goods,9,0,site)&&goods.isEmpty()&&l.metroIncidents.get(site).remaining()==1&&l.metroResidues.raidStock(site)==stock-1,"Partial return restores exactly one unit");
        l=reload(h,l);goods.setItem(0,stolen.copyWithCount(1));
        h.assertTrue(l.restitute(thief,goods,9,0,site)&&!l.metroIncidents.active(site,l.activeTicks())&&l.metroResidues.raidStock(site)==stock,"Complete return closes inspection");
        goods.setItem(0,stolen);
        h.assertTrue(LinkMissionGuide.objectives(l,helper,goods,9).stream().noneMatch(o->o.id().equals(track)),"Closed case invalidates tracked return even if stack remains");
        h.assertTrue(!l.restitute(helper,goods,9,0,site)&&l.credits(thief)==0&&l.credits(helper)==0&&l.budget()==cash&&l.merchantBudget()==merchant&&l.affinity.score(thief,FactionAffinity.Faction.MILITECH)==-12,"No duplicate payment, reputation farm or erased penalty");
        h.assertTrue(UrbanEvents.notices(l).stream().noneMatch(n->n.channel()==LinkInboxData.Channel.METRO_LOSS),"Closed case no longer broadcasts");
        h.assertTrue(reload(h,l).metroIncidents.get(site).remaining()==0,"Closed case persists");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroRestitutionReservedCapacity(GameTestHelper h){
        var thief=UUID.randomUUID();var helper=UUID.randomUUID();var l=fixture(h,thief,helper);
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);
        tag.putLong("ActiveTicks",18000);
        var meals=tag.getCompound("MetroMeals");meals.putIntArray("Stock",new int[]{0,0,4});
        l=WorkshopLedger.load(tag,reg);var bag=new SimpleContainer(9);
        var site=MetroCrime.Site.CALDERAS;var route=MetroMeals.Route.CALDERAS;
        h.assertTrue(l.metroTheft(thief,bag,9,site,false)&&l.metroMeals.stock(route)==2&&l.metroMeals.procure(route),"Actual theft frees room for already funded meal shipment");
        tag=l.save(new CompoundTag(),reg);tag.putLong("ActiveTicks",30000);l=WorkshopLedger.load(tag,reg);
        h.assertTrue(l.restitutionOffer(helper,bag,9,0,site)==0&&!l.restitute(helper,bag,9,0,site)&&bag.getItem(0).getCount()==2,"No overflow into reserved shipment capacity");
        h.assertTrue(l.metroMeals.consume(route,1)&&l.restitute(helper,bag,9,0,site)&&l.metroMeals.stock(route)==2&&bag.getItem(0).getCount()==1,"Return only the available room");
        tag=l.save(new CompoundTag(),reg);tag.putLong("ActiveTicks",54000);l=WorkshopLedger.load(tag,reg);
        h.assertTrue(!l.metroIncidents.active(site,l.activeTicks())&&!l.restitute(helper,bag,9,0,site)&&bag.getItem(0).getCount()==1,"Expired case retains real stolen item, no new material");
        var stolen=new SimpleContainer(9);stolen.setItem(0,MetroCrime.stolenStack(WorkshopContent.ELECTRONICS.get(),1));
        var clean=new SimpleContainer(9);clean.setItem(0,new ItemStack(WorkshopContent.ELECTRONICS.get(),1));
        h.assertTrue(l.chemicalSupplyCheck(helper,clean,9,true)==WorkshopLedger.Trade.SOLD&&l.chemicalSupplyCheck(helper,stolen,9,true)==WorkshopLedger.Trade.INVALID&&stolen.getItem(0).getCount()==1,"Q01 maintenance rejects stolen components even with valid shift, capacity and cash");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroIncidentLegalReplacement(GameTestHelper h){
        var thief=UUID.randomUUID();var trader=UUID.randomUUID();var outsider=UUID.randomUUID();var l=fixture(h,thief,trader,outsider);
        for(var id:new UUID[]{thief,trader,outsider}){l.welcome.start(id);l.welcome.complete(id,WelcomeContract.Path.LOGISTICS);l.welcome.claim(id);l.welcome.chooseFocus(id,id.equals(outsider)?WorkshopLedger.Profession.LOGISTICS:WorkshopLedger.Profession.TRADER);}
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);tag.putLong("ActiveTicks",18000);l=WorkshopLedger.load(tag,reg);
        var site=MetroCrime.Site.SUMIDERO;int before=l.metroResidues.raidStock(site),cash=l.merchantBudget(),industry=l.budget();
        var loot=new SimpleContainer(9);h.assertTrue(l.metroTheft(thief,loot,9,site,false),"Real local deficit");
        tag=l.save(new CompoundTag(),reg);tag.putLong("ActiveTicks",30000);l=WorkshopLedger.load(tag,reg);
        var goods=new SimpleContainer(9);goods.setItem(0,ResourceQuality.harvested(WorkshopContent.SCRAP.get(),2,1,1));
        h.assertTrue(l.replacementOffer(thief,goods,9,0,site)==0&&l.replacementOffer(outsider,goods,9,0,site)==0&&l.replacementOffer(trader,loot,9,0,site)==0,"No perpetrator, wrong profession or stolen material");
        var guideGoods=new SimpleContainer(9);guideGoods.setItem(4,goods.getItem(0).copy());
        var guide=StarterGuide.ordinary(l,trader,guideGoods,9);
        h.assertTrue(guide.stream().anyMatch(o->o.title().equals("Reposición · Sumidero")&&o.target().equals(site.pos)&&o.action().contains("12 cr"))&&guideGoods.getItem(4).getCount()==2,"Live paid procurement appears in professional navigation without reserving or consuming goods");
        h.assertTrue(StarterGuide.ordinary(l,thief,guideGoods,9).stream().noneMatch(o->o.title().startsWith("Reposición ·"))&&StarterGuide.ordinary(l,outsider,guideGoods,9).stream().noneMatch(o->o.title().startsWith("Reposición ·"))&&StarterGuide.ordinary(l,trader,loot,9).stream().noneMatch(o->o.title().startsWith("Reposición ·")),"No navigation offer to perpetrator, wrong career or stolen material");
        var rows=MetroIncidentRows.rows(l,trader,goods,9,0,site);var row=rows.stream().filter(x->x.id().equals("mi_replace")).findFirst().orElseThrow();
        h.assertTrue(row.enabled()&&FixerNet.View.decode(new FixerNet.View(true,0,rows,MetroIncidentRows.desk(site)).encode()).rows().equals(rows),"Valid native control quote");
        h.assertTrue(FixerDesk.resolve(MetroIncidentRows.rows(l,trader,goods,9,1,site),row.id(),row.key())==null,"Selected inventory changed invalidates quote");
        h.assertTrue(l.replaceIncident(trader,goods,9,0,site)&&goods.isEmpty()&&l.credits(trader)==12&&l.merchantBudget()==cash-12&&l.budget()==industry&&l.metroResidues.raidStock(site)==before,"Actual goods and bounded payment from existing budget");
        h.assertTrue(!l.restitute(thief,loot,9,0,site)&&!l.replaceIncident(trader,goods,9,0,site)&&l.metroIncidents.get(site).replaced()==2&&!l.metroIncidents.active(site,l.activeTicks()),"Closed replacement prevents double restitution and duplicate settlement");
        h.assertTrue(StarterGuide.ordinary(l,trader,guideGoods,9).stream().noneMatch(o->o.title().startsWith("Reposición ·")),"Closed loss disappears immediately from guide");
        h.assertTrue(reload(h,l).metroIncidents.get(site).replaced()==2,"Replacement remains distinct from recovery across reload");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroFinishedGoodsMarket(GameTestHelper h){
        var buyer=UUID.randomUUID();var cook=UUID.randomUUID();var mechanic=UUID.randomUUID();var trader=UUID.randomUUID();
        var l=fixture(h,buyer,cook,mechanic,trader);
        for(var id:new UUID[]{buyer,cook,mechanic,trader}){
            l.welcome.start(id);l.welcome.complete(id,WelcomeContract.Path.LOGISTICS);l.welcome.claim(id);
            l.welcome.chooseFocus(id,id.equals(cook)?WorkshopLedger.Profession.COOK:id.equals(mechanic)?WorkshopLedger.Profession.MECHANIC:id.equals(trader)?WorkshopLedger.Profession.TRADER:WorkshopLedger.Profession.LOGISTICS);
        }
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);tag.getCompound("Balances").putInt(buyer.toString(),300);l=WorkshopLedger.load(tag,reg);
        int merchant=l.merchantBudget(),industry=l.budget();
        var goods=new SimpleContainer(9);var receive=new SimpleContainer(9);
        var pizza=new ItemStack(WorkshopContent.BIO_PIZZA.get(),3);goods.setItem(0,pizza.copy());
        h.assertTrue(!l.listPlayerMarket(trader,goods,9,0,3,45)&&!l.listPlayerMarket(mechanic,goods,9,0,3,45)&&goods.getItem(0).getCount()==3,"Finished goods listings restricted to assigned profession");
        var rows=MetroMarketRows.rows(l,cook,goods,9,0,true);
        h.assertTrue(rows.size()<=64&&FixerDesk.resolve(rows,"pm_list_3_1",MetroMarketRows.quote(0,pizza,45))!=null,"Cook has native listing at reference price");
        h.assertTrue(l.listPlayerMarket(cook,goods,9,0,3,45)&&goods.isEmpty(),"Cook deposits real food");
        int listing=l.metroPlayerMarket.own(cook).id();l=reload(h,l);
        h.assertTrue(l.buyPlayerMarket(buyer,receive,9,listing)&&!l.buyPlayerMarket(buyer,receive,9,listing)&&ItemStack.matches(receive.getItem(0),pizza)&&l.credits(cook)==42&&l.credits(buyer)==255&&l.merchantBudget()==merchant+3,"Persisted parcel and conserved purchase");
        var kit=new ItemStack(WorkshopContent.REPAIR_KIT.get(),1);goods.setItem(2,kit.copy());
        var requests=MetroMarketRows.rows(l,buyer,receive,9,0,true);
        h.assertTrue(FixerDesk.resolve(requests,"pm_order_5_1_1_1","price:55")!=null&&MetroMarketRows.action("pm_order_5_1_1_1"),"Native funded kit quote");
        h.assertTrue(!l.postPlayerOrder(buyer,5,2,1,1,55)&&!l.postPlayerOrder(buyer,5,1,2,1,55)&&l.postPlayerOrder(buyer,5,1,1,1,55)&&l.credits(buyer)==200,"Canonical finished product only; funds reserved");
        var order=l.metroPlayerOrders.own(buyer);int id=order.id();l=reload(h,l);
        h.assertTrue(MetroPlayerOrders.bestSupply(l,trader,goods,9)==null&&MetroPlayerOrders.bestSupply(l,mechanic,goods,9)!=null&&StarterGuide.ordinary(l,mechanic,goods,9).stream().anyMatch(o->o.skill()==WorkshopLedger.Profession.MECHANIC&&o.target().equals(MetroPlayerMarket.DESK)),"Funded demand routed to mechanic, not trader");
        h.assertTrue(!l.fillPlayerOrder(cook,goods,9,2,id)&&!l.fillPlayerOrder(trader,goods,9,2,id)&&!l.fillPlayerOrder(mechanic,goods,9,0,id),"Reject wrong career or slot");
        h.assertTrue(l.fillPlayerOrder(mechanic,goods,9,2,id)&&goods.isEmpty()&&l.credits(mechanic)==52&&l.merchantBudget()==merchant+6&&l.budget()==industry,"Kit sale transfers private escrow without subsidy");
        l=reload(h,l);var full=new SimpleContainer(1);full.setItem(0,new ItemStack(net.minecraft.world.item.Items.STONE,64));
        h.assertTrue(!l.claimPlayerOrder(buyer,full,1)&&!l.cancelPlayerOrder(buyer)&&l.claimPlayerOrder(buyer,goods,9)&&ItemStack.matches(goods.getItem(0),kit)&&!l.claimPlayerOrder(buyer,goods,9),"Full inventory retains exact purchased kit; cannot double settle");
        h.assertTrue(!MetroPlayerMarket.valid(MetroCrime.stolenStack(WorkshopContent.RATION.get(),1))&&!MetroPlayerMarket.valid(new ItemStack(WorkshopContent.AID_RATION.get()))&&!MetroPlayerMarket.valid(new ItemStack(WorkshopContent.FILTERED_WATER.get()))&&!MetroPlayerMarket.valid(new ItemStack(WorkshopContent.RECOVERY_WRENCH.get())),"No stolen goods, aid, regulated water or tools in new catalog");
        h.assertTrue(l.daily(cook).ordinary()==0&&l.daily(mechanic).ordinary()==0,"Private sales consume no ordinary job quota");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroPrivateKitFabrication(GameTestHelper h){
        var mechanic=UUID.randomUUID();var cook=UUID.randomUUID();var buyer=UUID.randomUUID();var l=fixture(h,mechanic,cook,buyer);
        for(var id:new UUID[]{mechanic,cook,buyer}){
            l.welcome.start(id);l.welcome.complete(id,WelcomeContract.Path.LOGISTICS);l.welcome.claim(id);
            l.welcome.chooseFocus(id,id.equals(mechanic)?WorkshopLedger.Profession.MECHANIC:id.equals(cook)?WorkshopLedger.Profession.COOK:WorkshopLedger.Profession.LOGISTICS);
        }
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);tag.getCompound("Balances").putInt(mechanic.toString(),16);tag.getCompound("Balances").putInt(buyer.toString(),100);l=WorkshopLedger.load(tag,reg);
        int treasury=l.budget(),stock=l.metroFoundry.kits(),merchant=l.merchantBudget();
        var goods=new SimpleContainer(9);
        goods.setItem(0,MetroCrime.stolenStack(WorkshopContent.SCRAP.get(),2));
        goods.setItem(1,ResourceQuality.harvested(WorkshopContent.ELECTRONICS.get(),1,1,1));
        h.assertTrue(!l.makePrivateKit(mechanic,goods,9)&&goods.getItem(0).getCount()==2&&l.credits(mechanic)==16&&l.budget()==treasury,"Stolen metal cannot become legal private output");
        goods.setItem(2,ResourceQuality.harvested(WorkshopContent.SCRAP.get(),2,0,1));
        h.assertTrue(!l.makePrivateKit(mechanic,goods,9),"Contaminated metal cannot become private kit");
        goods.setItem(2,ResourceQuality.harvested(WorkshopContent.SCRAP.get(),2,1,1));
        h.assertTrue(!l.makePrivateKit(cook,goods,9),"No second specialization via personal production");
        h.assertTrue(l.postPlayerOrder(buyer,5,1,1,1,55)&&MetroPlayerOrders.bestCraft(l,mechanic,goods,9)!=null&&MetroPlayerOrders.bestCraft(l,cook,goods,9)==null,"Funded demand discovers qualified private recipe");
        h.assertTrue(StarterGuide.ordinary(l,mechanic,goods,9).stream().anyMatch(o->o.title().startsWith("Fabricar para pedido")&&o.target().equals(WorkerCycle.Layout.district().mechanic()))&&l.cancelPlayerOrder(buyer)&&MetroPlayerOrders.bestCraft(l,mechanic,goods,9)==null,"Physical production guidance removed on cancellation without consuming ingredients");
        h.assertTrue(FixerDesk.resolve(LocalServiceRows.rows(l,mechanic,WorkerNpc.Role.TARO,goods,9,false,false),"mechanic_private_kit","private-kit:8")!=null&&FixerDesk.resolve(LocalServiceRows.rows(l,mechanic,WorkerNpc.Role.TARO,goods,9,false,true),"mechanic_private_kit","private-kit:8")==null,"Native bench quote requires free station");
        h.assertTrue(l.makePrivateKit(mechanic,goods,9)&&!l.makePrivateKit(mechanic,goods,9)&&l.credits(mechanic)==8&&l.budget()==treasury+8&&l.metroFoundry.kits()==stock&&l.daily(mechanic).ordinary()==0,"Real input conversion, fee and no public stock or quota change");
        h.assertTrue(goods.getItem(0).getCount()==2&&MetroCrime.stolen(goods.getItem(0)),"Unrelated stolen stack untouched");
        int slot=-1;for(int k=0;k<9;k++)if(goods.getItem(k).is(WorkshopContent.REPAIR_KIT.get()))slot=k;
        h.assertTrue(slot>=0&&l.listPlayerMarket(mechanic,goods,9,slot,1,55),"Actual personal production can enter player market");
        int listing=l.metroPlayerMarket.own(mechanic).id();l=reload(h,l);var dest=new SimpleContainer(9);
        h.assertTrue(l.buyPlayerMarket(buyer,dest,9,listing)&&dest.getItem(0).is(WorkshopContent.REPAIR_KIT.get())&&l.credits(mechanic)==60&&l.credits(buyer)==45&&l.merchantBudget()==merchant+3,"Personal manufacturing and sale conserve balances and goods");
        var food=new SimpleContainer(9);food.setItem(0,ResourceQuality.harvested(WorkshopContent.SEWER_MEAT.get(),1,1,1));food.setItem(1,new ItemStack(net.minecraft.world.item.Items.STICK));
        h.assertTrue(l.postPlayerOrder(buyer,6,1,1,1,12)&&MetroPlayerOrders.bestCraft(l,cook,food,9)!=null&&MetroPlayerOrders.bestCraft(l,mechanic,food,9)==null,"Funded meal demand points to real private recipe");
        h.assertTrue(l.skewerPlayer(cook,food,9),"Existing personal recipe supplies market");
        int cooked=-1;for(int k=0;k<9;k++)if(food.getItem(k).is(WorkshopContent.RAT_SKEWER.get()))cooked=k;
        h.assertTrue(cooked>=0&&MetroPlayerOrders.bestSupply(l,cook,food,9)!=null,"Funded order now ready for real player-prepared skewer");
        int order=l.metroPlayerOrders.own(buyer).id();
        h.assertTrue(l.fillPlayerOrder(cook,food,9,cooked,order)&&l.claimPlayerOrder(buyer,dest,9)&&l.credits(cook)==11&&l.credits(buyer)==33,"Cook supplies funded demand with actual private output");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroCanteenSpecialties(GameTestHelper h){
        var cook=UUID.randomUUID();var customer=UUID.randomUUID();var courier=UUID.randomUUID();var l=fixture(h,cook,customer,courier);
        for(var id:new UUID[]{cook,customer,courier}){
            l.welcome.start(id);l.welcome.complete(id,WelcomeContract.Path.LOGISTICS);l.welcome.claim(id);
            l.welcome.chooseFocus(id,id.equals(cook)?WorkshopLedger.Profession.COOK:WorkshopLedger.Profession.LOGISTICS);
        }
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);
        tag.getCompound("Balances").putInt(customer.toString(),100);l=WorkshopLedger.load(tag,reg);
        var west=MetroMeals.Route.CALDERAS;var east=MetroMeals.Route.DOCK;var foundry=MetroMeals.Route.FOUNDRY;
        var inv=new SimpleContainer(9);inv.setItem(0,new ItemStack(WorkshopContent.RAT_SKEWER.get(),3));
        int food=l.foodBudget(),central=l.rations(),industry=l.budget();
        h.assertTrue(l.regionalSpecialtyOffer(cook,inv,9,0,west)==9&&l.regionalSpecialtyOffer(cook,inv,9,0,east)==0&&l.regionalSpecialtyOffer(courier,inv,9,0,west)==0,"Regional SKU and profession are authoritative");
        var rows=MetroCanteenRows.rows(l,cook,inv,9,0,west);
        h.assertTrue(FixerNet.View.decode(new FixerNet.View(true,0,rows,MetroCanteenRows.desk(west)).encode()).rows().equals(rows)&&FixerDesk.resolve(rows,"mc_sell","sell:0:0:9")!=null,"Native canteen snapshot and quote");
        h.assertTrue(StarterGuide.ordinary(l,cook,inv,9).stream().anyMatch(o->o.target().equals(west.terminal)&&o.title().startsWith("Abastecimiento")),"Local demand discoverable");
        h.assertTrue(l.sellRegionalSpecialty(cook,inv,9,0,west)&&l.sellRegionalSpecialty(cook,inv,9,0,west)&&!l.sellRegionalSpecialty(cook,inv,9,0,west),"Finite shelf, no repeat after full");
        h.assertTrue(inv.getItem(0).getCount()==1&&l.credits(cook)==18&&l.foodBudget()==food-18&&l.rations()==central&&l.budget()==industry&&l.daily(cook).ordinary()==0,"Goods and funds conserved, no public quota or freight change");
        h.assertTrue(FixerDesk.resolve(MetroCanteenRows.rows(l,cook,inv,9,0,west),"mc_sell","sell:0:0:9")==null,"Stale quote rejected");
        l=reload(h,l);var full=new SimpleContainer(1);full.setItem(0,new ItemStack(net.minecraft.world.item.Items.STONE,64));
        h.assertTrue(l.buyRegionalSpecialty(customer,full,1,west)==WorkshopLedger.Trade.FULL&&l.metroMeals.specialtyStock(west)==2,"Full inventory leaves stock intact");
        var bag=new SimpleContainer(9);
        h.assertTrue(l.buyRegionalSpecialty(customer,bag,9,west)==WorkshopLedger.Trade.BOUGHT&&bag.getItem(0).is(WorkshopContent.RAT_SKEWER.get())&&l.credits(customer)==88&&l.foodBudget()==food-6&&l.metroMeals.specialtyStock(foundry)==0,"Separate local shelf and conserved retail");
        var m=l.metroMeals;m.beginDay(0);
        h.assertTrue(m.serve(MetroMeals.Break.TESS,8000)&&!m.serve(MetroMeals.Break.TESS,8001)&&m.specialtyStock(west)==0&&m.stock(west)==0,"Named NPC consumes one real fallback meal");
        h.assertTrue(l.mealShipmentOffer(courier,west)&&l.pickupMealShipment(courier,west),"Ordinary freight stays independent");
        h.assertTrue(l.sellRegionalSpecialty(cook,inv,9,0,west)&&l.deliverMealShipment(courier,west)&&m.stock(west)==4&&m.specialtyStock(west)==1,"Specialty sale cannot displace reserved rations");
        var bad=new SimpleContainer(9);bad.setItem(0,MetroCrime.stolenStack(WorkshopContent.BAT_SKEWER.get(),1));
        h.assertTrue(!l.sellRegionalSpecialty(cook,bad,9,0,east),"No laundering stolen food");
        bad.setItem(0,new ItemStack(WorkshopContent.BAT_SKEWER.get()));
        h.assertTrue(l.regionalSpecialtyOffer(cook,bad,9,0,east)==32&&l.sellRegionalSpecialty(cook,bad,9,0,east),"Distinct dock menu");
        l=reload(h,l);m=l.metroMeals;
        h.assertTrue(m.specialtyStock(west)==1&&m.specialtyStock(east)==1&&m.stock(west)==4,"Regional specialty shelves persist independently");
        m.beginDay(1);
        h.assertTrue(m.serve(MetroMeals.Break.TESS,WorkshopLedger.DAY+8000)&&m.stock(west)==3&&m.specialtyStock(west)==1,"Ordinary ration preferred when available");
        var newcomer=UUID.randomUUID();l.alphaArrival(newcomer);
        var snapshot=l.save(new CompoundTag(),reg);snapshot.putLong("ActiveTicks",WorkshopLedger.DAY+8000);
        snapshot.putInt("FoodBudget",MetroMeals.SPECIAL_RESERVE);
        snapshot.getCompound("Balances").putInt(newcomer.toString(),20);
        l=WorkshopLedger.load(snapshot,reg);
        var freshBag=new SimpleContainer(9);
        h.assertTrue(!l.playerMarketEligible(newcomer)&&l.regionalSpecialtyCheck(newcomer,freshBag,9,west)==WorkshopLedger.Trade.BOUGHT,"Food retail available without career tutorial");
        bad.setItem(0,new ItemStack(WorkshopContent.BAT_SKEWER.get()));
        h.assertTrue(l.regionalSpecialtyOffer(cook,bad,9,0,east)==0&&!l.sellRegionalSpecialty(cook,bad,9,0,east)&&l.foodBudget()==MetroMeals.SPECIAL_RESERVE,"Shared food reserve protected even with local demand");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroFoundryLocalSupply(GameTestHelper h){
        var trader=UUID.randomUUID();var courier=UUID.randomUUID();var mechanic=UUID.randomUUID();var inspector=UUID.randomUUID();
        var l=fixture(h,trader,courier,mechanic,inspector);
        var ids=new UUID[]{trader,courier,mechanic,inspector};
        var skills=new WorkshopLedger.Profession[]{WorkshopLedger.Profession.TRADER,WorkshopLedger.Profession.LOGISTICS,WorkshopLedger.Profession.MECHANIC,WorkshopLedger.Profession.RECOVERY};
        for(int i=0;i<ids.length;i++){var id=ids[i];l.welcome.start(id);l.welcome.complete(id,WelcomeContract.Path.LOGISTICS);l.welcome.claim(id);l.welcome.chooseFocus(id,skills[i]);}
        var ch=MetroFoundry.Input.CH;var el=MetroFoundry.Input.EL;
        var bag=new SimpleContainer(9);bag.setItem(0,ResourceQuality.harvested(ch.item(),5,1,1));bag.setItem(1,ResourceQuality.harvested(el.item(),3,1,1));
        int cash=l.budget(),central=l.scrap(),merchant=l.merchantScrap();
        h.assertTrue(l.localFoundryOffer(trader,bag,9,0,ch)==7&&l.localFoundryOffer(trader,bag,9,1,el)==19&&l.localFoundryOffer(mechanic,bag,9,0,ch)==0,"Original industrial demand and professional eligibility");
        var rows=MetroFoundryRows.rows(l,trader,bag,9,0,false);
        h.assertTrue(FixerNet.View.decode(new FixerNet.View(true,0,rows,MetroFoundryRows.DESK).encode()).rows().equals(rows)&&FixerDesk.resolve(rows,"mf_ch","input:0:0:7")!=null,"Native foundry quote and view");
        h.assertTrue(StarterGuide.ordinary(l,trader,bag,9).stream().anyMatch(o->o.title().startsWith("Contingencia")&&o.target().equals(MetroFoundryService.BENCH)),"Physical supply opportunity discoverable");
        var cargo=UUID.randomUUID();var route=MetroFreight.Route.WEST;
        h.assertTrue(l.reserveDelivery(cargo,courier,3,route)&&l.sellLocalFoundryInput(trader,bag,9,0,ch)&&!l.sellLocalFoundryInput(trader,bag,9,0,ch),"Committed freight counts toward contingency threshold");
        h.assertTrue(l.metroFoundry.scrap()==1&&l.reservedFoundryDeliveryUnits()==3&&l.merchantScrap()==merchant&&l.scrap()==central&&l.budget()==cash-7&&l.credits(trader)==7,"Only real local inventory and payment change");
        h.assertTrue(FixerDesk.resolve(MetroFoundryRows.rows(l,trader,bag,9,0,false),"mf_ch","input:0:0:7")==null,"Old quote invalidated");
        h.assertTrue(l.sellLocalFoundryInput(trader,bag,9,1,el)&&l.sellLocalFoundryInput(trader,bag,9,1,el)&&!l.sellLocalFoundryInput(trader,bag,9,1,el),"Emergency EL ceiling is two");
        l=reload(h,l);
        h.assertTrue(l.metroFoundry.scrap()==1&&l.metroFoundry.electronics()==2&&l.credits(trader)==45&&l.daily(trader).ordinary()==0&&l.reservedFoundryDeliveryUnits()==3,"Persistent local stock and reserved route");
        h.assertTrue(l.pickUpDelivery(cargo,courier,route.origin)&&l.inspectFreight(cargo,courier,route)&&l.completeDelivery(cargo,courier,route.destination)&&l.metroFoundry.scrap()==4,"Original courier delivers all reserved goods");
        h.assertTrue(l.acceptFoundry(mechanic,1),"Actual materials create production work");
        var job=l.metroFoundry.job();h.assertTrue(FixerDesk.resolve(MetroFoundryRows.rows(l,mechanic,bag,9,0,false),"mf_work",job.id().toString())!=null&&FixerDesk.resolve(MetroFoundryRows.rows(l,mechanic,bag,9,0,true),"mf_work",job.id().toString())==null,"Busy bench denies another start");
        h.assertTrue(l.completeFoundry(mechanic,job.id())&&l.metroFoundry.scrap()==2&&l.metroFoundry.electronics()==1&&l.metroFoundry.kits()==1,"Real production consumes mixed supply once");
        var wrong=new SimpleContainer(9);wrong.setItem(0,ResourceQuality.retail(ch.item(),1,1,1));wrong.setItem(1,ResourceQuality.harvested(ch.item(),1,0,1));wrong.setItem(2,ResourceQuality.harvested(ch.item(),1,1,2));wrong.setItem(3,MetroCrime.stolenStack(ch.item(),1));
        for(int slot=0;slot<4;slot++)h.assertTrue(l.localFoundryOffer(trader,wrong,9,slot,ch)==0,"No retail loop, contamination, advanced or stolen substitution");
        h.assertTrue(l.metroSubstation.survey(inspector)&&l.metroSubstation.supply(trader)&&l.metroSubstation.install(mechanic)&&!l.sellLocalFoundryInput(trader,bag,9,1,el),"Permanent certified route replaces direct EL contingency");
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);tag.putInt("Budget",MetroFoundry.LOCAL_RESERVE);l=WorkshopLedger.load(tag,reg);
        h.assertTrue(l.localFoundryOffer(trader,bag,9,0,ch)==0&&!l.sellLocalFoundryInput(trader,bag,9,0,ch)&&l.budget()==MetroFoundry.LOCAL_RESERVE,"Industrial reserve cannot be drained by spot purchasing");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroWholesaleChain(GameTestHelper h){
        var gatherer=UUID.randomUUID();var trader=UUID.randomUUID();var customer=UUID.randomUUID();
        var l=fixture(h,gatherer,trader,customer);
        var ids=new UUID[]{gatherer,trader,customer};
        var skills=new WorkshopLedger.Profession[]{WorkshopLedger.Profession.RECOVERY,WorkshopLedger.Profession.TRADER,WorkshopLedger.Profession.MECHANIC};
        for(int k=0;k<ids.length;k++){var id=ids[k];l.welcome.start(id);l.welcome.complete(id,WelcomeContract.Path.LOGISTICS);l.welcome.claim(id);l.welcome.chooseFocus(id,skills[k]);}
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);tag.getCompound("Balances").putInt(trader.toString(),100);tag.getCompound("Balances").putInt(customer.toString(),100);l=WorkshopLedger.load(tag,reg);
        var raw=new SimpleContainer(9);var material=ResourceQuality.harvested(WorkshopContent.SCRAP.get(),3,1,1);raw.setItem(0,material.copy());
        int fees=l.merchantBudget(),industry=l.budget();
        h.assertTrue(!l.listPlayerMarket(gatherer,raw,9,0,3,18)&&l.postPlayerOrder(customer,0,1,1,3,18),"Collector cannot operate public listing business");
        int normal=l.metroPlayerOrders.own(customer).id();
        h.assertTrue(!l.fillPlayerOrder(gatherer,raw,9,0,normal)&&MetroPlayerOrders.bestSupply(l,gatherer,raw,9)==null&&l.cancelPlayerOrder(customer),"Only merchant-funded orders admit collector");
        h.assertTrue(l.postPlayerOrder(trader,0,1,1,3,18)&&l.credits(trader)==82,"Merchant pays actual capital");
        var order=l.metroPlayerOrders.own(trader);
        var rows=MetroMarketRows.rows(l,gatherer,raw,9,0,true);
        h.assertTrue(MetroPlayerOrders.wholesale(l,order)&&MetroPlayerOrders.supplierSkill(l,gatherer,order)==WorkshopLedger.Profession.RECOVERY&&FixerDesk.resolve(rows,"pm_fill_"+order.id(),"order:"+order.id()+":18:"+MetroMarketRows.quote(0,material,18))!=null,"Wholesale native quote");
        h.assertTrue(StarterGuide.ordinary(l,gatherer,raw,9).stream().anyMatch(o->o.skill()==WorkshopLedger.Profession.RECOVERY&&o.path()==WelcomeContract.Path.RECOVERY&&o.title().startsWith("Pedido mayorista")),"Collector's own career guide");
        h.assertTrue(!l.fillPlayerOrder(trader,raw,9,0,order.id())&&!l.fillPlayerOrder(customer,raw,9,0,order.id())&&l.fillPlayerOrder(gatherer,raw,9,0,order.id())&&raw.isEmpty()&&l.credits(gatherer)==17,"Exact goods, role and single escrow payment");
        l=reload(h,l);var warehouse=new SimpleContainer(9);var bought=new SimpleContainer(9);
        h.assertTrue(l.claimPlayerOrder(trader,warehouse,9)&&ItemStack.matches(warehouse.getItem(0),material)&&l.listPlayerMarket(trader,warehouse,9,0,3,23),"Trader receives original parcel and can distribute it");
        int listing=l.metroPlayerMarket.own(trader).id();l=reload(h,l);
        h.assertTrue(l.buyPlayerMarket(customer,bought,9,listing)&&ItemStack.matches(bought.getItem(0),material)&&l.credits(customer)==77&&l.credits(trader)==103&&l.credits(gatherer)==17&&l.merchantBudget()==fees+3&&l.budget()==industry,"Full producer-merchant-consumer cycle conserves material and credits");
        h.assertTrue(l.daily(gatherer).ordinary()==0&&l.daily(trader).ordinary()==0,"No public quota or extra XP minted");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroPrivateBenchClock(GameTestHelper h){
        var id=UUID.randomUUID();var job=new MechanicService.PrivateWork(id,100,100,0,3);
        h.assertTrue(job.advance(100)==job&&!job.complete()&&!job.interrupted(100,true),"Repeated tick cannot advance fabrication");
        h.assertTrue(job.interrupted(102,true)&&job.interrupted(101,false)&&job.interrupted(99,true),"Gap, missing player and reversed clock interrupt");
        job=job.advance(101);h.assertTrue(job.elapsed()==1&&job.started()==100&&job.player().equals(id)&&!job.complete(),"One physical tick per progress");
        job=job.advance(102);h.assertTrue(!job.complete(),"No early settlement");
        job=job.advance(103);h.assertTrue(job.complete(),"Exact completion threshold");
        boolean blocked=false;try{job.advance(104);}catch(IllegalStateException expected){blocked=true;}
        h.assertTrue(blocked,"Completed work cannot advance or replay");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroFoundryExportChain(GameTestHelper h){
        var first=UUID.randomUUID();var second=UUID.randomUUID();var mechanic=UUID.randomUUID();
        var l=fixture(h,first,second,mechanic);
        for(var id:new UUID[]{first,second,mechanic}){l.welcome.start(id);l.welcome.complete(id,WelcomeContract.Path.LOGISTICS);l.welcome.claim(id);l.welcome.chooseFocus(id,id.equals(mechanic)?WorkshopLedger.Profession.MECHANIC:WorkshopLedger.Profession.LOGISTICS);}
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);tag.getCompound("MetroFoundry").putInt("Kits",3);l=WorkshopLedger.load(tag,reg);
        var bag=new SimpleContainer(9);int cash=l.budget(),merchant=l.merchantBudget();
        h.assertTrue(!l.foundryExportOffer(first)&&!l.pickupFoundryExport(first)&&l.metroFoundry.kits()==3,"Protect local retail and pump reserves");
        tag=l.save(new CompoundTag(),reg);tag.getCompound("MetroFoundry").putInt("Kits",4);l=WorkshopLedger.load(tag,reg);
        h.assertTrue(l.foundryExportOffer(first)&&!l.foundryExportOffer(mechanic)&&StarterGuide.ordinary(l,first,bag,9).stream().anyMatch(o->o.title().equals("Exportación industrial")&&o.target().equals(MetroExport.ORIGIN)),"Surplus creates an actual logistics opportunity");
        var quote=MetroFoundryRows.rows(l,first,bag,9,0,false);
        h.assertTrue(FixerDesk.resolve(quote,"mf_export_pickup","export:4:false:-1")!=null,"Native manifest quote");
        h.assertTrue(l.pickupFoundryExport(first)&&l.metroFoundry.kits()==2&&l.budget()==cash&&l.credits(first)==0&&!l.canAcceptJob(first,false)&&!l.foundryExportOffer(second),"Real stock custody and no early payment");
        h.assertTrue(!l.deliverFoundryExport(first)&&!l.inspectFoundryExport(second)&&l.inspectFoundryExport(first)&&!l.inspectFoundryExport(first),"Owner and mandatory inspection");
        var objective=MetroExport.objective(l,first);h.assertTrue(objective.target().equals(MetroExport.DEST),"Navigation advances after weighing");
        l=reload(h,l);
        h.assertTrue(l.metroExport.checked()&&l.returnFoundryExport(first)&&!l.metroExport.checked()&&l.pickupFoundryExport(second)&&l.metroFoundry.kits()==2&&l.budget()==cash,"Return preserves consignment, not duplicate stock");
        h.assertTrue(MetroExport.objective(l,second).target().equals(MetroExport.SCALE)&&!l.deliverFoundryExport(second)&&l.inspectFoundryExport(second)&&l.deliverFoundryExport(second)&&!l.deliverFoundryExport(second),"Replacement carrier reweighs and settles once");
        h.assertTrue(l.budget()==cash+MetroExport.NET&&l.credits(second)==MetroExport.WAGE&&l.credits(first)==0&&l.merchantBudget()==merchant&&l.daily(second).ordinary()==1&&l.metroFoundry.kits()==2,"Exact external price split and no duplicate goods");
        tag=l.save(new CompoundTag(),reg);tag.getCompound("MetroFoundry").putInt("Kits",4);l=WorkshopLedger.load(tag,reg);
        h.assertTrue(!l.foundryExportOffer(first)&&MetroExport.objective(l,second)==null,"One delivery per active day and no stale tracking");
        tag=l.save(new CompoundTag(),reg);tag.putLong("ActiveTicks",WorkshopLedger.DAY+6001);l=WorkshopLedger.load(tag,reg);
        h.assertTrue(l.foundryExportOffer(first),"Next active day can export newly available surplus");
        var state=new MetroExport();
        h.assertTrue(state.prepare(4,6000)&&state.pickup(first,6000)&&state.expire(6000+MetroExport.CUSTODY)&&state.prepared()&&!state.checked()&&state.owner()==null&&state.pickup(second,6000+MetroExport.CUSTODY),"Expired cargo is reassigned without new goods");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroSerumWholesaleProduction(GameTestHelper h){
        var collector=UUID.randomUUID();var chemist=UUID.randomUUID();var farmer=UUID.randomUUID();var apprentice=UUID.randomUUID();
        var l=fixture(h,collector,chemist,farmer,apprentice);
        var people=new UUID[]{collector,chemist,farmer,apprentice};
        var careers=new WorkshopLedger.Profession[]{WorkshopLedger.Profession.RECOVERY,WorkshopLedger.Profession.CHEMIST,WorkshopLedger.Profession.COOK,WorkshopLedger.Profession.CHEMIST};
        for(int k=0;k<people.length;k++){var id=people[k];l.welcome.start(id);l.welcome.complete(id,WelcomeContract.Path.TECHNICAL);l.welcome.claim(id);l.welcome.chooseFocus(id,careers[k]);}
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);
        tag.getCompound("Agriculture").getCompound("Practices").putInt(chemist.toString(),3);
        tag.getCompound("CharacterXP").putInt(chemist.toString(),DistrictBalance.threshold(6));
        var rank=new CompoundTag();rank.putInt("XP",DistrictBalance.professionThreshold(2));rank.putLong("Day",DistrictBalance.day());tag.getCompound("ChemistProgress").put(chemist.toString(),rank);
        tag.getCompound("Balances").putInt(chemist.toString(),100);tag.getCompound("Balances").putInt(farmer.toString(),100);l=WorkshopLedger.load(tag,reg);
        var raw=new SimpleContainer(9);var guano=ResourceQuality.harvested(WorkshopContent.BAT_GUANO.get(),1,1,2);raw.setItem(0,guano.copy());
        var serum2=ResourceQuality.harvested(WorkshopContent.GROWTH_SERUM.get(),1,1,2);
        var serum3=ResourceQuality.harvested(WorkshopContent.GROWTH_SERUM.get(),1,1,3);
        h.assertTrue(l.alchemistTrained(chemist)&&!l.alchemistTrained(apprentice)&&!MetroPlayerMarket.supplier(l,apprentice,9),"Accreditation matters for chemical sales");
        h.assertTrue(l.postPlayerOrder(chemist,11,1,1,1,20),"Chemist funds real T2 nutrient order");
        var order=l.metroPlayerOrders.own(chemist);
        h.assertTrue(MetroPlayerOrders.wholesale(l,order)&&MetroPlayerOrders.supplierSkill(l,collector,order)==WorkshopLedger.Profession.RECOVERY&&MetroPlayerOrders.bestSupply(l,collector,raw,9)!=null,"Collector is a qualified nutrient wholesaler");
        h.assertTrue(!l.listPlayerMarket(collector,raw,9,0,1,20)&&l.fillPlayerOrder(collector,raw,9,0,order.id())&&raw.isEmpty()&&l.credits(collector)==19,"Exact input removed, no public listing career bypass");
        l=reload(h,l);var lab=new SimpleContainer(9);
        h.assertTrue(l.claimPlayerOrder(chemist,lab,9)&&ItemStack.matches(lab.getItem(0),guano),"Exact harvested nutrient survives transport and reload");
        lab.setItem(1,new ItemStack(WorkshopContent.FILTERED_WATER.get()));lab.setItem(2,new ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE,3));
        h.assertTrue(l.postPlayerOrder(farmer,9,1,1,3,48)&&MetroPlayerOrders.bestCraft(l,chemist,lab,9)!=null&&MetroPlayerOrders.bestSupply(l,chemist,lab,9)==null,"Funded three-dose demand finds real batch preparation");
        h.assertTrue(StarterGuide.ordinary(l,chemist,lab,9).stream().anyMatch(o->o.title().startsWith("Fabricar para pedido")&&o.target().equals(AgricultureService.LAB))&&ItemStack.matches(lab.getItem(0),guano)&&lab.getItem(2).getCount()==3,"Preview routes to real lab without spending ingredients");
        h.assertTrue(l.cancelPlayerOrder(farmer)&&MetroPlayerOrders.bestCraft(l,chemist,lab,9)==null,"Canceled order clears preview");
        var stolen=guano.copy();var mark=stolen.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA).copyTag();mark.putBoolean("NdStolen",true);stolen.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.of(mark));
        lab.setItem(0,stolen);h.assertTrue(l.agriculture.serumBatch(l,chemist,lab,9,0)==DistrictAgriculture.Result.NO_INPUT&&ItemStack.matches(lab.getItem(0),stolen),"Stolen nutrient cannot be laundered into legal serum");
        lab.setItem(0,guano.copy());
        h.assertTrue(l.agriculture.serumBatch(l,chemist,lab,9,0)==DistrictAgriculture.Result.OK,"Actual U02 recipe produces serum");
        int slot=-1;for(int k=0;k<9;k++)if(lab.getItem(k).is(WorkshopContent.GROWTH_SERUM.get()))slot=k;
        h.assertTrue(slot>=0&&lab.getItem(slot).getCount()==4&&MetroPlayerMarket.canonicalSerum(lab.getItem(slot),9),"Four genuine tier-two doses");
        h.assertTrue(!MetroPlayerMarket.valid(ResourceQuality.harvested(WorkshopContent.BAT_GUANO.get(),1,2,2))&&!MetroPlayerMarket.valid(MetroCrime.stolenStack(WorkshopContent.GROWTH_SERUM.get(),1))&&!MetroPlayerMarket.valid(ResourceQuality.retail(WorkshopContent.GROWTH_SERUM.get(),1,1,2)),"No unsupported quality, stolen or noncanonical serum substitution");
        h.assertTrue(!l.postPlayerOrder(farmer,9,2,1,1,16)&&l.postPlayerOrder(farmer,9,1,1,1,16),"Tier encoded by distinct SKU only");
        var request=l.metroPlayerOrders.own(farmer);
        h.assertTrue(request.matches(serum2)&&!request.matches(serum3)&&!request.matches(new ItemStack(WorkshopContent.GROWTH_SERUM.get())),"Orders cannot substitute serum tiers");
        h.assertTrue(!l.fillPlayerOrder(apprentice,lab,9,slot,request.id())&&StarterGuide.ordinary(l,chemist,lab,9).stream().anyMatch(o->o.skill()==WorkshopLedger.Profession.CHEMIST&&o.path()==WelcomeContract.Path.TECHNICAL&&o.target().equals(MetroPlayerMarket.DESK)),"Actual output guides trained chemical supplier");
        h.assertTrue(l.fillPlayerOrder(chemist,lab,9,slot,request.id())&&lab.getItem(slot).getCount()==3&&l.credits(chemist)==95&&l.credits(farmer)==84,"Exact funded serum settlement");
        l=reload(h,l);var farm=new SimpleContainer(9);
        h.assertTrue(l.claimPlayerOrder(farmer,farm,9)&&ItemStack.matches(farm.getItem(0),serum2)&&l.listPlayerMarket(chemist,lab,9,slot,3,48),"Serum tier survives pickup, residual batch can enter listings");
        int listing=l.metroPlayerMarket.own(chemist).id();l=reload(h,l);
        h.assertTrue(l.buyPlayerMarket(farmer,farm,9,listing)&&farm.getItem(0).getCount()==4&&ResourceQuality.tier(farm.getItem(0))==2&&l.credits(chemist)==140&&l.credits(farmer)==36,"Exact listed parcel and fee, no tier loss");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroChemicalCivicAndQ01(GameTestHelper h){
        var chemist=UUID.randomUUID();var trader=UUID.randomUUID();var cook=UUID.randomUUID();
        var l=fixture(h,chemist,trader,cook);
        var people=new UUID[]{chemist,trader,cook};var careers=new WorkshopLedger.Profession[]{WorkshopLedger.Profession.CHEMIST,WorkshopLedger.Profession.TRADER,WorkshopLedger.Profession.COOK};
        for(int k=0;k<people.length;k++){var id=people[k];l.welcome.start(id);l.welcome.complete(id,WelcomeContract.Path.TECHNICAL);l.welcome.claim(id);l.welcome.chooseFocus(id,careers[k]);}
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);
        tag.getCompound("Agriculture").getCompound("Practices").putInt(chemist.toString(),3);
        tag.putInt("Rations",4);tag.getCompound("FoodProduction").putInt("Protein",2);tag.getCompound("ChemicalExchange").putInt("Raw",2);l=WorkshopLedger.load(tag,reg);
        var bag=new SimpleContainer(9);bag.setItem(0,ResourceQuality.harvested(WorkshopContent.GROWTH_SERUM.get(),2,1,2));
        int food=l.foodBudget();
        h.assertTrue(l.civicSerumSlot(chemist,bag,9)==0&&l.civicSerumSlot(trader,bag,9)<0&&l.civicSerumSlot(cook,bag,9)<0,"Emergency garden buys only from accredited alchemist");
        var rows=LocalServiceRows.rows(l,chemist,WorkerNpc.Role.IVO,bag,9,false,false);
        h.assertTrue(FixerDesk.resolve(rows,"civic_serum","civic:serum:"+l.activeTicks()/WorkshopLedger.DAY+":0")!=null,"Native civic quote");
        h.assertTrue(l.supplyCivicSerum(chemist,bag,9)&&bag.getItem(0).getCount()==1&&l.foodBudget()==food-14&&l.credits(chemist)==14&&l.civicGarden.nutrient()&&!l.supplyCivicSerum(chemist,bag,9),"Only one paid dose for actual next planting");
        l=reload(h,l);var ada=UUID.randomUUID();
        h.assertTrue(l.civicGarden.nutrient()&&l.civicGarden.plant(l,ada)&&!l.civicGarden.nutrient()&&l.agriculture.plot(CivicGarden.PLOT).yield()==4&&!l.supplyCivicSerum(chemist,bag,9),"Persistent nutrient actually consumed for enriched crop");
        var raw=new SimpleContainer(9);raw.setItem(0,ResourceQuality.harvested(WorkshopContent.RAT_DUNG.get(),2,1,1));raw.setItem(1,MetroCrime.stolenStack(WorkshopContent.RAT_DUNG.get(),3));
        int funds=l.chemicalFunds();
        h.assertTrue(l.chemicalOrganicPlan(trader,raw,9)==null,"No partial or stolen organic supply");
        raw.setItem(2,ResourceQuality.harvested(WorkshopContent.RAT_DUNG.get(),4,1,1));
        h.assertTrue(l.chemicalOrganicPlan(cook,raw,9)==null&&l.chemicalOrganicPlan(trader,raw,9)!=null,"Correct profession and full lot");
        h.assertTrue(FixerDesk.resolve(ChemicalService.rows(l,trader,raw,9),"chemical_organic","q01:organic:"+l.activeTicks()/WorkshopLedger.DAY+":2")!=null,"Q01 native quote reflects raw stock");
        h.assertTrue(l.supplyChemicalOrganic(trader,raw,9)&&l.chemicalRaw()==5&&l.chemicalFunds()==funds-9&&l.credits(trader)==9&&raw.getItem(2).getCount()==3&&MetroCrime.stolen(raw.getItem(1)),"Original selected units enter real raw inventory");
        l=reload(h,l);h.assertTrue(l.prepareChemical()&&l.chemicalRaw()==3&&l.chemicalStock()==1&&!l.supplyChemicalOrganic(trader,raw,9)&&l.daily(trader).ordinary()==0,"Actual cell production uses local raw supply; persistent daily limit");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroExpandedMarketProtocol(GameTestHelper h){
        var people=new UUID[9];for(int k=0;k<people.length;k++)people[k]=UUID.randomUUID();
        var l=fixture(h,people);
        var reg=h.getLevel().registryAccess();
        for(var id:people){l.welcome.start(id);l.welcome.complete(id,WelcomeContract.Path.LOGISTICS);l.welcome.claim(id);l.welcome.chooseFocus(id,WorkshopLedger.Profession.TRADER);}
        var tag=l.save(new CompoundTag(),reg);for(var id:people)tag.getCompound("Balances").putInt(id.toString(),1000);l=WorkshopLedger.load(tag,reg);
        for(int k=1;k<people.length;k++)h.assertTrue(l.postPlayerOrder(people[k],0,1,1,1,6),"Eight active requests");
        var bag=new SimpleContainer(9);bag.setItem(0,ResourceQuality.harvested(WorkshopContent.SCRAP.get(),3,1,1));
        var rows=MetroMarketRows.rows(l,people[0],bag,9,0,true);
        h.assertTrue(rows.size()==64&&FixerNet.View.decode(new FixerNet.View(true,1000,rows,"LONJA_DEPOSIT").encode()).rows().equals(rows),"Full expanded catalogue fits existing 64-row native protocol");
        h.assertTrue(MetroMarketRows.action("pm_order_12_1_1_3")&&!MetroMarketRows.action("pm_order_13_1_1_3"),"Bound family ID parsing");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroTriageWaitingLifecycle(GameTestHelper h){
        var q=new MetroTriageWaiting();var a=UUID.randomUUID();var b=UUID.randomUUID();
        h.assertTrue(q.join(a,100)&&q.current(100)!=null&&!q.join(b,100)&&q.current(99)==null,"Physical wait lifetime and single occupant");
        var key=q.current(100).key();
        q.serving(b,true);h.assertTrue(!q.serving(),"Only ticket owner can be marked serving");
        q.serving(a,true);h.assertTrue(q.serving()&&q.current(6099)!=null&&q.current(6100)==null,"Wait expires after five active minutes");
        q.expire(6100);h.assertTrue(!q.serving()&&q.join(b,6100)&&!q.current(6100).key().equals(key),"Expiry releases queue and invalidates identity");
        var r1=new MetroTriageService.Request(a,1000);var r2=new MetroTriageService.Request(b,1000);
        h.assertTrue(!r1.key().equals(r2.key())&&!r1.valid(b,999)&&!r1.valid(a,1000),"Consent identities cannot collide on same expiry");
        h.assertTrue(q.leave(b)&&q.current(6100)==null,"Revocation clears queue");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroFactionCustody(GameTestHelper h){
        var thief=UUID.randomUUID();var ally=UUID.randomUUID();var loyal=UUID.randomUUID();var outsider=UUID.randomUUID();
        var l=fixture(h,thief,ally,loyal,outsider);
        for(var id:new UUID[]{thief,ally,loyal,outsider}){l.welcome.start(id);l.welcome.complete(id,WelcomeContract.Path.LOGISTICS);l.welcome.claim(id);l.welcome.chooseFocus(id,WorkshopLedger.Profession.TRADER);}
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);
        l.factionAward(ally,FactionAffinity.Faction.MILITECH,12);
        for(int day=0;day<5;day++)l.affinity.award(loyal,FactionAffinity.Faction.MILITECH,12,day);
        h.assertTrue(l.affinity.join(loyal,FactionAffinity.Faction.MILITECH,4),"Membership fixture");
        tag=l.save(new CompoundTag(),reg);tag.putLong("ActiveTicks",4L*WorkshopLedger.DAY+18000);l=WorkshopLedger.load(tag,reg);
        var site=MetroCrime.Site.SUMIDERO;var bag=new SimpleContainer(9);var material=new SimpleContainer(9);
        material.setItem(0,ResourceQuality.harvested(WorkshopContent.SCRAP.get(),2,1,1));
        int stock=l.metroResidues.raidStock(site),cash=l.budget(),merchant=l.merchantBudget();
        h.assertTrue(!l.metroTheft(loyal,bag,9,site,false)&&l.metroResidues.raidStock(site)==stock,"Militech member cannot raid own custody");
        h.assertTrue(l.metroTheft(thief,bag,9,site,false)&&!l.reinforceCustody(ally,material,9,site),"Unresolved or night case cannot be reinforced");
        tag=l.save(new CompoundTag(),reg);tag.putLong("ActiveTicks",5L*WorkshopLedger.DAY+6001);l=WorkshopLedger.load(tag,reg);
        h.assertTrue(l.restitute(outsider,bag,9,0,site)&&l.metroResidues.raidStock(site)==stock,"Real goods recovered");
        var desk=new MetroCustodyRows.Desk(site,false);var loss=l.metroIncidents.get(site);
        var rows=MetroCustodyRows.rows(l,ally,material,9,desk);
        h.assertTrue(FixerNet.View.decode(new FixerNet.View(true,0,rows,MetroCustodyRows.desk(site,false)).encode()).rows().equals(rows)&&FixerDesk.resolve(rows,"mcust_reinforce",loss.key()+":0")!=null,"Case-specific native custody quote");
        h.assertTrue(!l.reinforceCustody(outsider,material,9,site)&&!l.reinforceCustody(thief,material,9,site)&&l.reinforceCustody(ally,material,9,site)&&!l.reinforceCustody(loyal,material,9,site),"One qualified independent contribution");
        h.assertTrue(material.getItem(0).getCount()==1&&l.affinity.score(ally,FactionAffinity.Faction.MILITECH)==15&&l.credits(ally)==0&&l.budget()==cash&&l.merchantBudget()==merchant&&l.daily(ally).ordinary()==0,"Only seal material and limited affinity change");
        l=reload(h,l);h.assertTrue(l.metroCustody.active(site,false,l.activeTicks())&&!l.metroCustody.active(site,true,l.activeTicks()),"Persistent distinct custody");
        tag=l.save(new CompoundTag(),reg);tag.putLong("ActiveTicks",5L*WorkshopLedger.DAY+18001);l=WorkshopLedger.load(tag,reg);
        h.assertTrue(!l.metroTheft(thief,bag,9,site,false)&&l.metroTheft(outsider,bag,9,MetroCrime.Site.PUERTO,false),"Only affected depot protected; no district-wide block");
        tag=l.save(new CompoundTag(),reg);tag.putLong("ActiveTicks",6L*WorkshopLedger.DAY+18001);l=WorkshopLedger.load(tag,reg);
        h.assertTrue(!l.metroCustody.active(site,false,l.activeTicks())&&l.metroTheft(thief,new SimpleContainer(9),9,site,false),"Custody expires and actual stock becomes vulnerable again");
        var port=new MetroCustody();var bonded=new MetroIncidents.Loss(UUID.randomUUID(),thief,100,1,0,0,true,false);
        h.assertTrue(port.seal(MetroCrime.Site.PUERTO,bonded,101)&&port.active(MetroCrime.Site.PUERTO,true,102)&&!port.active(MetroCrime.Site.PUERTO,false,102)&&MetroCustody.guardPost(MetroCrime.Site.PUERTO,true).equals(MetroDistrict.p(527,29)),"Bonded depot has independent guard and custody scope");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroFactionLicenseEconomy(GameTestHelper h){
        var r=UUID.randomUUID();var c=UUID.randomUUID();var m=UUID.randomUUID();var low=UUID.randomUUID();
        var l=fixture(h,r,c,m,low);
        var ids=new UUID[]{r,c,m,low};var skills=new WorkshopLedger.Profession[]{WorkshopLedger.Profession.RECOVERY,WorkshopLedger.Profession.LOGISTICS,WorkshopLedger.Profession.MECHANIC,WorkshopLedger.Profession.RECOVERY};
        for(int k=0;k<ids.length;k++){var id=ids[k];l.welcome.start(id);l.welcome.complete(id,WelcomeContract.Path.RECOVERY);l.welcome.claim(id);l.welcome.chooseFocus(id,skills[k]);}
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);
        tag.getCompound("DangerZones").putBoolean("Installed",true);
        tag.getCompound("CharacterXP").putInt(r.toString(),DistrictBalance.threshold(15));
        tag.getCompound("CharacterXP").putInt(c.toString(),DistrictBalance.threshold(15));
        var rank=new CompoundTag();rank.putInt("XP",DistrictBalance.professionThreshold(3));rank.putLong("Day",DistrictBalance.day());tag.getCompound("RecoveryProgress").put(r.toString(),rank);
        for(var id:ids)tag.getCompound("Balances").putInt(id.toString(),100);
        l=WorkshopLedger.load(tag,reg);for(var id:ids)for(var faction:new FactionAffinity.Faction[]{FactionAffinity.Faction.CHATARREROS,FactionAffinity.Faction.QUIMIOBARONES})l.factionAward(id,faction,12);
        var yard=DangerZones.Zone.YARD;var deep=DangerZones.Zone.DEEP;
        h.assertTrue(!l.licenseOffer(r,deep)&&!DangerZones.entryAllowed(l,r,deep),"Collective frontier cannot be bypassed");
        var story=l.story;var goods=new SimpleContainer(9);goods.setItem(0,ResourceQuality.harvested(WorkshopContent.SCRAP.get(),2,1,1));goods.setItem(1,ResourceQuality.harvested(WorkshopContent.ELECTRONICS.get(),1,1,1));
        h.assertTrue(story.advance(l,r,DistrictStory.Action.MARKET)&&story.advance(l,c,DistrictStory.Action.WORKSHOP)&&story.inspectFilter(l,m)&&story.contribute(l,r,DistrictStory.Work.RECOVER)&&story.contribute(l,c,DistrictStory.Work.DELIVER)&&story.contribute(l,m,DistrictStory.Work.FABRICATE)&&story.advance(l,r,DistrictStory.Action.DEPOSIT,goods,9)&&story.advance(l,c,DistrictStory.Action.PICKUP)&&story.advance(l,c,DistrictStory.Action.DELIVER)&&story.inspectFilter(l,m)&&story.advance(l,r,DistrictStory.Action.CIVIC)&&story.advance(l,c,DistrictStory.Action.CIVIC)&&story.advance(l,m,DistrictStory.Action.COMMERCIAL),"Actual three-profession campaign unlock");
        h.assertTrue(!l.licenseOffer(low,deep)&&!l.licenseOffer(c,deep)&&l.licenseOffer(r,deep)&&!l.licenseOffer(r,yard),"Rank, profession and separate faction shifts");
        var rows=ChemicalService.rows(l,r,goods,9);
        h.assertTrue(FixerDesk.resolve(rows,"license_deep","license:0")!=null&&FixerNet.View.decode(new FixerNet.View(true,100,rows,"Q01").encode()).rows().equals(rows),"Native chemical permit quote");
        int chemical=l.chemicalFunds(),salvage=l.salvageFunds(),cash=l.budget();
        h.assertTrue(l.buyLicense(r,deep)&&!l.buyLicense(r,deep)&&l.credits(r)==60&&l.chemicalFunds()==chemical+40&&l.salvageFunds()==salvage&&DangerZones.entryAllowed(l,r,deep)&&!DangerZones.entryAllowed(l,r,yard),"Fee reaches only issuer treasury, exact temporary access");
        l=reload(h,l);h.assertTrue(MetroLicenses.valid(l,r,deep)&&l.story.frontierOpen(),"Permit persists with actual campaign");
        var permit=MetroLicenses.objective(l,r,deep);
        h.assertTrue(permit!=null&&permit.target().equals(DangerZones.DEEP_EXIT)&&permit.seconds()==1200&&LinkMissionGuide.objectives(l,r).stream().anyMatch(o->o.id().equals(permit.id()))&&MetroLicenses.objective(l,c,deep)==null,"Private permit expiry and exit navigation");
        tag=l.save(new CompoundTag(),reg);tag.putLong("ActiveTicks",12001);l=WorkshopLedger.load(tag,reg);
        h.assertTrue(l.licenseOffer(r,yard)&&FixerDesk.resolve(SalvageService.rows(l,r,goods,9),"license_yard","license:0")!=null&&l.buyLicense(r,yard)&&l.credits(r)==20&&l.salvageFunds()==salvage+40&&l.budget()==cash&&DangerZones.entryAllowed(l,r,yard)&&!DangerZones.hostile(l,r),"S03 permit makes limited truce without membership");
        h.assertTrue(l.affinity.member(r)==null&&l.affinity.score(r,FactionAffinity.Faction.CHATARREROS)==12&&l.daily(r).ordinary()==0,"No affinity, XP or quota awarded for payment");
        l.factionPenalty(r,FactionAffinity.Faction.CHATARREROS,12);
        h.assertTrue(!MetroLicenses.valid(l,r,yard)&&!DangerZones.entryAllowed(l,r,yard)&&DangerZones.hostile(l,r)&&MetroLicenses.objective(l,r,yard)==null&&l.metroLicenses.status(l,r,yard).startsWith("Permiso suspendido"),"Loss of standing invalidates truce and navigation immediately");
        tag=l.save(new CompoundTag(),reg);tag.putLong("ActiveTicks",36002);l=WorkshopLedger.load(tag,reg);
        h.assertTrue(!l.metroLicenses.active(r,deep,l.activeTicks())&&!l.metroLicenses.active(r,yard,l.activeTicks())&&!DangerZones.entryAllowed(l,r,deep),"Both permits expire independently");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroTraumaSupplyAndTreatment(GameTestHelper h){
        var a=UUID.randomUUID();var b=UUID.randomUUID();var med=UUID.randomUUID();var novice=UUID.randomUUID();var patient=UUID.randomUUID();var other=UUID.randomUUID();
        var people=new UUID[]{a,b,med,novice,patient,other};var l=fixture(h,people);
        for(int k=0;k<people.length;k++){
            var id=people[k];l.welcome.start(id);l.welcome.complete(id,k<2?WelcomeContract.Path.LOGISTICS:WelcomeContract.Path.TECHNICAL);l.welcome.claim(id);
            l.welcome.chooseFocus(id,k<2?WorkshopLedger.Profession.LOGISTICS:k<4?WorkshopLedger.Profession.RIPPERDOC:WorkshopLedger.Profession.COOK);
        }
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);
        tag.getCompound("ClinicalPractice").putInt(med.toString(),3);tag.getCompound("Balances").putInt(patient.toString(),150);tag.getCompound("Balances").putInt(other.toString(),65);l=WorkshopLedger.load(tag,reg);
        int industry=l.budget(),clinic=l.clinicFunds(),food=l.foodBudget();
        h.assertTrue(l.metroTrauma.funds()==220&&l.metroTrauma.ready()==0&&!l.traumaPatientOffer(patient)&&!l.prepareTrauma(med),"Corporate capital does not create ready medical stock");
        var bag=new SimpleContainer(9);var rows=MetroTraumaService.rows(l,a,MetroTraumaService.DISPATCH,false,false,false);
        h.assertTrue(FixerDesk.resolve(rows,"tt_pickup","pickup:220:0:0:false")!=null&&FixerNet.View.decode(new FixerNet.View(true,0,rows,MetroTraumaService.DISPATCH).encode()).rows().equals(rows)&&StarterGuide.ordinary(l,a,bag,9).stream().anyMatch(o->o.title().equals("Suministros de Trauma Team")),"Native dispatch quote and physical funded opportunity");
        h.assertTrue(!l.pickupTrauma(med)&&l.pickupTrauma(a)&&!l.pickupTrauma(b)&&!l.deliverTrauma(a)&&!l.canAcceptJob(a,false)&&l.metroTrauma.funds()==148&&l.credits(a)==0,"Prepaid lot and exclusive cargo, no early payout");
        h.assertTrue(MetroTrauma.objective(l,a).target().equals(MetroTrauma.SCALE)&&!l.inspectTrauma(b)&&l.inspectTrauma(a)&&MetroTrauma.objective(l,a).target().equals(MetroTrauma.DESK),"Actual weighing and owner-specific route");
        l=reload(h,l);h.assertTrue(l.returnTrauma(a)&&l.pickupTrauma(b)&&l.metroTrauma.funds()==148&&!l.metroTrauma.checked()&&!l.deliverTrauma(b),"Returned lot conserves prepaid stock and wage");
        h.assertTrue(l.inspectTrauma(b)&&l.deliverTrauma(b)&&!l.deliverTrauma(b)&&l.metroTrauma.raw()==4&&l.metroTrauma.ready()==0&&l.credits(b)==32,"Actual arrival and one salary");
        h.assertTrue(!l.prepareTrauma(novice)&&!l.traumaPatientOffer(patient)&&StarterGuide.ordinary(l,med,bag,9).stream().anyMatch(o->o.title().equals("Preparación corporativa")),"Accredited preparer required before care");
        h.assertTrue(l.prepareTrauma(med)&&l.metroTrauma.raw()==2&&l.metroTrauma.ready()==2&&l.metroTrauma.funds()==136&&l.credits(med)==12,"Preparation conserves stock and pays from corporate cash");
        l=reload(h,l);
        var patientRows=MetroTraumaService.rows(l,patient,MetroTraumaService.WARD,true,false,false);
        h.assertTrue(FixerDesk.resolve(patientRows,"tt_treat","treat:2:0")!=null&&FixerNet.View.decode(new FixerNet.View(true,150,patientRows,MetroTraumaService.WARD).encode()).rows().equals(patientRows),"Patient sees explicit local price");
        h.assertTrue(MetroTraumaService.rows(l,patient,MetroTraumaService.WARD,false,false,false).stream().noneMatch(r->r.id().equals("tt_treat")&&r.enabled())&&MetroTraumaService.rows(l,patient,MetroTraumaService.WARD,true,true,false).stream().noneMatch(r->r.id().equals("tt_treat")&&r.enabled()),"No quote for healthy patient or occupied bench");
        h.assertTrue(l.treatTrauma(patient)&&!l.treatTrauma(patient)&&l.credits(patient)==85&&l.metroTrauma.ready()==1&&l.metroTrauma.funds()==201,"Once per active day, exactly one dose and real payment");
        h.assertTrue(l.prepareTrauma(med)&&l.treatTrauma(other)&&l.credits(other)==0&&l.metroTrauma.raw()==0&&l.metroTrauma.ready()==2&&l.metroTrauma.funds()==254&&l.credits(med)==24,"Separate patient and operator settlements");
        h.assertTrue(l.budget()==industry&&l.clinicFunds()==clinic&&l.foodBudget()==food&&l.metroTriage.stock()==0&&l.daily(med).ordinary()==2&&l.daily(b).ordinary()==1&&l.daily(patient).ordinary()==0,"No subsidy from community, no use of patient work quota");
        l=reload(h,l);h.assertTrue(!l.traumaPatientOffer(patient)&&l.traumaFreightOffer(a),"Daily treatment restriction persisted; real remaining capacity creates demand");
        tag=l.save(new CompoundTag(),reg);tag.putLong("ActiveTicks",WorkshopLedger.DAY+6001);l=WorkshopLedger.load(tag,reg);
        h.assertTrue(l.treatTrauma(patient)&&l.credits(patient)==20&&l.metroTrauma.ready()==1,"Next active day permits new settlement");
        var exp=new MetroTrauma();h.assertTrue(exp.pickup(a,6000)&&exp.expire(6000+MetroTrauma.CUSTODY)&&exp.prepared()&&exp.pickup(b,6000+MetroTrauma.CUSTODY)&&exp.funds()==148,"Expired manifest is reassigned without duplicate spending");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroClinicalProductionCycle(GameTestHelper h){
        var med=UUID.randomUUID();var novice=UUID.randomUUID();var patient=UUID.randomUUID();var trader=UUID.randomUUID();
        var l=fixture(h,med,novice,patient,trader);var ids=new UUID[]{med,novice,patient,trader};
        for(int k=0;k<ids.length;k++){var id=ids[k];l.welcome.start(id);l.welcome.complete(id,WelcomeContract.Path.TECHNICAL);l.welcome.claim(id);l.welcome.chooseFocus(id,k<2?WorkshopLedger.Profession.RIPPERDOC:k==2?WorkshopLedger.Profession.MECHANIC:WorkshopLedger.Profession.TRADER);}
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);
        tag.putLong("ClinicStation",new net.minecraft.core.BlockPos(48,65,92).asLong());tag.getCompound("ClinicalPractice").putInt(med.toString(),3);tag.getCompound("Balances").putInt(patient.toString(),100);tag.getCompound("ClinicStock").putInt("arm_r1",1);l=WorkshopLedger.load(tag,reg);
        var bag=new SimpleContainer(9);bag.setItem(0,ResourceQuality.harvested(WorkshopContent.SCRAP.get(),4,1,1));bag.setItem(1,ResourceQuality.harvested(WorkshopContent.ELECTRONICS.get(),2,1,1));
        h.assertTrue(l.clinicalProductionCheck(med,"arm_r1",bag,9)==WorkshopLedger.Clinic.NO_FUNDS,"No hidden startup funding for recurrent clinic production");
        h.assertTrue(l.operate(patient,"arm_r1",null,0,100)==WorkshopLedger.Clinic.OK&&l.clinicFunds()==90&&l.clinicStock("arm_r1")==0,"Real patient sale finances replenishment");
        h.assertTrue(l.clinicalProductionCheck(novice,"arm_r1",bag,9)==WorkshopLedger.Clinic.PROFESSION_LOCKED&&l.clinicalProductionCheck(trader,"arm_r1",bag,9)==WorkshopLedger.Clinic.PROFESSION_LOCKED&&l.clinicalProductionCheck(med,"os_mil",bag,9)==WorkshopLedger.Clinic.PROFESSION_LOCKED,"No novice or faction implant bypass");
        var bad=new SimpleContainer(9);bad.setItem(0,MetroCrime.stolenStack(WorkshopContent.SCRAP.get(),2));bad.setItem(1,ResourceQuality.harvested(WorkshopContent.ELECTRONICS.get(),1,1,1));
        h.assertTrue(l.clinicalProductionCheck(med,"arm_r1",bad,9)==WorkshopLedger.Clinic.NO_MATERIALS&&l.clinicalPracticeCheck(novice,"arm_r1",bad,9)==WorkshopLedger.Clinic.NO_MATERIALS,"No stolen laundering through training or clinic stock");
        bad.setItem(0,ResourceQuality.harvested(WorkshopContent.SCRAP.get(),2,1,2));h.assertTrue(l.clinicalProductionCheck(med,"arm_r1",bad,9)==WorkshopLedger.Clinic.NO_MATERIALS,"Do not consume higher tier material at basic price");
        var rows=ClinicProductionRows.rows(l,med,bag,9,false,false);
        h.assertTrue(FixerDesk.resolve(rows,"cp_make_arm_r1","arm_r1:0:90")!=null&&FixerNet.View.decode(new FixerNet.View(true,0,rows,ClinicProductionRows.DESK).encode()).rows().equals(rows)&&StarterGuide.ordinary(l,med,bag,9).stream().anyMatch(o->o.title().equals("Fabricación clínica C01")),"Native funded work quote and guidance");
        h.assertTrue(ClinicProductionRows.rows(l,med,bag,9,true,true).stream().noneMatch(r->r.id().startsWith("cp_make_")&&r.enabled()),"Busy bench disables parallel manufacture");
        int cash=l.budget();h.assertTrue(l.completeClinicalProduction(med,"arm_r1",bag,9)==WorkshopLedger.Clinic.OK&&l.clinicFunds()==42&&l.credits(med)==48&&l.clinicStock("arm_r1")==1&&bag.getItem(0).getCount()==2&&bag.getItem(1).getCount()==1&&l.budget()==cash&&l.daily(med).ordinary()==1,"Materials and independent clinic treasury settle once");
        l=reload(h,l);h.assertTrue(l.clinicStock("arm_r1")==1&&l.clinicFunds()==42&&l.completeClinicalProduction(med,"arm_r1",bag,9)==WorkshopLedger.Clinic.NO_FUNDS&&bag.getItem(0).getCount()==2,"Persistent reserve protects clinic and no rejected consumption");
        tag=l.save(new CompoundTag(),reg);tag.putInt("ClinicFunds",100);tag.getCompound("ClinicStock").putInt("arm_r1",2);l=WorkshopLedger.load(tag,reg);
        h.assertTrue(l.completeClinicalProduction(med,"arm_r1",bag,9)==WorkshopLedger.Clinic.FULL&&l.completeClinicalProduction(med,"leg_r1",bag,9)==WorkshopLedger.Clinic.OK&&bag.isEmpty()&&l.clinicStock("leg_r1")==1,"Stock cap and alternate genuine demand");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroAdvancedClinicalRecipes(GameTestHelper h){
        var med=UUID.randomUUID();var l=fixture(h,med);
        l.welcome.start(med);l.welcome.complete(med,WelcomeContract.Path.TECHNICAL);l.welcome.claim(med);l.welcome.chooseFocus(med,WorkshopLedger.Profession.RIPPERDOC);
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);
        tag.putLong("ClinicStation",new net.minecraft.core.BlockPos(48,65,92).asLong());tag.putInt("ClinicFunds",500);tag.getCompound("ClinicalPractice").putInt(med.toString(),3);
        var progress=new CompoundTag();progress.putInt("XP",DistrictBalance.professionThreshold(4));progress.putLong("Day",DistrictBalance.day());tag.getCompound("RipperdocProgress").put(med.toString(),progress);l=WorkshopLedger.load(tag,reg);
        var bag=new SimpleContainer(9);bag.setItem(0,ResourceQuality.harvested(WorkshopContent.SCRAP.get(),2,1,1));bag.setItem(1,ResourceQuality.harvested(WorkshopContent.ELECTRONICS.get(),1,1,2));
        h.assertTrue(ClinicRecipe.ALL.size()==WorkshopLedger.CLINIC_PARTS.size()&&ClinicRecipe.ALL.stream().map(ClinicRecipe::part).collect(java.util.stream.Collectors.toSet()).equals(WorkshopLedger.CLINIC_PARTS),"Every existing implant stock has one recipe");
        for(var recipe:ClinicRecipe.ALL){int price=dev.cyberspace.cyberware.Cyberware.find(recipe.part()).orElseThrow().price();h.assertTrue(recipe.pay()<=price-price*30/100,"Replenishment cannot exceed net sale revenue at maximum clinical commission");}
        h.assertTrue(l.clinicalProductionCheck(med,"arm_r2",bag,9)==WorkshopLedger.Clinic.PROFESSION_LOCKED,"Rank without precision talent is insufficient");
        h.assertTrue(l.professionalTalents.unlock(l,med,ProfessionalTalents.Node.CLINIC_STUDY)&&l.professionalTalents.unlock(l,med,ProfessionalTalents.Node.CLINIC_FEE)&&l.professionalTalents.unlock(l,med,ProfessionalTalents.Node.CLINIC_PRECISION),"Actual talent progression");
        var lower=new SimpleContainer(9);lower.setItem(0,ResourceQuality.harvested(WorkshopContent.SCRAP.get(),2,1,1));lower.setItem(1,ResourceQuality.harvested(WorkshopContent.ELECTRONICS.get(),1,1,1));
        h.assertTrue(l.clinicalProductionCheck(med,"arm_r2",lower,9)==WorkshopLedger.Clinic.NO_MATERIALS&&l.completeClinicalProduction(med,"arm_r2",bag,9)==WorkshopLedger.Clinic.OK&&bag.isEmpty()&&l.credits(med)==70&&l.clinicFunds()==430,"Advanced fabrication needs exact T2 components");
        bag.setItem(0,ResourceQuality.harvested(WorkshopContent.SCRAP.get(),2,1,2));bag.setItem(1,ResourceQuality.harvested(WorkshopContent.ELECTRONICS.get(),1,1,3));
        h.assertTrue(l.clinicalProductionCheck(med,"os_mil",bag,9)==WorkshopLedger.Clinic.PROFESSION_LOCKED,"Faction design requires issuer authorization");
        for(int day=0;day<5;day++)l.affinity.award(med,FactionAffinity.Faction.MILITECH,12,day);
        h.assertTrue(l.affinity.join(med,FactionAffinity.Faction.MILITECH,4),"Faction membership fixture");
        tag=l.save(new CompoundTag(),reg);tag.putLong("ActiveTicks",4L*WorkshopLedger.DAY+6001);l=WorkshopLedger.load(tag,reg);
        h.assertTrue(l.clinicalProductionCheck(med,"os_mil",bag,9)==WorkshopLedger.Clinic.OK&&l.clinicalProductionCheck(med,"os_scrap",bag,9)==WorkshopLedger.Clinic.PROFESSION_LOCKED,"Issuer membership does not authorize rival design");
        h.assertTrue(l.completeClinicalProduction(med,"os_mil",bag,9)==WorkshopLedger.Clinic.OK&&bag.isEmpty()&&l.clinicStock("os_mil")==1&&l.clinicFunds()==294&&l.credits(med)==206,"Faction technology consumes T2 and T3 resources and actual funds");
        l=reload(h,l);h.assertTrue(l.clinicStock("arm_r2")==1&&l.clinicStock("os_mil")==1&&l.professionalTalents.has(med,ProfessionalTalents.Node.CLINIC_PRECISION),"Advanced stock, rank and talent persist");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroNeighborhoodWaterChain(GameTestHelper h){
        var a=UUID.randomUUID();var b=UUID.randomUUID();var buyer=UUID.randomUUID();
        var l=fixture(h,a,b,buyer);for(var id:new UUID[]{a,b,buyer}){l.welcome.start(id);l.welcome.complete(id,WelcomeContract.Path.LOGISTICS);l.welcome.claim(id);l.welcome.chooseFocus(id,id.equals(buyer)?WorkshopLedger.Profession.TRADER:WorkshopLedger.Profession.LOGISTICS);}
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);tag.putInt("HousingFunds",200);tag.getCompound("Agriculture").putInt("DrinkingStock",10);tag.getCompound("Balances").putInt(buyer.toString(),30);l=WorkshopLedger.load(tag,reg);
        var west=MetroNeighborhoodWater.Route.BRIDGE;var court=MetroNeighborhoodWater.Route.COURT;
        int budget=l.budget(),food=l.foodBudget(),rent=l.housingFunds();
        h.assertTrue(MetroNeighborhoodWater.reserve(l)==150&&l.neighborhoodWaterOffer(a,west)&&l.neighborhoodWaterOffer(a,court)&&!l.neighborhoodWaterOffer(buyer,west),"Real funded supply and role gate");
        var rows=MetroNeighborhoodRows.rows(l,a,new SimpleContainer(9),9,MetroNeighborhoodRows.DISPATCH);
        h.assertTrue(FixerDesk.resolve(rows,"nw_bridge","BRIDGE:0:false")!=null&&FixerNet.View.decode(new FixerNet.View(true,0,rows,MetroNeighborhoodRows.DISPATCH).encode()).rows().equals(rows),"Native dispatch quote");
        h.assertTrue(StarterGuide.ordinary(l,a,new SimpleContainer(9),9).stream().anyMatch(o->o.title().equals("Agua vecinal · Bajo Puente")),"Funded work appears in career guide");
        h.assertTrue(l.pickupNeighborhoodWater(a,west)&&l.agriculture.drinkingStock()==8&&l.foodBudget()==food+6&&l.housingFunds()==rent-28&&!l.canAcceptJob(a,false)&&!l.traumaFreightOffer(a),"Prepaid load preserves central reserve and excludes parallel work");
        h.assertTrue(!l.pickupNeighborhoodWater(a,court)&&!l.pickupNeighborhoodWater(b,west)&&!l.deliverNeighborhoodWater(a,court),"Exclusive owner and destination");
        l=reload(h,l);h.assertTrue(MetroNeighborhoodWater.objective(l,a).target().equals(west.terminal)&&l.returnNeighborhoodWater(a)&&l.pickupNeighborhoodWater(b,west)&&l.housingFunds()==rent-28&&l.agriculture.drinkingStock()==8,"Persisted consignment can be reassigned without duplicate cost");
        h.assertTrue(l.deliverNeighborhoodWater(b,west)&&!l.deliverNeighborhoodWater(b,west)&&l.credits(b)==22&&l.metroNeighborhoodWater.stock(west)==2,"Exactly one delivery and one salary");
        h.assertTrue(l.pickupNeighborhoodWater(a,court)&&l.agriculture.drinkingStock()==6&&l.housingFunds()==150&&l.deliverNeighborhoodWater(a,court)&&l.credits(a)==16,"Second route and exact protected central and rent funds");
        var bag=new SimpleContainer(9);
        h.assertTrue(l.buyNeighborhoodWater(buyer,bag,9,west)==WorkshopLedger.Trade.BOUGHT&&bag.getItem(0).is(WorkshopContent.FILTERED_WATER.get())&&l.credits(buyer)==22&&l.housingFunds()==158&&l.metroNeighborhoodWater.stock(west)==1,"Real local sale, not central stock");
        var w=l.metroNeighborhoodWater;w.beginDay(0);var elo=MetroNeighborhoodWater.Visit.ELOISA;var nerea=MetroNeighborhoodWater.Visit.NEREA;
        h.assertTrue(!w.observe(elo,7599)&&w.observe(elo,7600)&&!w.observe(elo,7601)&&w.stock(west)==0&&w.served(west)==1,"Observed resident receives a real bottle once");
        h.assertTrue(w.observe(nerea,10800)&&!w.observe(nerea,10801)&&w.shortage(west)==1&&w.shortage(court)==0&&w.residentStatus("TRIAGE_CIVIL",10801).contains("no quedaba agua")&&w.residentStatus("CIV_CLINIC",10801).contains("conseguí agua"),"No inferred shortage for an absent resident, dialogue reflects actual visit");
        l=reload(h,l);w=l.metroNeighborhoodWater;h.assertTrue(w.shortage(west)==1&&w.served(west)==1&&w.stock(court)==2,"Local inventory and observations persist");
        w.beginDay(1);h.assertTrue(w.previousShortage(west)==1&&w.previousServed(west)==1&&w.previousShortage(court)==0,"Observed daily history");
        h.assertTrue(!l.neighborhoodWaterOffer(a,west)&&l.budget()==budget&&l.foodBudget()==food+12,"Central reserve prevents unfunded replenishment; industrial money untouched");
        var state=new MetroNeighborhoodWater();state.beginDay(0);h.assertTrue(state.observe(elo,7600)&&state.shortage(west)==1&&state.prepare(west)&&state.pickup(west,a,7600)&&state.deliver(west,a,7601)&&state.observe(elo,7602)&&state.shortage(west)==0&&state.served(west)==1,"A late delivery can satisfy a waiting resident during the same visit");
        var expired=new MetroNeighborhoodWater();h.assertTrue(expired.prepare(west)&&expired.pickup(west,a,6000)&&expired.expire(6000+MetroNeighborhoodWater.CUSTODY)&&expired.pickup(west,b,6000+MetroNeighborhoodWater.CUSTODY),"Expired lot remains prepared and can be assigned again");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroFundedEmployeeMeals(GameTestHelper h){
        var cook=UUID.randomUUID();var l=fixture(h,cook);
        l.welcome.start(cook);l.welcome.complete(cook,WelcomeContract.Path.FOOD);l.welcome.claim(cook);l.welcome.chooseFocus(cook,WorkshopLedger.Profession.COOK);
        var reg=h.getLevel().registryAccess();var route=MetroMeals.Route.CALDERAS;var bag=new SimpleContainer(9);bag.setItem(0,new ItemStack(WorkshopContent.RAT_SKEWER.get()));
        h.assertTrue(l.sellRegionalSpecialty(cook,bag,9,0,route),"Cook is paid for real specialty shelf");
        l.metroMeals.beginDay(0);int food=l.foodBudget(),pay=l.credits(cook);
        var tag=l.save(new CompoundTag(),reg);tag.putLong("ActiveTicks",8000);tag.putInt("Budget",160);l=WorkshopLedger.load(tag,reg);
        var diner=MetroMeals.Break.TESS;
        h.assertTrue(!l.serveRegionalEmployee(diner)&&l.metroMeals.specialtyStock(route)==1&&l.foodBudget()==food&&l.budget()==160,"Employer cannot spend protected industrial funds");
        tag=l.save(new CompoundTag(),reg);tag.putInt("Budget",200);l=WorkshopLedger.load(tag,reg);
        h.assertTrue(l.serveRegionalEmployee(diner)&&!l.serveRegionalEmployee(diner)&&l.metroMeals.specialtyStock(route)==0&&l.foodBudget()==food+9&&l.budget()==191&&l.credits(cook)==pay,"Exactly one specialty consumed and reimbursed at purchase cost");
        h.assertTrue(l.metroMeals.restitute(route,1),"Fixture ordinary ration");
        tag=l.save(new CompoundTag(),reg);tag.putLong("ActiveTicks",10600);l=WorkshopLedger.load(tag,reg);
        h.assertTrue(l.serveRegionalEmployee(MetroMeals.Break.SIMON)&&l.metroMeals.stock(route)==0&&l.foodBudget()==food+9&&l.budget()==191,"Prepaid ordinary ration never charged twice");
        l=reload(h,l);h.assertTrue(l.metroMeals.served(route)==2,"Employee service history persists");
        h.succeed();
    }

    private static net.minecraft.world.phys.Vec3 socialPoint(net.minecraft.core.BlockPos p){return net.minecraft.world.phys.Vec3.atBottomCenterOf(p);}
    private static long socialWalk(MetroSocialRun m,UUID a,UUID b,long now,net.minecraft.world.phys.Vec3 fromA,net.minecraft.world.phys.Vec3 toA,net.minecraft.world.phys.Vec3 fromB,net.minecraft.world.phys.Vec3 toB){
        int steps=Math.max(1,(int)Math.ceil(Math.max(fromA.distanceTo(toA),fromB.distanceTo(toB))));
        for(int j=1;j<=steps;j++){
            double fraction=(double)j/steps;
            m.sample(++now,java.util.Map.of(a,fromA.lerp(toA,fraction),b,fromB.lerp(toB,fraction)));
        }
        return now;
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroSocialCircuit(GameTestHelper h){
        var a=UUID.randomUUID();var b=UUID.randomUUID();var c=UUID.randomUUID();var l=fixture(h,a,b,c);
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);tag.putLong("ActiveTicks",15000);l=WorkshopLedger.load(tag,reg);
        var m=l.metroSocialRun;m.beginDay(0);long now=15000;
        var start=socialPoint(MetroSocialRun.START);var west=socialPoint(MetroSocialRun.WEST);var market=socialPoint(MetroSocialRun.WEST_MARKET);var east=socialPoint(MetroSocialRun.EAST);var meet=socialPoint(MetroSocialRun.MEET);
        var present=java.util.Map.of(a,start,b,start,c,start);
        int cash=l.budget(),food=l.foodBudget(),housing=l.housingFunds(),balance=l.credits(a),jobs=l.daily(a).ordinary();
        var rows=MetroSocialService.rows(l,a,true);
        h.assertTrue(FixerNet.View.decode(new FixerNet.View(true,0,rows,MetroSocialService.DESK).encode()).rows().equals(rows)&&FixerDesk.resolve(rows,"sr_join","join:0")!=null,"Native recreational menu has distinct actions");
        h.assertTrue(!m.join(a,14999,present)&&!m.join(a,17501,present)&&!m.join(a,now,java.util.Map.of(a,west))&&m.join(a,now,present)&&!m.join(a,now,present)&&!m.active(a)&&m.waiting(a),"Opt-in and physical registration");
        h.assertTrue(m.join(b,now,present)&&m.active(a)&&m.active(b)&&m.partner(a).equals(b)&&m.partner(b).equals(a)&&m.teams()==1,"Two distinct participants form one team");
        h.assertTrue(MetroSocialRun.objective(l,a).target().equals(MetroSocialRun.WEST)&&MetroSocialRun.objective(l,b).target().equals(MetroSocialRun.EAST)&&MetroSocialRun.objective(l,c)==null,"Separate private route assignments");
        h.assertTrue(LinkMissionGuide.objectives(l,a).stream().anyMatch(o->o.id().startsWith(MetroSocialRun.PREFIX))&&l.welcome.focus(a)==null,"Leisure is independent of logistics specialization");
        now=socialWalk(m,a,b,now,start,west,start,start);
        h.assertTrue(m.completed()==0&&MetroSocialRun.objective(l,a).target().equals(MetroSocialRun.WEST_MARKET)&&MetroSocialRun.objective(l,b).target().equals(MetroSocialRun.EAST),"Bajo Puente alone does not complete western route");
        now=socialWalk(m,a,b,now,west,market,start,start);
        h.assertTrue(MetroSocialRun.objective(l,a).target().equals(MetroSocialRun.MEET),"Calderas completes west checkpoints");
        now=socialWalk(m,a,b,now,market,meet,start,meet);
        h.assertTrue(MetroSocialRun.objective(l,b).target().equals(MetroSocialRun.EAST)&&m.completed()==0,"Meeting before both checkpoints cannot bypass the circuit");
        now=socialWalk(m,a,b,now,meet,meet,meet,east);
        now=socialWalk(m,a,b,now,meet,meet,east,meet);
        h.assertTrue(MetroSocialRun.objective(l,a).target().equals(MetroSocialRun.START)&&MetroSocialRun.objective(l,b).target().equals(MetroSocialRun.START),"Both checks and simultaneous rendezvous unlock return");
        now=socialWalk(m,a,b,now,meet,start,meet,start);
        h.assertTrue(!m.active(a)&&!m.active(b)&&m.completed()==1&&m.best()>0&&m.best()<=now-15000,"One team result, measured in actual active ticks");
        h.assertTrue(l.budget()==cash&&l.foodBudget()==food&&l.housingFunds()==housing&&l.credits(a)==balance&&l.daily(a).ordinary()==jobs,"No currency, XP or ordinary quota settlement");
        h.assertTrue(m.join(a,now,present)&&m.join(b,now,present),"Repeat is recreational only");
        var restored=new MetroSocialRun();restored.load(m.save(),now);
        h.assertTrue(restored.completed()==1&&restored.best()==m.best()&&!restored.hasSessions(),"Only anonymous records survive restart, no active pair or pending reservation");
        restored.beginDay(1);h.assertTrue(restored.completed()==0&&restored.best()==0&&restored.status(WorkshopLedger.DAY+15000).contains("ayer 1 circuitos"),"Daily record rolls over");
        m.sample(now+1,java.util.Map.of(a,west,b,start));h.assertTrue(!m.active(a)&&m.completed()==1,"Teleport-like displacement invalidates the run");
        var absent=new MetroSocialRun();absent.beginDay(0);h.assertTrue(absent.join(a,15000,present)&&absent.join(b,15000,present),"New pair");
        absent.sample(15001,java.util.Map.of(a,start));h.assertTrue(!absent.hasSessions()&&absent.completed()==0,"Disconnect or invalid pedestrian cancels both");
        var waiting=new MetroSocialRun();waiting.beginDay(0);h.assertTrue(waiting.join(a,15000,present),"Pending partner");
        waiting.sample(16200,present);h.assertTrue(!waiting.hasSessions()&&waiting.completed()==0,"Unmatched registration expires");
        h.assertTrue(waiting.join(a,16200,present)&&waiting.join(b,16200,present)&&waiting.cancel(a,"cancel").size()==2&&!waiting.hasSessions(),"Voluntary withdrawal informs both players");
        var crowded=new MetroSocialRun();crowded.beginDay(0);var crowd=new java.util.LinkedHashMap<UUID,net.minecraft.world.phys.Vec3>();for(int j=0;j<18;j++)crowd.put(UUID.randomUUID(),start);
        var people=new java.util.ArrayList<>(crowd.keySet());for(int j=0;j<16;j++)h.assertTrue(crowded.join(people.get(j),15000,crowd),"Eight simultaneous independent pairs");
        h.assertTrue(crowded.teams()==8&&!crowded.join(people.get(16),15000,crowd)&&crowded.cancel(people.get(0),"cancel").size()==2&&crowded.join(people.get(16),15000,crowd)&&crowded.join(people.get(17),15000,crowd),"Bounded concurrency without locking other pairs");
        var apart=new MetroSocialRun();apart.beginDay(0);h.assertTrue(apart.join(a,15000,present)&&apart.join(b,15000,present),"Separation fixture");
        long t=socialWalk(apart,a,b,15000,start,west,start,east);t=socialWalk(apart,a,b,t,west,market,east,meet);t=socialWalk(apart,a,b,t,market,meet,meet,meet);
        var far=meet.add(25,0,0);t=socialWalk(apart,a,b,t,meet,far,meet,meet);
        h.assertTrue(apart.hasSessions(),"Short separation allows recovery");
        for(int j=0;j<MetroSocialRun.SEPARATION_GRACE;j++)apart.sample(++t,java.util.Map.of(a,far,b,meet));
        h.assertTrue(!apart.hasSessions()&&apart.completed()==0,"Sustained separation invalidates team return");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroPulseCooperation(GameTestHelper h){
        var a=UUID.randomUUID();var b=UUID.randomUUID();var c=UUID.randomUUID();var l=fixture(h,a,b,c);
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);tag.putLong("ActiveTicks",15000);l=WorkshopLedger.load(tag,reg);
        var g=l.metroPulseGame;g.beginDay(0);long now=15000;
        var west=MetroPulseGame.Side.WEST;var east=MetroPulseGame.Side.EAST;
        var wp=socialPoint(west.terminal.south());var ep=socialPoint(east.terminal.south());
        var positions=java.util.Map.of(a,wp,b,ep,c,wp);
        int balance=l.credits(a),budget=l.budget(),food=l.foodBudget(),quota=l.daily(a).ordinary();
        h.assertTrue(!g.join(a,west,14999,positions)&&!g.join(a,west,21701,positions)&&!g.join(a,east,now,positions),"Time and console range enforced");
        h.assertTrue(g.join(a,west,now,positions)&&!g.join(c,west,now,positions)&&!g.join(a,east,now,positions)&&!g.active(),"One occupant per console, cannot pair with oneself");
        h.assertTrue(g.join(b,east,now,positions)&&g.active()&&g.participants().size()==2&&!g.canJoin(c,west,now),"Two distinct accounts required");
        var senderRows=MetroPulseService.rows(l,a,west,true);var receiverRows=MetroPulseService.rows(l,b,east,true);
        h.assertTrue(FixerNet.View.decode(new FixerNet.View(true,0,senderRows,west.desk).encode()).rows().equals(senderRows)&&FixerNet.View.decode(new FixerNet.View(true,0,receiverRows,east.desk).encode()).rows().equals(receiverRows),"Both native console views are valid");
        h.assertTrue(g.clue(a)!=null&&g.clue(b)==null&&g.clue(c)==null&&senderRows.stream().anyMatch(r->r.id().equals("pg_clue"))&&receiverRows.stream().noneMatch(r->r.id().equals("pg_clue"))&&receiverRows.stream().anyMatch(r->r.id().equals("pg_decoder"))&&senderRows.stream().noneMatch(r->r.id().equals("pg_decoder"))&&receiverRows.stream().filter(r->r.id().equals("pg_cyan")||r.id().equals("pg_magenta")||r.id().equals("pg_amber")).count()==3,"Only sender gets secret; all three receiver choices indistinguishable");
        var clue=g.clue(a);var quote=g.quote();
        h.assertTrue(g.submit(a,west,clue,quote,now,positions)==MetroPulseGame.Result.REJECTED&&g.submit(c,west,clue,quote,now,positions)==MetroPulseGame.Result.REJECTED&&g.submit(b,west,clue,quote,now,positions)==MetroPulseGame.Result.REJECTED&&g.submit(b,east,clue,quote,now,java.util.Map.of(b,ep))==MetroPulseGame.Result.REJECTED,"Only receiver, correct console, both present");
        var wrong=java.util.Arrays.stream(MetroPulseGame.Signal.values()).filter(s->s!=clue).findFirst().orElseThrow();
        h.assertTrue(g.submit(b,east,wrong,quote,now,positions)==MetroPulseGame.Result.WRONG&&g.submit(b,east,wrong,quote,now,positions)==MetroPulseGame.Result.REJECTED&&FixerDesk.resolve(MetroPulseService.rows(l,b,east,true),"pg_"+wrong.name().toLowerCase(java.util.Locale.ROOT),quote)==null,"Wrong attempt changes quote; replay cannot count twice");
        l.metroSocialRun.beginDay(0);h.assertTrue(MetroSocialService.rows(l,a,true).stream().noneMatch(r->r.id().equals("sr_join")&&r.enabled()),"Cannot enter circuit while occupying signal console");
        for(int round=0;round<MetroPulseGame.ROUNDS;round++){
            var from=round%2==0?a:b;var to=round%2==0?b:a;var side=round%2==0?east:west;var signal=g.clue(from);
            h.assertTrue(signal!=null&&g.clue(to)==null&&g.receiver(to),"Alternating private signal each round");
            var answer=g.decoded(to,signal);h.assertTrue(answer!=null&&g.decoded(from,signal)==null&&(round<2?answer==signal:answer!=signal)&&!g.mapping(to).isEmpty()&&g.mapping(from).isEmpty(),"Receiver-only phase translation becomes nontrivial after two rounds");
            var result=g.submit(to,side,answer,g.quote(),++now,positions);
            h.assertTrue(result==(round==MetroPulseGame.ROUNDS-1?MetroPulseGame.Result.COMPLETE:MetroPulseGame.Result.CORRECT),"Complete exactly six alternating rounds");
        }
        h.assertTrue(g.completed()==1&&!g.hasSessions()&&l.credits(a)==balance&&l.budget()==budget&&l.foodBudget()==food&&l.daily(a).ordinary()==quota,"Anonymous success, no economic gain");
        h.assertTrue(g.join(a,west,now,positions)&&g.join(b,east,now,positions),"Another recreational session");
        var restored=new MetroPulseGame();restored.load(g.save(),now);
        h.assertTrue(!restored.hasSessions()&&restored.completed()==1,"Restart preserves only anonymous completed count");
        g.sample(now+1,java.util.Map.of(a,wp));h.assertTrue(!g.hasSessions(),"Leaving console interrupts both");
        h.assertTrue(g.join(a,west,now,positions)&&g.join(b,east,now,positions),"New session after interruption");
        for(int j=0;j<3;j++){
            var answer=g.clue(a);var bad=java.util.Arrays.stream(MetroPulseGame.Signal.values()).filter(s->s!=answer).findFirst().orElseThrow();
            h.assertTrue(g.submit(b,east,bad,g.quote(),now,positions)==(j==2?MetroPulseGame.Result.FAILED:MetroPulseGame.Result.WRONG),"Three errors terminate without success");
        }
        h.assertTrue(g.completed()==1&&!g.hasSessions(),"Failed game does not count");
        h.assertTrue(g.join(a,west,now,positions)&&g.join(b,east,now,positions),"Deadline fixture");
        g.sample(now+MetroPulseGame.LIMIT,positions);h.assertTrue(!g.hasSessions(),"Ninety-second timeout");
        restored.beginDay(1);h.assertTrue(restored.completed()==0&&restored.publicStatus(WorkshopLedger.DAY+15000).contains("ayer 1"),"Daily anonymous record rollover");
        h.succeed();
    }
}
