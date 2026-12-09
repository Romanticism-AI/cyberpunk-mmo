package dev.cyberspace.workshop;

import com.mojang.logging.LogUtils;
import dev.cyberspace.Cyberspace;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Cyberspace.ID)
@PrefixGameTestTemplate(false)
public final class WorkshopGameTests {
    /** Fixture only: set a rank at the current schema threshold without bypassing live XP rules. */
    private static WorkshopLedger rankFixture(GameTestHelper h,WorkshopLedger l,UUID id,String skill,int rank){
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);var progress=tag.getCompound(skill+"Progress");var row=new CompoundTag();row.putInt("XP",DistrictBalance.professionThreshold(rank));row.putLong("Day",DistrictBalance.day());progress.put(id.toString(),row);tag.put(skill+"Progress",progress);return WorkshopLedger.load(tag,reg);
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void workshopLoop(GameTestHelper h){
        var level=h.getLevel();var scrap=WorkshopContent.SCRAP_NODE.get();var el=WorkshopContent.ELECTRONICS_NODE.get();
        BlockPos a=h.absolutePos(new BlockPos(2,2,3)),b=h.absolutePos(new BlockPos(4,2,3)),c=h.absolutePos(new BlockPos(6,2,3));
        level.setBlockAndUpdate(a,scrap.defaultBlockState());level.setBlockAndUpdate(b,scrap.defaultBlockState());level.setBlockAndUpdate(c,el.defaultBlockState());
        UUID worker=UUID.randomUUID(),rival=UUID.randomUUID();
        var ledger=new WorkshopLedger();var inv=new SimpleContainer(36);var other=new SimpleContainer(36);
        h.assertTrue(ledger.accept(worker)==WorkshopLedger.Result.ACCEPTED,"Contract available because stock is below target");
        h.assertTrue(ledger.accept(rival)==WorkshopLedger.Result.BUSY,"One reservation only");
        h.assertTrue(ledger.deliver(rival,other,36)==WorkshopLedger.Result.NO_CONTRACT,"Non-owner cannot deliver");
        h.assertTrue(scrap.extract(level,a,inv,36)==RecoveryNodeBlock.Result.EXTRACTED,"First physical scrap node");
        h.assertTrue(level.getBlockState(a).getValue(RecoveryNodeBlock.DEPLETED),"Node visually depleted");
        h.assertTrue(scrap.extract(level,a,other,36)==RecoveryNodeBlock.Result.DEPLETED,"Contender cannot duplicate extraction");
        h.assertTrue(ledger.deliver(worker,inv,36)==WorkshopLedger.Result.INSUFFICIENT,"Partial delivery rejected");
        h.assertTrue(InventoryOps.count(inv,36,WorkshopContent.SCRAP.get())==2&&ledger.credits(worker)==0,"Failed delivery changes nothing");
        h.assertTrue(scrap.extract(level,b,inv,36)==RecoveryNodeBlock.Result.EXTRACTED,"Second scrap node");
        for(int i=0;i<36;i++)other.setItem(i,new ItemStack(Items.STONE,64));
        h.assertTrue(el.extract(level,c,other,36)==RecoveryNodeBlock.Result.FULL,"Full inventory rejects extraction");
        h.assertTrue(!level.getBlockState(c).getValue(RecoveryNodeBlock.DEPLETED),"Full inventory cannot waste node");
        h.assertTrue(el.extract(level,c,inv,36)==RecoveryNodeBlock.Result.EXTRACTED,"Electronics recovered");
        // Round-trip the accepted state through the same NBT codec before settlement.
        ledger=WorkshopLedger.load(ledger.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
        h.assertTrue(worker.equals(ledger.owner()),"Reservation survives saved-data round-trip");
        h.assertTrue(ledger.deliver(worker,inv,36)==WorkshopLedger.Result.DELIVERED,"Valid delivery settles");
        h.assertTrue(ledger.credits(worker)==70&&ledger.budget()==530&&ledger.scrap()==7&&ledger.electronics()==3,"Exact balance, budget and stock");
        h.assertTrue(InventoryOps.count(inv,36,WorkshopContent.SCRAP.get())==1&&InventoryOps.count(inv,36,WorkshopContent.ELECTRONICS.get())==0,"Exact items consumed");
        h.assertTrue(ledger.deliver(worker,inv,36)==WorkshopLedger.Result.NO_CONTRACT,"Repeated delivery cannot pay twice");
        h.assertTrue(ledger.accept(rival)==WorkshopLedger.Result.NO_DEMAND,"No artificial work while supplied");
        ledger=WorkshopLedger.load(ledger.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
        h.assertTrue(ledger.credits(worker)==70&&ledger.budget()==530&&ledger.owner()==null,"Settled state survives NBT round-trip");
        var cancellation=new WorkshopLedger();
        h.assertTrue(cancellation.accept(worker)==WorkshopLedger.Result.ACCEPTED&&cancellation.cancel(rival)==WorkshopLedger.Result.NO_CONTRACT&&cancellation.cancel(worker)==WorkshopLedger.Result.CANCELLED&&cancellation.accept(rival)==WorkshopLedger.Result.ACCEPTED,"Cancellation releases only owner's reservation");
        LogUtils.getLogger().info("CV_GT_PASS workshop_loop");h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=3700)
    public static void workshopRestock(GameTestHelper h){
        var level=h.getLevel();var scrap=WorkshopContent.SCRAP_NODE.get();var el=WorkshopContent.ELECTRONICS_NODE.get();
        BlockPos a=h.absolutePos(new BlockPos(2,2,3)),b=h.absolutePos(new BlockPos(4,2,3));
        level.setBlockAndUpdate(a,scrap.defaultBlockState());level.setBlockAndUpdate(b,el.defaultBlockState());
        var inv=new SimpleContainer(36);
        h.assertTrue(scrap.extract(level,a,inv,36)==RecoveryNodeBlock.Result.EXTRACTED&&el.extract(level,b,inv,36)==RecoveryNodeBlock.Result.EXTRACTED,"Extract both");
        h.runAfterDelay(1790,()->h.assertTrue(level.getBlockState(a).getValue(RecoveryNodeBlock.DEPLETED),"No premature scrap replenishment"));
        h.runAfterDelay(1810,()->{
            h.assertTrue(!level.getBlockState(a).getValue(RecoveryNodeBlock.DEPLETED),"Scrap replenished by real scheduled tick");
            h.assertTrue(level.getBlockState(b).getValue(RecoveryNodeBlock.DEPLETED),"Electronics still depleted");
        });
        h.runAfterDelay(3610,()->{
            h.assertTrue(!level.getBlockState(b).getValue(RecoveryNodeBlock.DEPLETED),"Electronics replenished by real scheduled tick");
            LogUtils.getLogger().info("CV_GT_PASS workshop_restock");h.succeed();
        });
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtCivilDeadlines(GameTestHelper h){
        var l=new WorkshopLedger();var a=UUID.randomUUID();var b=UUID.randomUUID();
        l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(l.publishOffer()&&l.accept(a)==WorkshopLedger.Result.ACCEPTED,"Physical offer reservation model");
        var key=l.supplyContractId();h.assertTrue(key!=null&&l.supplyRemaining()==WorkshopLedger.CONTRACT_LIMIT,"Visible owner deadline");
        var reg=h.getLevel().registryAccess();l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);
        h.assertTrue(key.equals(l.supplyContractId()),"Contract identity persists");
        l.advance(false,false);h.assertTrue(l.supplyRemaining()==WorkshopLedger.CONTRACT_LIMIT,"Inactive clock pauses");
        for(int i=0;i<WorkshopLedger.DAY;i++)l.advance(true,false);
        h.assertTrue(l.owner()==null&&l.supplyContractId()==null&&l.credits(a)==0&&l.civilOutcome(a).reason()==CivilOutcomes.Reason.EXPIRED,"Offline player cannot hold shared offer forever");
        h.assertTrue(l.civilOutcome(b)==null&&DistrictInboxService.notices(l,a).stream().anyMatch(n->n.channel()==LinkInboxData.Channel.CIVIL_RESULT),"Private actual outcome");
        h.assertTrue(l.publishOffer()&&l.accept(b)==WorkshopLedger.Result.ACCEPTED&&!key.equals(l.supplyContractId()),"New offer cannot reuse old active identity");
        h.assertTrue(l.cancel(b)==WorkshopLedger.Result.CANCELLED&&l.civilOutcome(b).kind()==CivilOutcomes.Kind.SUPPLY_WORKSHOP&&l.civilOutcome(b).notice().sender().equals("Taro"),"Ordinary cancellation names the actual workshop issuer");
        h.assertTrue(l.acceptMechanic(a,1)==WorkshopLedger.MechanicResult.OK&&l.cancelMechanic(a)==WorkshopLedger.MechanicResult.OK&&l.civilOutcome(a).kind()==CivilOutcomes.Kind.MECHANIC,"Professional cancellation captured");
        var outcome=l.civilOutcome(a);l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);
        h.assertTrue(outcome.equals(l.civilOutcome(a))&&l.credits(a)==0&&l.completedDistrictJobs(a)==0,"Persistent outcome does not award anything");
        LogUtils.getLogger().info("CV_GT_PASS district_civil_deadlines");h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtCustodyLifecycle(GameTestHelper h){
        var l=new WorkshopLedger();var a=UUID.randomUUID();var b=UUID.randomUUID();
        l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        var lot=UUID.randomUUID();int original=l.merchantScrap();
        h.assertTrue(l.reserveDelivery(lot,a,2)&&l.pickUpDelivery(lot,a,"merchant"),"Custody begins at actual pickup");
        h.assertTrue(l.deliveryRemaining(lot)==WorkshopLedger.CUSTODY_DEADLINE&&l.merchantScrap()==original-2&&l.transitMerchantScrap()==2,"Conservation and deadline");
        l.advance(false,false);
        var reg=h.getLevel().registryAccess();l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);
        h.assertTrue(l.deliveryRemaining(lot)==WorkshopLedger.CUSTODY_DEADLINE&&l.activeDelivery(a)!=null,"Custody persists");
        // Advance active time without simulating independent physical NPC transactions.
        for(int i=0;i<WorkshopLedger.CUSTODY_DEADLINE;i++)l.advance(true,false);
        h.assertTrue(l.activeDelivery(a)==null&&l.transitMerchantScrap()==0&&l.reservedDeliveryBudget()==0,"Abandoned custody releases shared capacity");
        h.assertTrue(l.deliveryOutcome(a).reason()==WorkshopLedger.DeliveryResolution.CUSTODY_EXPIRED&&l.credits(a)==0&&l.profession(a,WorkshopLedger.Profession.LOGISTICS).xp()==0,"No reward on expiry");
        h.assertTrue(!l.completeDelivery(lot,a,"workshop")&&!l.reserveDelivery(lot,b,1),"No replay");
        var view=DistrictInboxService.phoneView(l,new LinkPersonalData(),new LinkInboxData(),new LinkReplies(),a,0,0);
        h.assertTrue(view.messages().stream().anyMatch(row->row.id().equals("DELIVERY_RESULT"))&&DistrictInboxService.notices(l,b).stream().noneMatch(n->n.channel()==LinkInboxData.Channel.DELIVERY_RESULT),"Private confirmed result");
        var archive=new WorkshopLedger();archive.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)archive.advance(true,false);
        var oldest=UUID.randomUUID();h.assertTrue(archive.reserveDelivery(oldest,a,1)&&archive.cancelDeliveryReservation(oldest,a),"First terminal lot");
        for(int i=0;i<WorkshopLedger.DELIVERY_ARCHIVE_LIMIT;i++){var id=UUID.randomUUID();h.assertTrue(archive.reserveDelivery(id,a,1)&&archive.cancelDeliveryReservation(id,a),"Retire terminal lot");}
        h.assertTrue(archive.deliveryReservation(oldest)==null&&!archive.reserveDelivery(oldest,b,1),"Compact archive preserves identity");
        archive=WorkshopLedger.load(archive.save(new CompoundTag(),reg),reg);
        h.assertTrue(!archive.reserveDelivery(oldest,b,1)&&archive.reservedDeliveryBudget()==0,"Tombstones persist");
        LogUtils.getLogger().info("CV_GT_PASS district_custody_lifecycle");h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtSewerEcology(GameTestHelper h){
        var l=new WorkshopLedger();l.bindMap();l.enableSewer();l.enableBioFood();
        var e=l.sewerEcology;var a=UUID.randomUUID();var b=UUID.randomUUID();var c=UUID.randomUUID();var d=UUID.randomUUID();
        h.assertTrue(e.organic()==2&&e.count()==0&&e.register(a,0)&&!e.register(b,0)&&e.organic()==0,"Finite initial colony");
        for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(e.organic()==0&&!e.canBreed(),"Time alone creates no organic stock");
        for(int i=0;i<6;i++)l.serveNeighborhood();
        h.assertTrue(l.prepareFood()&&e.organic()==7,"Actual cooking creates organic offcuts");
        h.assertTrue(e.canBreed(),"Meals and preparation generate actual organic waste");
        h.assertTrue(e.remove(a)&&!e.remove(a),"Canonical death settles once");
        e.waste(12);
        h.assertTrue(e.register(b,l.activeTicks())&&e.register(c,l.activeTicks())&&e.register(d,l.activeTicks())&&!e.register(a,l.activeTicks()),"Bounded colony regardless of waste");
        var inv=new SimpleContainer(2);inv.setItem(0,new ItemStack(WorkshopContent.SEWER_MEAT.get(),1));int budget=l.foodBudget(),protein=l.protein(),substrate=l.ingredients();
        h.assertTrue(l.sellSewerMeat(a,inv,2)==WorkshopLedger.Trade.SOLD&&e.raw()==1&&inv.isEmpty()&&l.credits(a)==6&&l.foodBudget()==budget-6&&l.profession(a,WorkshopLedger.Profession.COOK).xp()==0,"Real meat delivery and settlement");
        h.assertTrue(l.sellSewerMeat(a,inv,2)==WorkshopLedger.Trade.NO_STOCK&&e.raw()==1,"No duplicate payment");
        h.assertTrue(l.processSewerMeat()&&e.raw()==0&&l.protein()==protein+1&&l.ingredients()==substrate&&!l.processSewerMeat(),"Staff conversion uses finite raw meat and sanitation budget");
        var reg=h.getLevel().registryAccess();l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);
        h.assertTrue(l.sewerEcology.count()==3&&l.sewerEcology.owns(b)&&l.sewerEcology.organic()==6&&l.sewerEcology.raw()==0,"Persistent bounded population and inventories");
        var rat=Cyberspace.SEWER_RAT.get().create(h.getLevel());
        h.assertTrue(rat!=null&&rat.getMaxHealth()==5,"Registered native rat entity");
        if(rat!=null)rat.discard();
        var artisan=new WorkshopLedger();artisan.bindMap();artisan.enableSewer();artisan.enableBioFood();
        for(int i=0;i<WorkshopLedger.PHASE;i++)artisan.advance(true,false);
        var parts=new SimpleContainer(4);parts.setItem(0,new ItemStack(WorkshopContent.RAT_CARCASS.get(),2));
        h.assertTrue(!artisan.butcherPlayer(a,parts,4),"A carcass without a knife cannot be butchered");
        var personalKitchen=new WorkshopLedger();personalKitchen.bindMap();personalKitchen.enableSewer();personalKitchen.enableBioFood();for(int tick=0;tick<WorkshopLedger.PHASE;tick++)personalKitchen.advance(true,false);
        var crowded=new SimpleContainer(3);
        crowded.setItem(0,new ItemStack(WorkshopContent.RAT_CARCASS.get(),2));
        crowded.setItem(1,new ItemStack(WorkshopContent.BUTCHER_KNIFE.get()));
        crowded.setItem(2,new ItemStack(Items.STONE,64));
        h.assertTrue(!personalKitchen.canPersonalFood(a,crowded,3,WorkshopLedger.PersonalFood.RAT_BUTCHER)
            &&!personalKitchen.butcherPlayer(a,crowded,3)&&crowded.getItem(0).getCount()==2
            &&personalKitchen.profession(a,WorkshopLedger.Profession.COOK).xp()==0,"A full bag cannot consume a body or grant XP without output capacity");
        crowded.setItem(0,new ItemStack(WorkshopContent.RAT_CARCASS.get(),1));
        h.assertTrue(personalKitchen.canPersonalFood(a,crowded,3,WorkshopLedger.PersonalFood.RAT_BUTCHER)
            &&personalKitchen.butcherPlayer(a,crowded,3)&&crowded.getItem(0).is(WorkshopContent.SEWER_MEAT.get()),"Recipe may reuse the exact input slot it frees");
        var cleanRaw=new SimpleContainer(4);
        cleanRaw.setItem(0,ResourceQuality.harvested(WorkshopContent.RAT_CARCASS.get(),1,ResourceQuality.SELECT,1));
        cleanRaw.setItem(1,new ItemStack(WorkshopContent.BUTCHER_KNIFE.get()));
        h.assertTrue(personalKitchen.butcherPlayer(a,cleanRaw,4)&&ResourceQuality.harvested(cleanRaw.getItem(0))&&ResourceQuality.grade(cleanRaw.getItem(0))==ResourceQuality.SELECT,"Genuine recovered meat retains grade and provenance");
        cleanRaw.setItem(0,ResourceQuality.retail(WorkshopContent.RAT_CARCASS.get(),1,ResourceQuality.SELECT,1));
        h.assertTrue(personalKitchen.butcherPlayer(a,cleanRaw,4)&&!ResourceQuality.harvested(cleanRaw.getItem(0))&&ResourceQuality.grade(cleanRaw.getItem(0))==ResourceQuality.SELECT,"Resold carcass cannot turn into original harvested merchandise");
        cleanRaw.setItem(0,ResourceQuality.harvested(WorkshopContent.SEWER_MEAT.get(),1,ResourceQuality.CONTAMINATED,1));
        cleanRaw.setItem(2,new ItemStack(Items.STICK));
        int beforeCookXp=personalKitchen.profession(a,WorkshopLedger.Profession.COOK).xp();
        h.assertTrue(!personalKitchen.canPersonalFood(a,cleanRaw,4,WorkshopLedger.PersonalFood.RAT_SKEWER)
            &&!personalKitchen.skewerPlayer(a,cleanRaw,4)&&cleanRaw.getItem(0).getCount()==1&&cleanRaw.getItem(2).getCount()==1
            &&personalKitchen.profession(a,WorkshopLedger.Profession.COOK).xp()==beforeCookXp,"Contaminated meat cannot become personal cooked food");
        var crowdedKnife=new SimpleContainer(2);
        crowdedKnife.setItem(0,new ItemStack(WorkshopContent.SCRAP.get(),2));
        crowdedKnife.setItem(1,new ItemStack(Items.STICK,2));
        h.assertTrue(!personalKitchen.canPersonalFood(a,crowdedKnife,2,WorkshopLedger.PersonalFood.KNIFE)
            &&!personalKitchen.knifePlayer(a,crowdedKnife,2)&&crowdedKnife.getItem(0).getCount()==2&&crowdedKnife.getItem(1).getCount()==2,"Knife output requires a complete exchange plan");

        artisan.awardProfession(a,WorkshopLedger.Profession.COOK,30);
        h.assertTrue(!artisan.butcherPlayer(a,parts,4),"Knife required");
        parts.setItem(1,new ItemStack(WorkshopContent.BUTCHER_KNIFE.get()));parts.setItem(2,new ItemStack(Items.STICK));
        h.assertTrue(artisan.butcherPlayer(a,parts,4)&&artisan.skewerPlayer(a,parts,4)&&InventoryOps.count(parts,4,WorkshopContent.RAT_SKEWER.get())==1,"Physical carcass, knife, skewer recipe");
        h.assertTrue(artisan.sellSewerSupply(a,parts,4,true)==WorkshopLedger.Trade.SOLD&&artisan.sewerEcology.carcasses()==1,"NPC buys body");
        int proteinBefore=artisan.protein();
        h.assertTrue(artisan.processSewerMeat()&&artisan.sewerEcology.raw()==1&&artisan.protein()==proteinBefore,"Separate NPC butchery");
        h.assertTrue(artisan.processSewerMeat()&&artisan.sewerEcology.raw()==0&&artisan.protein()==proteinBefore+1,"Then NPC protein processing");
        var quoteLedger=new WorkshopLedger();quoteLedger.bindMap();quoteLedger.enableSewer();quoteLedger.enableBioFood();
        for(int i=0;i<WorkshopLedger.PHASE;i++)quoteLedger.advance(true,false);
        var quoteBag=new SimpleContainer(4);
        for(boolean carcass:new boolean[]{true,false}){
            var item=carcass?WorkshopContent.RAT_CARCASS.get():WorkshopContent.SEWER_MEAT.get();
            String action=carcass?"rat_carcass_sell":"sewer_meat_sell";
            quoteBag.setItem(0,ResourceQuality.harvested(item,1,ResourceQuality.STANDARD,1));
            var original=LocalServiceRows.rows(quoteLedger,a,WorkerNpc.Role.IVO,quoteBag,4,true,false).stream().filter(row->row.id().equals(action)).findFirst().orElseThrow();
            quoteBag.setItem(0,ResourceQuality.harvested(item,1,ResourceQuality.PREMIUM,1));
            var revisedRows=LocalServiceRows.rows(quoteLedger,a,WorkerNpc.Role.IVO,quoteBag,4,true,false);
            var revised=revisedRows.stream().filter(row->row.id().equals(action)).findFirst().orElseThrow();
            int pay=quoteLedger.sewerSupplyPay(a,quoteBag,4,carcass,1),balance=quoteLedger.credits(a);
            h.assertTrue(original.enabled()&&revised.enabled()&&!original.key().equals(revised.key())&&revised.detail().startsWith(pay+" cr")
                &&FixerDesk.resolve(revisedRows,action,original.key())==null,"Changed resource grade rejects stale commercial quote");
            h.assertTrue(quoteLedger.sellSewerSupply(a,quoteBag,4,carcass)==WorkshopLedger.Trade.SOLD&&quoteLedger.credits(a)==balance+pay,"Displayed price matches actual settlement");
        }
        var supply=new WorkshopLedger();supply.bindMap();supply.enableSewer();supply.enableBioFood();
        for(int i=0;i<WorkshopLedger.PHASE;i++)supply.advance(true,false);
        var stock=new SimpleContainer(2);stock.setItem(0,new ItemStack(WorkshopContent.SEWER_MEAT.get(),2));
        int initialFunds=supply.foodBudget();
        h.assertTrue(supply.acceptHunt(a,stock,2)==WorkshopLedger.HuntResult.OK&&supply.foodBudget()==initialFunds-HuntOrder.PAY,"Demand backed by budget");
        var order=supply.huntOrder();
        h.assertTrue(supply.deliverHunt(order.id(),b,stock,2)==WorkshopLedger.HuntResult.NOT_OWNER&&LinkMissionGuide.objectives(supply,b).stream().noneMatch(o->o.id().equals("hunt")),"Private ownership and guidance");
        h.assertTrue(DistrictInboxService.reachableNotices(supply,new LinkPersonalData(),a).stream().anyMatch(n->n.channel()==LinkInboxData.Channel.HUNT_ACTIVE&&n.sender().equals("Ivo"))
            &&DistrictInboxService.notices(supply,b).stream().noneMatch(n->n.channel()==LinkInboxData.Channel.HUNT_ACTIVE),"Owner receives active hunt notice without exposing other player contract");
        supply=WorkshopLedger.load(supply.save(new CompoundTag(),reg),reg);
        h.assertTrue(supply.huntOrder().equals(order)&&supply.foodBudget()==initialFunds-HuntOrder.PAY&&LinkMissionGuide.objectives(supply,a).stream().anyMatch(o->o.id().equals("hunt")),"Reservation and objective survive save");
        var routeLedger=supply;
        var huntRoute=LinkMissionGuide.objectives(routeLedger,a,stock,2).stream().filter(o->o.id().equals("hunt")).findFirst().orElseThrow();
        h.assertTrue(huntRoute.target().equals(WorkerCycle.Layout.district().food())&&huntRoute.action().contains("Entrega"),"Two carried provisions route to Ivo");
        stock.setItem(0,new ItemStack(WorkshopContent.SEWER_MEAT.get(),1));
        huntRoute=LinkMissionGuide.objectives(routeLedger,a,stock,2).stream().filter(o->o.id().equals("hunt")).findFirst().orElseThrow();
        h.assertTrue(huntRoute.target().equals(SewerZone.APPROACH)&&huntRoute.action().contains("1/2"),"Incomplete or lost provisions route back to U01");
        stock.setItem(1,new ItemStack(WorkshopContent.RAT_CARCASS.get()));
        var livePhone=DistrictInboxService.phoneView(routeLedger,new LinkPersonalData(),new LinkInboxData(),new LinkReplies(),a,0,0,"hunt",stock,2);
        h.assertTrue(livePhone.jobs().stream().anyMatch(row->row.id().equals("hunt")&&row.choice().equals("TRACKED")&&row.body().contains("Entrega"))
            &&LinkMissionGuide.objectives(routeLedger,b,stock,2).stream().noneMatch(o->o.id().equals("hunt")),"Phone stage is inventory-aware and owner-only");
        stock.setItem(0,new ItemStack(WorkshopContent.SEWER_MEAT.get(),2));stock.setItem(1,ItemStack.EMPTY);
        var ordinaryNotice=new LinkInboxData.Notice(LinkInboxData.Channel.FIXER_OFFER,"day","Taro","Suministros");
        var priorityNotice=new LinkInboxData.Notice(LinkInboxData.Channel.FIXER_OFFER,"day","Mara","Emergencia");
        h.assertTrue(LinkReplies.issuer(ordinaryNotice).equals(WorkerCycle.Layout.district().mechanic())
            &&LinkReplies.issuer(priorityNotice).equals(WorkerCycle.Layout.district().fixer())
            &&LinkReplies.issuer(LinkInboxData.Channel.DELIVERY_OFFER).equals(WorkerCycle.Layout.district().mechanic()),"Replies route to actual issuer");

        h.assertTrue(supply.deliverHunt(order.id(),a,stock,2)==WorkshopLedger.HuntResult.OK&&stock.isEmpty()&&supply.sewerEcology.raw()==2&&supply.credits(a)==HuntOrder.PAY&&supply.profession(a,WorkshopLedger.Profession.COOK).xp()==0,"Atomic settlement of the whole order");
        h.assertTrue(supply.deliverHunt(order.id(),a,stock,2)==WorkshopLedger.HuntResult.STALE&&!supply.huntOffer(a,stock,2),"No replay or repeat order on same day");
        var cancelled=new WorkshopLedger();cancelled.bindMap();cancelled.enableSewer();cancelled.enableBioFood();
        for(int i=0;i<WorkshopLedger.PHASE;i++)cancelled.advance(true,false);
        cancelled.awardProfession(a,WorkshopLedger.Profession.COOK,30);stock.setItem(0,new ItemStack(WorkshopContent.SEWER_MEAT.get(),2));
        int cancelFunds=cancelled.foodBudget();
        h.assertTrue(cancelled.acceptHunt(a,stock,2)==WorkshopLedger.HuntResult.OK&&cancelled.cancelHunt(b)==WorkshopLedger.HuntResult.NOT_OWNER&&cancelled.cancelHunt(a)==WorkshopLedger.HuntResult.OK&&cancelled.foodBudget()==cancelFunds&&cancelled.credits(a)==0,"Cancellation refunds budget only");
        var farm=new WorkshopLedger();farm.bindMap();farm.enableSewer();farm.enableBioFood();farm.enableAgriculture();
        var ag=farm.agriculture;var bag=new SimpleContainer(8);
        bag.setItem(0,new ItemStack(Items.GLASS_BOTTLE));bag.setItem(2,new ItemStack(Items.WHEAT_SEEDS));
        h.assertTrue(ag.draw(farm,bag,8)==DistrictAgriculture.Result.OK&&ag.waterLeft(0)==31&&ag.filter(farm,a,bag,8)==DistrictAgriculture.Result.NO_FUNDS,"Water draw and no free purification");
        for(int i=0;i<WorkshopLedger.PHASE;i++)farm.advance(true,false);
        bag.setItem(1,new ItemStack(WorkshopContent.BIOPROTEIN.get(),4));
        h.assertTrue(farm.sellProtein(a,bag,8,4)==WorkshopLedger.Trade.SOLD&&ag.filter(farm,a,bag,8)==DistrictAgriculture.Result.OK&&farm.credits(a)==4&&ag.utilityFunds()==4,"Paid purification conserves credits");
        h.assertTrue(ag.plant(farm,a,2,bag,8)==DistrictAgriculture.Result.LOCKED&&ag.plant(farm,a,0,bag,8)==DistrictAgriculture.Result.OK&&ag.plant(farm,b,0,bag,8)==DistrictAgriculture.Result.BUSY,"Public plot and professional gate");
        h.assertTrue(ag.harvest(farm,b,0,bag,8)==DistrictAgriculture.Result.EARLY,"No early harvest");
        for(int i=0;i<6000;i++)farm.advance(true,false);
        farm=WorkshopLedger.load(farm.save(new CompoundTag(),reg),reg);ag=farm.agriculture;
        h.assertTrue(ag.raid(farm,0)&&!ag.raid(farm,0)&&ag.plot(0).yield()==2,"One real pest loss per exposed crop");
        h.assertTrue(ag.harvest(farm,b,0,bag,8)==DistrictAgriculture.Result.OK&&ag.harvest(farm,a,0,bag,8)==DistrictAgriculture.Result.EMPTY,"Public theft possible, no double harvest");
        h.assertTrue(ag.mill(farm,bag,8,false)==DistrictAgriculture.Result.OK&&InventoryOps.count(bag,8,WorkshopContent.FLOUR.get())==1,"Actual milling inputs");
        h.assertTrue(farm.agricultureTrade(a,bag,8,false)==WorkshopLedger.Trade.SOLD&&ag.flour()==1,"Flour enters kitchen stock");
        h.assertTrue(!farm.alchemistTrained(a)&&ag.practices(a)==1&&!farm.chemicalTrained(a),"Practical filtration persists without faction training");
        bag.setItem(0,new ItemStack(WorkshopContent.FILTERED_WATER.get(),2));bag.setItem(1,new ItemStack(WorkshopContent.RAT_DUNG.get()));bag.setItem(2,new ItemStack(Items.WHEAT_SEEDS));
        h.assertTrue(ag.serum(farm,b,bag,8)==DistrictAgriculture.Result.LOCKED&&ag.serum(farm,a,bag,8)==DistrictAgriculture.Result.OK&&farm.alchemistTrained(a)&&!farm.chemicalTrained(a),"Neutral serum accreditation does not unlock Q01 contracts");
        farm=rankFixture(h,farm,a,"Chemist",2);ag=farm.agriculture;
        h.assertTrue(farm.professionalTalents.unlock(farm,a,ProfessionalTalents.Node.CHEMIST_SPEED),"Agricultural alchemist earns real professional talents");
        h.assertTrue(ag.plant(farm,a,2,bag,8)==DistrictAgriculture.Result.OK&&ag.plot(2).ready()-farm.activeTicks()<9600&&!ag.raid(farm,2),"Protected enhanced growth");
        long remaining=ag.plot(2).ready()-farm.activeTicks();
        for(int i=0;i<remaining;i++)farm.advance(true,false);
        farm=WorkshopLedger.load(farm.save(new CompoundTag(),reg),reg);ag=farm.agriculture;
        h.assertTrue(farm.alchemistTrained(a)&&ag.harvest(farm,b,2,bag,8)==DistrictAgriculture.Result.LOCKED&&ag.harvest(farm,a,2,bag,8)==DistrictAgriculture.Result.OK&&InventoryOps.count(bag,8,Items.WHEAT)==5,"Protected owner harvest and neutral credential survive reload");
        var trader=new WorkshopLedger();trader.bindMap();trader.enableSewer();trader.enableBioFood();trader.enableAgriculture();
        for(int i=0;i<WorkshopLedger.PHASE;i++)trader.advance(true,false);
        var goods=new SimpleContainer(6);goods.setItem(0,new ItemStack(WorkshopContent.RAT_CARCASS.get(),3));goods.setItem(1,new ItemStack(WorkshopContent.FLOUR.get(),4));
        h.assertTrue(trader.sellSewerSupply(a,goods,6,true,3)==WorkshopLedger.Trade.INVALID,"No bulk privilege before training");
        h.assertTrue(trader.sellSewerSupply(a,goods,6,true)==WorkshopLedger.Trade.SOLD&&trader.profession(a,WorkshopLedger.Profession.TRADER).xp()==1&&trader.profession(b,WorkshopLedger.Profession.TRADER).xp()==0,"Original supply earns private trade XP");
        trader=rankFixture(h,trader,a,"Trader",4);
        h.assertTrue(trader.professionalTalents.unlock(trader,a,ProfessionalTalents.Node.TRADER_STUDY)&&trader.professionalTalents.unlock(trader,a,ProfessionalTalents.Node.TRADER_MARGIN)&&trader.professionalTalents.unlock(trader,a,ProfessionalTalents.Node.TRADER_BULK),"Three rank-earned trade nodes");
        int coins=trader.credits(a),xp=trader.profession(a,WorkshopLedger.Profession.TRADER).xp();
        for(int i=0;i<WorkshopLedger.DAY;i++)trader.advance(true,false);
        h.assertTrue(trader.sellFlour(a,goods,6,3)==WorkshopLedger.Trade.SOLD&&trader.credits(a)==coins+13&&trader.profession(a,WorkshopLedger.Profession.TRADER).xp()==xp+DistrictBalance.adjusted(6,3,1)&&trader.agriculture.flour()==3,"Real paid bulk settlement and expertise");
        h.assertTrue(trader.sellFlour(a,goods,6,3)==WorkshopLedger.Trade.NO_STOCK&&trader.credits(a)==coins+13,"No partial sale or replay");
        trader=WorkshopLedger.load(trader.save(new CompoundTag(),reg),reg);
        h.assertTrue(trader.professionalTalents.traderBulk(a)&&trader.claimUniform(a,WorkshopLedger.Profession.TRADER,goods,6)==WorkshopLedger.UniformResult.OK&&trader.claimUniform(a,WorkshopLedger.Profession.TRADER,goods,6)==WorkshopLedger.UniformResult.CLAIMED,"Commercial progression and one-time outfit");
        var thirst=new WorkshopLedger();thirst.bindMap();thirst.enableSewer();thirst.enableBioFood();thirst.enableAgriculture();
        for(int i=0;i<45;i++)thirst.hydration.tick(a,false);
        for(int i=0;i<15;i++)thirst.hydration.tick(b,true);
        h.assertTrue(thirst.hydration.water(a)==19&&thirst.hydration.water(b)==19,"Sprinting increases depletion; private state");
        for(int i=0;i<13*45;i++)thirst.hydration.tick(a,false);
        for(int i=0;i<WorkshopLedger.PHASE;i++)thirst.advance(true,false);
        // Quotes for multi-item bundles must use the same complete exchange as settlement.
        var limited=new SimpleContainer(9);
        for(int i=0;i<8;i++)limited.setItem(i,new ItemStack(Items.STONE,64));
        int aidStock=thirst.agriculture.drinkingStock(),aidMeals=thirst.rations();
        h.assertTrue(thirst.drinkingCheck(a,limited,9,true)==WorkshopLedger.Trade.FULL
            &&thirst.drinkingTrade(a,limited,9,true)==WorkshopLedger.Trade.FULL
            &&thirst.hydration.canRelief(a,thirst.activeTicks()/WorkshopLedger.DAY)
            &&thirst.agriculture.drinkingStock()==aidStock&&thirst.rations()==aidMeals,"One empty slot is not enough for a two-item aid pack");
        var farmQuote=thirst.save(new CompoundTag(),reg);farmQuote.getCompound("Balances").putInt(b.toString(),10);
        var fundedFarm=WorkshopLedger.load(farmQuote,reg);
        int farmStock=fundedFarm.agriculture.supplies(),farmCash=fundedFarm.foodBudget();
        h.assertTrue(fundedFarm.agricultureCheck(b,limited,9,true)==WorkshopLedger.Trade.FULL
            &&fundedFarm.agricultureTrade(b,limited,9,true)==WorkshopLedger.Trade.FULL
            &&fundedFarm.agricultureCheck(b,limited,9,true,true)==WorkshopLedger.Trade.FULL
            &&fundedFarm.credits(b)==10&&fundedFarm.agriculture.supplies()==farmStock&&fundedFarm.foodBudget()==farmCash,
            "Insufficient space rejects both farm packs without taking money or stock");
        limited.setItem(7,ItemStack.EMPTY);
        h.assertTrue(fundedFarm.agricultureCheck(b,limited,9,true,true)==WorkshopLedger.Trade.BOUGHT
            &&fundedFarm.agricultureTrade(b,limited,9,true,true)==WorkshopLedger.Trade.BOUGHT
            &&fundedFarm.credits(b)==9&&fundedFarm.agriculture.supplies()==farmStock-1
            &&InventoryOps.count(limited,9,Items.WHEAT_SEEDS)==1&&InventoryOps.count(limited,9,Items.BEETROOT_SEEDS)==1,
            "Exactly two free slots permit the smaller refill pack");
        int stockBefore=thirst.agriculture.drinkingStock();
        int mealsBefore=thirst.rations();
        h.assertTrue(thirst.drinkingTrade(a,goods,6,true)==WorkshopLedger.Trade.BOUGHT&&thirst.hydration.water(a)==6&&thirst.agriculture.drinkingStock()==stockBefore-1&&thirst.rations()==mealsBefore-1&&InventoryOps.count(goods,6,WorkshopContent.FILTERED_WATER.get())==1&&InventoryOps.count(goods,6,WorkshopContent.AID_RATION.get())==1,"Relief is physical daily food and water");
        h.assertTrue(thirst.drinkingTrade(a,goods,6,true)==WorkshopLedger.Trade.INVALID&&thirst.drinkingTrade(b,goods,6,false)==WorkshopLedger.Trade.NO_FUNDS,"No replay or unbacked water purchase");
        h.assertTrue(thirst.sellRation(a,goods,6)==WorkshopLedger.Trade.NO_STOCK,"Aid ration is not a retail product");
        thirst=WorkshopLedger.load(thirst.save(new CompoundTag(),reg),reg);
        h.assertTrue(thirst.hydration.water(a)==6&&thirst.hydration.water(b)==19&&thirst.hydration.drink(a,8)&&thirst.hydration.drink(a,8)&&!thirst.hydration.drink(a,8),"Hydration persists and cannot drink above cap");
        thirst.hydration.dirtyDrink(b,true);h.assertTrue(thirst.hydration.water(b)==18,"Dirty water illness can worsen hydration");thirst.hydration.dirtyDrink(b,false);h.assertTrue(thirst.hydration.water(b)==20,"Dirty water restores less, capped");
        // Drinking consumes the selected bottle, even with an earlier stack of the same item.
        var drinks=new SimpleContainer(3);
        drinks.setItem(0,new ItemStack(WorkshopContent.FILTERED_WATER.get(),4));
        drinks.setItem(1,new ItemStack(Items.STONE,64));
        drinks.setItem(2,new ItemStack(WorkshopContent.FILTERED_WATER.get()));
        var consumed=InventoryOps.planConsumeSlot(drinks,3,2,drinks.getItem(2),new ItemStack(Items.GLASS_BOTTLE));
        h.assertTrue(consumed!=null&&drinks.getItem(0).getCount()==4&&drinks.getItem(2).is(WorkshopContent.FILTERED_WATER.get()),"Consumption preview does not mutate");
        InventoryOps.apply(drinks,consumed);
        h.assertTrue(drinks.getItem(0).getCount()==4&&drinks.getItem(2).is(Items.GLASS_BOTTLE),"Selected single bottle frees its own slot");
        drinks.setItem(2,new ItemStack(WorkshopContent.FILTERED_WATER.get(),2));
        h.assertTrue(InventoryOps.planConsumeSlot(drinks,3,2,drinks.getItem(2),new ItemStack(Items.GLASS_BOTTLE))==null
            &&InventoryOps.planConsumeSlot(drinks,3,2,new ItemStack(WorkshopContent.RAW_WATER.get(),2),new ItemStack(Items.GLASS_BOTTLE))==null
            &&drinks.getItem(0).getCount()==4&&drinks.getItem(2).getCount()==2,"Full inventory and changed drink reject without consuming");
        var city=new WorkshopLedger();city.bindMap();city.enableSewer();city.enableBioFood();city.enableAgriculture();
        for(int i=0;i<WorkshopLedger.PHASE;i++)city.advance(true,false);
        h.assertTrue(city.residentMealTarget()==9&&city.residentMealDue(WorkerNpc.Role.SIMA)==false,"Expanded residents have staggered breaks");
        for(int i=0;i<8;i++)city.serveNeighborhood();
        for(int i=0;i<7200-WorkshopLedger.PHASE;i++)city.advance(true,false);
        h.assertTrue(city.serveResident(WorkerNpc.Role.SIMA)&&!city.serveResident(WorkerNpc.Role.SIMA),"Actual named meal consumes a ration once");
        for(int i=0;i<WorkshopLedger.DAY;i++)city.advance(true,false);
        h.assertTrue(city.community.depot()>0&&city.residentMissed()>0,"Paid import depot and missed meal persistence");
        var cityReload=WorkshopLedger.load(city.save(new CompoundTag(),reg),reg);
        h.assertTrue(cityReload.community.depot()==city.community.depot()&&cityReload.residentMissed()==city.residentMissed(),"Community balances survive reload");
        // Purchases depend on physical stock across the whole supply chain, not just depot capacity.
        var importLedger=new WorkshopLedger();importLedger.bindMap();importLedger.enableSewer();importLedger.enableBioFood();importLedger.enableAgriculture();
        h.assertTrue(importLedger.community.rawImportNeed(importLedger)==6,"Initial kitchen stock reduces raw import demand");
        for(int i=0;i<WorkshopLedger.DAY;i++)importLedger.advance(true,false);
        h.assertTrue(importLedger.ingredients()==12&&importLedger.community.depot()==6&&importLedger.community.rawImportNeed(importLedger)==0
            &&importLedger.foodBudget()==62&&importLedger.freshIngredients()==1&&importLedger.agriculture.drinkingStock()==10,"Pay exactly for water, seeds, missing substrate and one fresh parcel");
        for(int i=0;i<WorkshopLedger.DAY;i++)importLedger.advance(true,false);
        h.assertTrue(importLedger.community.depot()==6&&importLedger.ingredients()==12&&importLedger.foodBudget()==86
            &&importLedger.agriculture.drinkingStock()==12,"No unnecessary raw or fresh imports on the next day");
        var transitTag=importLedger.save(new CompoundTag(),reg);
        var transitSupply=transitTag.getCompound("CommunitySupply");
        transitSupply.putInt("Depot",0);transitSupply.putInt("Cargo",6);transitTag.put("CommunitySupply",transitSupply);
        importLedger=WorkshopLedger.load(transitTag,reg);
        h.assertTrue(importLedger.community.rawImportNeed(importLedger)==0,"Cargo in transit counts toward the same procurement target");
        var lowBudgetTag=importLedger.save(new CompoundTag(),reg);
        var lowFood=lowBudgetTag.getCompound("FoodProduction");lowFood.putInt("Ingredients",0);lowBudgetTag.put("FoodProduction",lowFood);
        var lowSupply=lowBudgetTag.getCompound("CommunitySupply");lowSupply.putInt("Cargo",0);lowBudgetTag.put("CommunitySupply",lowSupply);
        var depleted=WorkshopLedger.load(lowBudgetTag,reg);
        h.assertTrue(depleted.community.rawImportNeed(depleted)==12,"Procurement remains capped at twelve raw units per day");

        // Isolated shortage fixture: reserved meals are existing rations, not new stock.
        var rationing=new WorkshopLedger();rationing.bindMap();rationing.enableSewer();rationing.enableBioFood();rationing.enableAgriculture();
        for(int i=0;i<WorkshopLedger.PHASE;i++)rationing.advance(true,false);
        var rationTag=rationing.save(new CompoundTag(),reg);
        rationTag.putInt("Rations",9);
        rationing=WorkshopLedger.load(rationTag,reg);
        int reservedCash=rationing.foodBudget();
        h.assertTrue(rationing.residentRationReserve()==9&&!rationing.serveNeighborhood()&&rationing.rations()==9
            &&rationing.mealDemand()==8&&rationing.foodBudget()==reservedCash,"External orders cannot consume reserved resident staples");
        while(rationing.activeTicks()<7200)rationing.advance(true,false);
        h.assertTrue(rationing.serveResident(WorkerNpc.Role.SIMA)&&rationing.rations()==8&&rationing.residentRationReserve()==8
            &&!rationing.serveNeighborhood(),"Resident service releases exactly one reservation without creating food");
        rationing=WorkshopLedger.load(rationing.save(new CompoundTag(),reg),reg);
        h.assertTrue(rationing.residentRationReserve()==8&&!rationing.serveNeighborhood(),"Derived reservation survives reload");
        while(rationing.activeTicks()<9800)rationing.advance(true,false);
        h.assertTrue(rationing.residentRationReserve()==7&&rationing.serveNeighborhood()&&rationing.rations()==7
            &&rationing.mealDemand()==7&&rationing.foodBudget()==reservedCash+6&&!rationing.serveNeighborhood(),
            "An expired meal window releases only its surplus; outside sale conserves stock and credits");
        var gardenReserveTag=rationing.save(new CompoundTag(),reg);
        var gardenReserve=gardenReserveTag.getCompound("CivicGarden");gardenReserve.putInt("Stock",2);gardenReserveTag.put("CivicGarden",gardenReserve);
        rationing=WorkshopLedger.load(gardenReserveTag,reg);
        h.assertTrue(rationing.residentRationReserve()==5&&rationing.serveNeighborhood()&&rationing.serveNeighborhood()
            &&!rationing.serveNeighborhood()&&rationing.rations()==5&&rationing.civicGarden.stock()==2,
            "Existing garden stock reduces ration reservation but is not sold outside");
        var crisis=new WorkshopLedger();crisis.bindMap();crisis.enableSewer();crisis.enableBioFood();crisis.enableAgriculture();
        for(int i=0;i<WorkshopLedger.PHASE;i++)crisis.advance(true,false);
        for(int i=0;i<8;i++)crisis.serveNeighborhood();
        var schedule=java.util.List.of(WorkerNpc.Role.SIMA,WorkerNpc.Role.LIO,WorkerNpc.Role.NELA,WorkerNpc.Role.TARO,WorkerNpc.Role.ROOK,WorkerNpc.Role.VERA,WorkerNpc.Role.ADA,WorkerNpc.Role.MARA);
        int[] mealStarts={7200,8400,9600,10800,12000,12900,14500,15900};
        for(int k=0;k<schedule.size();k++){
            while(crisis.activeTicks()<mealStarts[k])crisis.advance(true,false);
            h.assertTrue(crisis.serveResident(schedule.get(k)),"Each named resident consumes actual ration");
            crisis.advance(true,false);
            if(k==4){
                h.assertTrue(crisis.community.offer(crisis)&&!crisis.community.emergency(crisis),"First local shortage offer");
                var contacts=new LinkPersonalData();contacts.discover(a,LinkPersonalData.Contact.IVO,true);contacts.discover(b,LinkPersonalData.Contact.IVO,true);
                h.assertTrue(crisis.communityInterest(a,true)&&DistrictInboxService.reachableNotices(crisis,contacts,a).stream().anyMatch(n->n.channel()==LinkInboxData.Channel.FOOD_REQUEST)&&DistrictInboxService.reachableNotices(crisis,contacts,b).stream().noneMatch(n->n.channel()==LinkInboxData.Channel.FOOD_REQUEST),"Known interested contacts only");
                int before=crisis.foodBudget();
                h.assertTrue(crisis.acceptCommunity(a,false)==WorkshopLedger.CommunityResult.OK&&crisis.cancelCommunity(b)==WorkshopLedger.CommunityResult.NOT_OWNER&&crisis.cancelCommunity(a)==WorkshopLedger.CommunityResult.OK,"Exclusive local reservation and refund");
                h.assertTrue(crisis.foodBudget()==before&&crisis.civilOutcome(a).kind()==CivilOutcomes.Kind.COMMUNITY
                    &&crisis.civilOutcome(a).reason()==CivilOutcomes.Reason.CANCELLED&&crisis.civilOutcome(b)==null
                    &&crisis.cancelCommunity(a)==WorkshopLedger.CommunityResult.NOT_OWNER,"Cancellation refunds once and remains private");
            }
        }
        h.assertTrue(crisis.rations()==4&&!crisis.community.emergency(crisis),"Critical shortage does not bypass the full grace period");
        while(crisis.activeTicks()<WorkshopLedger.DAY+WorkshopLedger.PHASE)crisis.advance(true,false);
        h.assertTrue(crisis.rations()==4&&crisis.community.emergency(crisis),"Prolonged critical shortage escalates at the next open shift");
        var strangers=new LinkPersonalData();
        h.assertTrue(DistrictInboxService.reachableNotices(crisis,strangers,b).stream().anyMatch(n->n.channel()==LinkInboxData.Channel.FOOD_EMERGENCY),"Mara alert reaches unknown players");
        var occupied=UUID.randomUUID();
        h.assertTrue(crisis.combat.accept(occupied,dev.cyberspace.core.Rules.Role.A,crisis.activeTicks())&&!crisis.canAcceptJob(occupied,true),"Existing priority assignment");
        h.assertTrue(DistrictInboxService.reachableNotices(crisis,strangers,occupied).stream().noneMatch(n->n.channel()==LinkInboxData.Channel.FOOD_EMERGENCY)
            &&DistrictInboxService.reachableNotices(crisis,strangers,b).stream().anyMatch(n->n.channel()==LinkInboxData.Channel.FOOD_EMERGENCY),"Emergency offer never invites an ineligible player");
        int crisisFunds=crisis.foodBudget();
        h.assertTrue(crisis.acceptCommunity(b,true)==WorkshopLedger.CommunityResult.OK&&crisis.foodBudget()==crisisFunds-92,"Emergency offer reserves real budget");
        var communityBag=new SimpleContainer(3);
        communityBag.setItem(0,new ItemStack(WorkshopContent.RAT_CARCASS.get(),2));
        communityBag.setItem(1,new ItemStack(WorkshopContent.BIOPROTEIN.get(),1));
        var communityRoute=LinkMissionGuide.objectives(crisis,b,communityBag,3).stream().filter(o->o.id().equals("community")).findFirst().orElseThrow();
        h.assertTrue(communityRoute.target().equals(SewerZone.APPROACH)&&communityRoute.action().contains("3/4"),"Incomplete mixed provisions route to U01");
        communityBag.setItem(2,new ItemStack(WorkshopContent.SEWER_MEAT.get(),1));
        communityRoute=LinkMissionGuide.objectives(crisis,b,communityBag,3).stream().filter(o->o.id().equals("community")).findFirst().orElseThrow();
        h.assertTrue(communityRoute.target().equals(WorkerCycle.Layout.district().food())&&communityRoute.action().contains("4/4")
            &&LinkMissionGuide.objectives(crisis,a,communityBag,3).stream().noneMatch(o->o.id().equals("community")),"Complete mixed provisions route to Ivo, owner only");
        // The community contract promises four units in either raw or cultured form.
        var mixedTag=crisis.save(new CompoundTag(),reg);mixedTag.putInt("FoodBudget",100);
        var mixed=WorkshopLedger.load(mixedTag,reg);
        var rawCourier=UUID.randomUUID();var rawParcel=new SimpleContainer(3);
        rawParcel.setItem(0,new ItemStack(WorkshopContent.RAT_CARCASS.get(),4));
        h.assertTrue(mixed.freeRawFoodRoom()==2&&mixed.acceptHunt(rawCourier,rawParcel,3)==WorkshopLedger.HuntResult.OK
            &&mixed.freeRawFoodRoom()==0,"Hunt and community reserve distinct raw storage");
        h.assertTrue(mixed.sellSewerSupply(a,rawParcel,3,true)==WorkshopLedger.Trade.FULL
            &&InventoryOps.count(rawParcel,3,WorkshopContent.RAT_CARCASS.get())==4,"Retail cannot steal either reserved lot");
        mixed=WorkshopLedger.load(mixed.save(new CompoundTag(),reg),reg);
        h.assertTrue(mixed.freeRawFoodRoom()==0&&mixed.deliverCommunity(b,rawParcel,3)==WorkshopLedger.CommunityResult.OK
            &&mixed.sewerEcology.carcasses()==4&&mixed.freeRawFoodRoom()==0,"Community can settle all four raw units despite competing hunt");
        rawParcel.setItem(0,new ItemStack(WorkshopContent.SEWER_MEAT.get(),2));
        h.assertTrue(mixed.deliverHunt(mixed.huntOrder().id(),rawCourier,rawParcel,3)==WorkshopLedger.HuntResult.OK
            &&mixed.sewerEcology.stored()==6&&rawParcel.isEmpty(),"Hunt still receives its two reserved units");
        h.assertTrue(mixed.linkReceipts(b).stream().anyMatch(x->x.kind()==LinkReceipts.Kind.COMMUNITY_FOOD&&x.detail().contains("0 bioproteína, 0 carne, 4 cuerpos")),"Receipt reflects raw delivery");
        var expiry=WorkshopLedger.load(crisis.save(new CompoundTag(),reg),reg);
        long deadline=expiry.community.order().deadline();int expiryReservedCash=expiry.foodBudget();
        expiry.expireCommunityOrder();
        h.assertTrue(expiry.community.order()!=null&&expiry.foodBudget()==expiryReservedCash,"Premature expiry rejected");
        while(expiry.activeTicks()<deadline-1)expiry.advance(true,false);
        int priorCash=expiry.foodBudget();
        expiry.advance(true,false);
        h.assertTrue(expiry.community.order()==null&&expiry.foodBudget()==priorCash+92&&expiry.credits(b)==0
            &&expiry.civilOutcome(b).kind()==CivilOutcomes.Kind.COMMUNITY&&expiry.civilOutcome(b).reason()==CivilOutcomes.Reason.EXPIRED,"Expiry refunds escrow and records failure");
        expiry=WorkshopLedger.load(expiry.save(new CompoundTag(),reg),reg);
        h.assertTrue(expiry.civilOutcome(b).reason()==CivilOutcomes.Reason.EXPIRED&&expiry.civilOutcome(a).reason()==CivilOutcomes.Reason.CANCELLED,"Both private outcomes persist");
        var parcel=new SimpleContainer(2);parcel.setItem(0,new ItemStack(WorkshopContent.BIOPROTEIN.get(),4));
        crisis=WorkshopLedger.load(crisis.save(new CompoundTag(),reg),reg);
        h.assertTrue(crisis.deliverCommunity(a,parcel,2)==WorkshopLedger.CommunityResult.NOT_OWNER&&crisis.deliverCommunity(b,parcel,2)==WorkshopLedger.CommunityResult.OK&&crisis.credits(b)==92&&crisis.protein()==8&&parcel.isEmpty(),"Persistent emergency settlement, owner and inventory");
        h.assertTrue(crisis.deliverCommunity(b,parcel,2)==WorkshopLedger.CommunityResult.NOT_OWNER&&crisis.community.interested(a)&&!crisis.community.interested(b),"No repeated payment; preference persists");
        h.assertTrue(crisis.linkReceipts(b).stream().anyMatch(x->x.kind()==LinkReceipts.Kind.COMMUNITY_FOOD&&x.detail().contains("4 bioproteína, 0 carne, 0 cuerpos")),"Receipt identifies delivered provisions");
        var freight=new WorkshopLedger();freight.bindMap();freight.enableSewer();freight.enableBioFood();freight.enableAgriculture();
        for(int i=0;i<WorkshopLedger.DAY+7200;i++)freight.advance(true,false);
        for(int i=0;i<8;i++)freight.serveNeighborhood();freight.serveResident(WorkerNpc.Role.SIMA);
        var freightState=freight.save(new CompoundTag(),reg);var freightFood=freightState.getCompound("FoodProduction");freightFood.putInt("Ingredients",6);freightFood.putInt("Protein",2);freightState.put("FoodProduction",freightFood);freightState.putInt("Rations",7);freight=WorkshopLedger.load(freightState,reg);
        h.assertTrue(freight.community.depot()>0&&freight.ingredients()==6,"Raw imports remain physically at depot");
        int depot=freight.community.depot();h.assertTrue(freight.loadCommunityCargo()&&freight.community.cargo()==6&&freight.community.depot()==depot-6&&freight.ingredients()==6,"Loading does not teleport raw stock to kitchen");
        freight=WorkshopLedger.load(freight.save(new CompoundTag(),reg),reg);
        h.assertTrue(freight.community.cargo()==6&&!freight.canLoadScrap()&&!freight.canLoadElectronics()&&!freight.canLoadKits()
            &&!freight.loadSupplies(),"Existing food shipment excludes competing NPC cargo");
        // Branch a full-kitchen snapshot without changing the normal delivery fixture.
        var fullState=freight.save(new CompoundTag(),reg);
        var fullFood=fullState.getCompound("FoodProduction");fullFood.putInt("Ingredients",WorkshopLedger.INGREDIENT_CAP);fullState.put("FoodProduction",fullFood);
        var blockedFreight=WorkshopLedger.load(fullState,reg);
        int blockedCash=blockedFreight.foodBudget();
        h.assertTrue(!blockedFreight.deliverCommunityCargo()&&blockedFreight.community.cargo()==6,"Full kitchen retains undelivered shipment");
        h.assertTrue(blockedFreight.returnCommunityCargo()&&!blockedFreight.returnCommunityCargo()
            &&blockedFreight.community.depot()==depot&&blockedFreight.community.cargo()==0
            &&blockedFreight.ingredients()==WorkshopLedger.INGREDIENT_CAP&&blockedFreight.foodBudget()==blockedCash,
            "Return restores original depot stock without payment or duplicate");
        blockedFreight=WorkshopLedger.load(blockedFreight.save(new CompoundTag(),reg),reg);
        h.assertTrue(blockedFreight.community.depot()==depot&&blockedFreight.community.cargo()==0,"Returned cargo survives reload");
        var nightFreight=WorkshopLedger.load(freight.save(new CompoundTag(),reg),reg);
        while(nightFreight.workHours())nightFreight.advance(true,false);
        h.assertTrue(!nightFreight.deliverCommunityCargo()&&!nightFreight.returnCommunityCargo()&&nightFreight.community.cargo()==6,"Closed shifts preserve custody");
        h.assertTrue(freight.community.cargo()==6&&freight.deliverCommunityCargo()&&freight.ingredients()==12&&!freight.deliverCommunityCargo(),"Persistent cargo settles once");
        var farmer=new WorkshopLedger();farmer.bindMap();farmer.enableSewer();farmer.enableBioFood();farmer.enableAgriculture();
        var beetBag=new SimpleContainer(5);beetBag.setItem(0,new ItemStack(Items.BEETROOT_SEEDS));beetBag.setItem(1,new ItemStack(WorkshopContent.FILTERED_WATER.get()));
        h.assertTrue(farmer.agriculture.plant(farmer,a,0,beetBag,5,true)==DistrictAgriculture.Result.OK,"Vanilla beetroot seed selects second species");
        var planted=farmer.agriculture.plot(0);h.assertTrue(DistrictAgriculture.visualAge(planted,0)==0&&DistrictAgriculture.visualAge(planted,2400)==4&&DistrictAgriculture.visualAge(planted,4800)==7,"Visual growth stages follow persisted start and maturity");
        for(int i=0;i<4800;i++)farmer.advance(true,false);
        h.assertTrue(farmer.agriculture.harvest(farmer,a,0,beetBag,5)==DistrictAgriculture.Result.OK&&InventoryOps.count(beetBag,5,Items.BEETROOT)==3&&InventoryOps.count(beetBag,5,Items.BEETROOT_SEEDS)==1,"Edible beetroot plus seed, no invented crops");
        var tainted=new SimpleContainer(6);tainted.setItem(0,new ItemStack(Items.WHEAT_SEEDS));tainted.setItem(1,new ItemStack(WorkshopContent.RAW_WATER.get()));
        h.assertTrue(farmer.agriculture.plant(farmer,a,0,tainted,6,false)==DistrictAgriculture.Result.OK&&farmer.agriculture.plot(0).grade()==0,"Dirty irrigation forces contaminated crop");
        for(int i=0;i<6000;i++)farmer.advance(true,false);
        farmer=WorkshopLedger.load(farmer.save(new CompoundTag(),reg),reg);
        h.assertTrue(farmer.agriculture.harvest(farmer,a,0,tainted,6)==DistrictAgriculture.Result.OK&&InventoryOps.count(tainted,6,WorkshopContent.TAINTED_WHEAT.get())==3&&farmer.agriculture.mill(farmer,tainted,6,false)==DistrictAgriculture.Result.NO_INPUT,"Contamination persists and cannot become safe flour");
        h.assertTrue(ResourceQuality.roll(false,true,true,5,0)==0&&ResourceQuality.roll(true,true,true,5,0)==3&&ResourceQuality.roll(true,false,false,1,99)==1,"Bounded quality roll");
        tainted.setItem(0,ResourceQuality.stack(Items.WHEAT,2,ResourceQuality.PREMIUM));
        h.assertTrue(farmer.agriculture.mill(farmer,tainted,6,false)==DistrictAgriculture.Result.OK&&ResourceQuality.millGrade(tainted,6,WorkshopContent.FLOUR.get(),1)==3,"Mill preserves minimum input grade");
        var garden=new WorkshopLedger();garden.bindMap();garden.enableSewer();garden.enableBioFood();garden.enableAgriculture();
        for(int i=0;i<WorkshopLedger.PHASE;i++)garden.advance(true,false);
        for(int i=0;i<8;i++)garden.serveNeighborhood();
        for(int j=0;j<5;j++){while(garden.activeTicks()<mealStarts[j])garden.advance(true,false);garden.serveResident(schedule.get(j));}
        int water=garden.agriculture.drinkingStock(),seeds=garden.agriculture.supplies();
        h.assertTrue(garden.civicGarden.plant(garden,a)&&garden.agriculture.drinkingStock()==water-1&&garden.agriculture.supplies()==seeds-1&&!garden.civicGarden.plant(garden,b),"Civic fallback uses paid inputs once");
        for(int i=0;i<4800;i++)garden.advance(true,false);
        h.assertTrue(!garden.civicGarden.harvest(garden,b)&&garden.civicGarden.harvest(garden,a)&&garden.civicGarden.cargo()==2&&garden.civicGarden.stock()==0,"Resident harvest belongs to actual plot owner, no teleport");
        garden=WorkshopLedger.load(garden.save(new CompoundTag(),reg),reg);
        h.assertTrue(garden.civicGarden.deliver(garden)&&garden.civicGarden.stock()==2&&!garden.civicGarden.deliver(garden),"Finite civic delivery persists");
        var compost=new SimpleContainer(4);var seedGuano=new CompoundTag();seedGuano.putIntArray("GuanoPatches",new int[]{1,0});garden.batColony.load(seedGuano,garden.activeTicks());
        h.assertTrue(garden.agriculture.recoverGuano(garden,BatColony.GUANO.getFirst(),compost,4,ResourceQuality.STANDARD)==DistrictAgriculture.Result.OK&&garden.batColony.guano()==0&&InventoryOps.count(compost,4,WorkshopContent.BAT_GUANO.get())==1,"Real guano replaces arbitrary recycler output");
        int ing=garden.ingredients(),cash=garden.credits(a),merchantFunds=garden.merchantBudget();h.assertTrue(garden.sellFertilizer(a,compost,4,false)==WorkshopLedger.Trade.SOLD&&garden.ingredients()==ing&&garden.credits(a)==cash+20&&garden.merchantBudget()==merchantFunds-20&&compost.isEmpty(),"T2 fertilizer retains its market value without entering the kitchen");
        var premium=new SimpleContainer(4);premium.setItem(0,ResourceQuality.stack(WorkshopContent.SCRAP.get(),2,ResourceQuality.PREMIUM));
        h.assertTrue(garden.sell(a,premium,4,WorkshopContent.SCRAP.get())==WorkshopLedger.Trade.SOLD&&garden.credits(a)==cash+28&&premium.getItem(0).getCount()==1,"Real quality premium over standard scrap");
        premium.setItem(1,ResourceQuality.stack(WorkshopContent.FLOUR.get(),1,ResourceQuality.SELECT));
        h.assertTrue(garden.sellFlour(a,premium,4,1)==WorkshopLedger.Trade.SOLD&&garden.credits(a)==cash+33,"Selected flour price covers expensive irrigation");
        h.assertTrue(garden.drinkingCheck(a,premium,4,true)==WorkshopLedger.Trade.INVALID,"Wealth blocks community relief");
        var veteran=UUID.randomUUID();var veteranTag=garden.save(new CompoundTag(),reg);var veteranXp=veteranTag.getCompound("CharacterXP");veteranXp.putInt(veteran.toString(),DistrictBalance.threshold(5));veteranTag.put("CharacterXP",veteranXp);garden=WorkshopLedger.load(veteranTag,reg);
        h.assertTrue(DistrictTalents.level(garden,veteran)>4&&garden.drinkingCheck(veteran,premium,4,true)==WorkshopLedger.Trade.INVALID,"Experienced character cannot claim starter aid");
        var tools=new SimpleContainer(6);tools.setItem(0,new ItemStack(WorkshopContent.SCRAP.get(),6));tools.setItem(1,new ItemStack(WorkshopContent.ELECTRONICS.get(),2));
        var novice=UUID.randomUUID();var wrench=RecoveryTiers.Tool.WRENCH;var cutter=RecoveryTiers.Tool.CUTTER;var drill=RecoveryTiers.Tool.DRILL;
        h.assertTrue(RecoveryTiers.make(garden,novice,tools,6,wrench)&&!RecoveryTiers.make(garden,novice,tools,6,cutter),"Starter tool accessible, higher rank gated");
        var compact=RecoveryTiers.node(new BlockPos(72,58,112),WorkshopContent.SCRAP_NODE.get());
        h.assertTrue(!RecoveryTiers.allowed(compact,1,new ItemStack(wrench.item()))&&!RecoveryTiers.allowed(compact,2,new ItemStack(wrench.item()))&&RecoveryTiers.allowed(compact,2,new ItemStack(cutter.item())),"Rank and tool power both required");
        var basic=RecoveryTiers.node(new BlockPos(78,65,114),WorkshopContent.ELECTRONICS_NODE.get());
        var advanced=RecoveryTiers.node(new BlockPos(88,58,112),WorkshopContent.ELECTRONICS_NODE.get());
        h.assertTrue(basic.tier()==1&&advanced.tier()==2&&compact.tier()==2&&basic.ticks()>=120&&advanced.ticks()>basic.ticks(),"Consistent component and scrap progression");
        h.assertTrue(RecoveryTiers.allowed(basic,1,new ItemStack(wrench.item()))&&!RecoveryTiers.allowed(advanced,1,new ItemStack(wrench.item()))&&RecoveryTiers.allowed(advanced,2,new ItemStack(cutter.item())),"Component access gates");
        h.assertTrue(RecoveryTiers.duration(advanced,new ItemStack(drill.item()),-20)<RecoveryTiers.duration(advanced,new ItemStack(cutter.item()),0)&&RecoveryTiers.duration(advanced,new ItemStack(drill.item()),-999)>=advanced.ticks()/2,"Tool speed scales and floor holds");
        var sameProfile=new RecoveryTiers.Node("Same quality inputs",1,1,1,120,1);
        h.assertTrue(RecoveryTiers.grade(compact,new ItemStack(cutter.item()),false,2,99)==RecoveryTiers.grade(sameProfile,new ItemStack(cutter.item()),false,2,99),"Access tier does not force quality");
        var repair=new SimpleContainer(4);var damaged=new ItemStack(wrench.item());damaged.setDamageValue(60);repair.setItem(0,damaged);repair.setItem(1,new ItemStack(WorkshopContent.SCRAP.get()));
        h.assertTrue(RecoveryTiers.repair(garden,novice,repair,4,wrench)&&repair.getItem(0).getDamageValue()==20&&InventoryOps.count(repair,4,WorkshopContent.SCRAP.get())==0&&!RecoveryTiers.repair(garden,novice,repair,4,wrench),"Repair consumes material and does not duplicate tool");
        var worn=new ItemStack(drill.item());worn.setDamageValue(worn.getMaxDamage()-1);RecoveryTiers.wear(worn);h.assertTrue(worn.isEmpty(),"Tool wears on successful extraction");
        garden.sewerEcology.waste(6);int org=garden.sewerEcology.organic();
        h.assertTrue(garden.sewerEcology.produceDung(garden.activeTicks(),2)&&garden.sewerEcology.organic()==org-2&&!garden.sewerEcology.produceDung(garden.activeTicks(),2),"Finite excretion consumes organics and has cooldown");
        var dungBag=new SimpleContainer(2);h.assertTrue(garden.agriculture.recoverDung(garden,dungBag,2)==DistrictAgriculture.Result.OK&&InventoryOps.count(dungBag,2,WorkshopContent.RAT_DUNG.get())==1,"Real manure item");
        garden=WorkshopLedger.load(garden.save(new CompoundTag(),reg),reg);h.assertTrue(garden.sewerEcology.dung()==1,"Dung stock persists");
        var security=garden.security;long now=garden.activeTicks();var trouble=UUID.randomUUID();
        h.assertTrue(MilitechSecurity.CORE_POSTS==6&&MilitechSecurity.LEGACY_POSTS==10&&MilitechSecurity.POSTS.size()==18&&MilitechSecurity.ENDS.size()==18,"Six core, four V6 and eight metro security slots");
        h.assertTrue(MilitechSecurity.POSTS.subList(10,14).equals(MetroDistrict.GATES),"Metro exterior patrols cover all four physical gates");
        h.assertTrue(new java.util.HashSet<>(MilitechSecurity.POSTS).size()==MilitechSecurity.POSTS.size(),"Security anchors remain distinct");
        var oldSecurity=new CompoundTag();var oldGuard=UUID.randomUUID();oldSecurity.putUUID("Guard0",oldGuard);
        security.load(oldSecurity,now);
        h.assertTrue(security.owns(oldGuard)&&security.save().getUUID("Guard0").equals(oldGuard),"Two-slot saves migrate without losing identity");
        h.assertTrue(security.record(trouble,now)&&!security.record(trouble,now)&&security.strikes(trouble,now)==1,"Security warning debounced");
        for(int i=0;i<200;i++)garden.advance(true,false);h.assertTrue(security.record(trouble,garden.activeTicks()),"Second warning");
        for(int i=0;i<200;i++)garden.advance(true,false);h.assertTrue(security.record(trouble,garden.activeTicks())&&security.flagged(trouble,garden.activeTicks())&&!security.flagged(a,garden.activeTicks()),"Individual repeated aggression alert");
        garden=WorkshopLedger.load(garden.save(new CompoundTag(),reg),reg);h.assertTrue(garden.security.flagged(trouble,garden.activeTicks())&&!garden.security.flagged(trouble,garden.activeTicks()+MilitechSecurity.ALERT),"Security persists and expires");
        LogUtils.getLogger().info("CV_GT_PASS district_sewer_ecology");h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtSewerWaste(GameTestHelper h){
        var l=new WorkshopLedger();l.bindMap();l.enableSewer();var a=UUID.randomUUID();
        h.assertTrue(l.sewerWaste(false)==2&&l.sewerWaste(true)==1,"Initial finite site deposits");
        h.assertTrue(l.takeSewerWaste(false,2)&&l.takeSewerWaste(true,1)&&!l.takeSewerWaste(false,2)&&!l.takeSewerWaste(true,1),"Shared stock exhausted");
        for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(l.sewerWaste(false)==0&&l.sewerWaste(true)==0,"Time alone produces no waste");
        h.assertTrue(l.acceptMechanic(a,1)==WorkshopLedger.MechanicResult.OK,"Actual kit reserved");
        h.assertTrue(l.produceOne()&&l.sewerWaste(false)==1&&l.sewerWaste(true)==0&&!l.takeSewerWaste(false,2),"Actual NPC offcut cannot fund a larger yield");
        h.assertTrue(l.completeMechanic(l.mechanicJob().id(),a)==WorkshopLedger.MechanicResult.OK&&l.sewerWaste(false)==2,"Player fabrication contributes second offcut");
        h.assertTrue(l.takeSewerWaste(false,2)&&l.sewerWaste(false)==0,"Only accumulated material recovered");
        var reg=h.getLevel().registryAccess();l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);
        h.assertTrue(l.sewerEnabled()&&l.sewerWaste(false)==0&&l.sewerWaste(true)==0&&!l.takeSewerWaste(false,2),"Persistence no free refill");
        LogUtils.getLogger().info("CV_GT_PASS district_sewer_waste");h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtChemistCareer(GameTestHelper h){
        var l=new WorkshopLedger();l.bindMap();var a=UUID.randomUUID();var b=UUID.randomUUID();var inv=new SimpleContainer(4);
        for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(l.acceptChemical(a,1)==WorkshopLedger.ChemicalResult.LOCKED,"No automatic apprenticeship");
        inv.setItem(0,new ItemStack(WorkshopContent.ELECTRONICS.get(),1));inv.setItem(1,new ItemStack(WorkshopContent.SCRAP.get(),2));
        h.assertTrue(l.chemicalSupply(a,inv,4,true)==WorkshopLedger.Trade.SOLD&&l.chemicalFavors(a)==1&&!l.chemicalTrained(a),"Distinct actual supply");
        h.assertTrue(l.chemicalSupply(a,inv,4,true)!=WorkshopLedger.Trade.SOLD,"No replay without resources");
        h.assertTrue(l.chemicalSupply(a,inv,4,false)==WorkshopLedger.Trade.SOLD&&l.chemicalTrained(a)&&l.credits(a)==32&&l.chemicalFunds()==208,"Both favors unlock");
        h.assertTrue(l.acceptChemical(a,2)!=WorkshopLedger.ChemicalResult.OK&&l.acceptChemical(a,1)==WorkshopLedger.ChemicalResult.OK,"Batch gate and escrow");
        var j=l.chemicalJob().id();h.assertTrue(!l.prepareChemical()&&l.completeChemical(j,b)==WorkshopLedger.ChemicalResult.NOT_OWNER,"Exclusive reservation");
        var phoneContacts=new LinkPersonalData();
        var phoneInbox=new LinkInboxData();
        var phoneReplies=new LinkReplies();
        var phone=DistrictInboxService.phoneView(l,phoneContacts,phoneInbox,phoneReplies,a,24,117);
        h.assertTrue(phone.messages().stream().anyMatch(row->row.id().equals("CHEMICAL_ACTIVE")&&row.key().equals(j.toString())&&row.title().equals("Dra. Selene Voss"))
            &&phone.contacts().stream().anyMatch(row->row.id().equals("SABLE")&&row.key().equals("station"))
            &&DistrictInboxService.phoneView(l,phoneContacts,phoneInbox,phoneReplies,b,24,117).messages().stream().noneMatch(row->row.id().equals("CHEMICAL_ACTIVE")),"Private Q01 assignment and contact");
        h.assertTrue(LinkContactGuide.resolve(l,phoneContacts,a,"contact:SABLE").target().equals(ChemicalService.OPERATOR)
            &&LinkContactGuide.resolve(l,phoneContacts,b,"contact:SABLE")==null,"Known Q01 station only");
        var cancelled=WorkshopLedger.load(l.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(cancelled.cancelChemical(a)==WorkshopLedger.ChemicalResult.OK&&DistrictInboxService.reachableNotices(cancelled,phoneContacts,a).stream().anyMatch(n->n.channel()==LinkInboxData.Channel.CIVIL_RESULT&&n.sender().equals("Dra. Selene Voss"))
            &&DistrictInboxService.reachableNotices(cancelled,phoneContacts,b).stream().noneMatch(n->n.channel()==LinkInboxData.Channel.CIVIL_RESULT),"Private cancellation from actual Q01 operator");
        var reg=h.getLevel().registryAccess();l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);
        h.assertTrue(l.chemicalTrained(a)&&l.chemicalJob().id().equals(j),"Persist training and job");
        h.assertTrue(l.completeChemical(j,a)==WorkshopLedger.ChemicalResult.OK&&l.credits(a)==35&&l.chemicalFunds()==205&&l.chemicalRaw()==2&&l.chemicalStock()==1&&l.chemicalCalibration()==1&&l.profession(a,WorkshopLedger.Profession.CHEMIST).xp()==10,"Actual conversion");
        h.assertTrue(l.completeChemical(j,a)==WorkshopLedger.ChemicalResult.STALE&&l.chemicalOffer(a)==0,"No repeat pay");
        h.assertTrue(DistrictInboxService.reachableNotices(l,phoneContacts,a).stream().anyMatch(n->n.channel()==LinkInboxData.Channel.RECEIPT&&n.sender().equals("Dra. Selene Voss"))
            &&DistrictInboxService.reachableNotices(l,phoneContacts,b).stream().noneMatch(n->n.channel()==LinkInboxData.Channel.RECEIPT),"Private paid Q01 receipt");
        for(var contact:LinkPersonalData.Contact.values())phoneContacts.discover(a,contact,true);
        h.assertTrue(LinkPhoneView.decode(DistrictInboxService.phoneView(l,phoneContacts,phoneInbox,phoneReplies,a,24,117).encode()).contacts().size()==LinkPersonalData.Contact.values().length,"Full contact book fits wire snapshot");
        h.assertTrue(l.prepareChemical()&&l.chemicalCalibration()==0&&l.chemicalRaw()==0,"NPC uses actual machine life");
        h.assertTrue(l.buyChemical(a,inv,4,1)==WorkshopLedger.Trade.BOUGHT&&l.chemicalFunds()==217,"Sales fund input");
        for(int i=0;i<WorkshopLedger.DAY;i++)l.advance(true,false);
        h.assertTrue(l.chemicalRaw()==4&&l.chemicalFunds()==205,"Paid resupply");
        h.assertTrue(l.prepareChemical()&&l.chemicalBoards()==0&&l.chemicalCasings()==0&&l.chemicalCalibration()==11&&l.chemicalRaw()==2,"Both maintenance materials consumed");
        h.assertTrue(l.acceptChemical(a,1)==WorkshopLedger.ChemicalResult.OK,"Remaining funded input supports one real order");
        var next=l.chemicalJob().id();h.assertTrue(l.completeChemical(next,a)==WorkshopLedger.ChemicalResult.OK&&l.chemicalRaw()==0&&l.chemicalOffer(a)==0&&l.acceptChemical(a,1)==WorkshopLedger.ChemicalResult.NO_DEMAND,"No wage without remaining demand");
        LogUtils.getLogger().info("CV_GT_PASS district_chemist_career");h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtChemicalExchange(GameTestHelper h){
        var l=new WorkshopLedger();l.bindMap();var a=UUID.randomUUID();var b=UUID.randomUUID();var inv=new SimpleContainer(4);
        h.assertTrue(!l.prepareChemical(),"No output outside shift");
        for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(l.prepareChemical()&&l.prepareChemical()&&!l.prepareChemical()&&l.chemicalRaw()==0&&l.chemicalStock()==2,"Finite fictional industrial conversion");
        h.assertTrue(l.buyChemical(b,inv,4,1)==WorkshopLedger.Trade.NO_FUNDS,"No free product");
        inv.setItem(0,new ItemStack(WorkshopContent.ELECTRONICS.get(),2));
        h.assertTrue(l.trade(a,inv,4,WorkshopContent.ELECTRONICS.get(),false,1)==WorkshopLedger.Trade.SOLD,"Earn credits");
        h.assertTrue(l.buyChemical(a,inv,4,1)==WorkshopLedger.Trade.BOUGHT&&l.chemicalFunds()==252&&l.chemicalStock()==1&&l.credits(a)==6&&InventoryOps.count(inv,4,WorkshopContent.EFFORT_CELL.get())==1,"Real product and exact payment");
        long now=l.activeTicks();h.assertTrue(!l.combat.restoreEffort(a,now)&&l.combat.spend(a,now,60,20),"No consumption at full stamina");
        h.assertTrue(l.combat.restoreEffort(a,now)&&l.combat.stamina(a,now)==70&&!l.combat.restoreEffort(a,now)&&l.combat.effortRemaining(a,now)==1200,"Bounded restoration and shared cooldown");
        var reg=h.getLevel().registryAccess();l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);
        h.assertTrue(l.chemicalFunds()==252&&l.chemicalStock()==1&&l.combat.effortRemaining(a,now)==1200&&l.combat.effortRemaining(b,now)==0,"Persistence and privacy");
        h.assertTrue(l.combat.accept(b,dev.cyberspace.core.Rules.Role.A,now)&&!l.chemicalEligible(b),"Opposing active intervention denied");
        for(int i=0;i<3*WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(l.chemicalStock()==1&&l.chemicalRaw()==4&&l.chemicalFunds()==240,"Paid raw import only");
        LogUtils.getLogger().info("CV_GT_PASS district_chemical_exchange");h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtSalvageExchange(GameTestHelper h){
        var l=new WorkshopLedger();l.bindMap();var a=UUID.randomUUID();var b=UUID.randomUUID();var inv=new SimpleContainer(4);
        inv.setItem(0,new ItemStack(WorkshopContent.SCRAP.get(),6));
        h.assertTrue(l.salvageTrade(a,inv,4,false,3)==WorkshopLedger.Trade.INVALID,"Outside shift denied");
        for(int i=0;i<2*WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(l.salvageTrade(a,inv,4,false,3)==WorkshopLedger.Trade.SOLD&&l.salvageTrade(a,inv,4,false,3)==WorkshopLedger.Trade.SOLD,"Actual scrap enters faction stock");
        h.assertTrue(l.salvageFunds()==24&&l.salvageRaw()==6&&l.credits(a)==36&&l.salvageStanding(a)==6,"Separate faction cash and trade standing");
        h.assertTrue(l.processSalvage()&&l.processSalvage()&&!l.processSalvage()&&l.salvageElectronics()==2&&l.salvageRaw()==0,"Two finite recovery batches");
        h.assertTrue(l.salvageTrade(b,inv,4,true,2)==WorkshopLedger.Trade.INVALID,"Bulk purchasing requires actual commercial standing");
        h.assertTrue(l.salvageTrade(a,inv,4,true,2)==WorkshopLedger.Trade.NO_FUNDS,"No credit overdraft");
        h.assertTrue(l.salvageTrade(a,inv,4,true,1)==WorkshopLedger.Trade.BOUGHT&&l.credits(a)==12&&l.salvageFunds()==48&&l.salvageElectronics()==1,"Exact finished goods sale");
        h.assertTrue(l.combat.reputation(a,dev.cyberspace.core.Rules.Role.A)==0&&l.profession(a,WorkshopLedger.Profession.RECOVERY).xp()==0,"Trade cannot farm combat permissions or XP");
        h.assertTrue(l.combat.accept(b,dev.cyberspace.core.Rules.Role.B,l.activeTicks())&&!l.salvageEligible(b),"Opposing active intervention closes faction trade");
        var reg=h.getLevel().registryAccess();l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);
        h.assertTrue(l.salvageStanding(a)==6&&l.salvageFunds()==48&&l.salvageElectronics()==1&&l.linkReceipts(a).size()==3&&l.linkReceipts(b).isEmpty(),"Persistent financial conservation and private receipts");
        var rows=SalvageService.rows(l,a,inv,4);h.assertTrue(FixerNet.View.decode(new com.google.gson.Gson().toJson(new FixerNet.View(true,l.credits(a),rows,"S02"))).rows().equals(rows),"Actual desk codec");
        h.assertTrue(rows.stream().noneMatch(r->r.id().startsWith("intervention")),"No cross-desk actions");
        LogUtils.getLogger().info("CV_GT_PASS district_salvage_exchange");h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtKitchenContracts(GameTestHelper h){
        var l=new WorkshopLedger();l.bindMap();var a=UUID.randomUUID();var b=UUID.randomUUID();
        for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        for(int i=0;i<4;i++)l.serveNeighborhood();
        int treasury=l.foodBudget(),raw=l.ingredients();
        h.assertTrue(l.kitchenOffer(a)==2&&l.acceptKitchen(a,4)==WorkshopLedger.KitchenResult.NO_DEMAND,"Novice limit");
        h.assertTrue(l.acceptKitchen(a,2)==WorkshopLedger.KitchenResult.OK&&l.acceptKitchen(b,2)==WorkshopLedger.KitchenResult.BUSY&&!l.prepareFood(),"Exclusive real production reservation");
        var j=l.kitchenJob();h.assertTrue(l.foodBudget()==treasury-j.pay()&&l.ingredients()==raw,"Escrow but no premature transformation");
        h.assertTrue(l.completeKitchen(j.id(),b)==WorkshopLedger.KitchenResult.NOT_OWNER&&l.credits(b)==0,"Owner gate");
        var reg=h.getLevel().registryAccess();l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);
        h.assertTrue(j.equals(l.kitchenJob())&&LinkTracking.resolve(l,a,"cook")!=null&&LinkTracking.resolve(l,b,"cook")==null,"Persistent private order");
        h.assertTrue(DistrictInboxService.notices(l,a).stream().anyMatch(n->n.channel()==LinkInboxData.Channel.COOK_ACTIVE)&&DistrictInboxService.notices(l,b).stream().noneMatch(n->n.channel()==LinkInboxData.Channel.COOK_ACTIVE),"Private active kitchen notice");
        h.assertTrue(l.completeKitchen(j.id(),a)==WorkshopLedger.KitchenResult.OK&&l.completeKitchen(j.id(),a)==WorkshopLedger.KitchenResult.STALE,"Single settlement");
        h.assertTrue(l.ingredients()==raw-2&&l.rations()==18&&l.credits(a)==4&&l.profession(a,WorkshopLedger.Profession.COOK).xp()==12&&l.completedDistrictJobs(a)==1,"Conservation, payment and XP");
        h.assertTrue(l.kitchenOffer(b)==0,"One completed order per phase");
        for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(l.acceptKitchen(b,2)==WorkshopLedger.KitchenResult.OK,"New phase");
        int reserved=l.foodBudget();long deadline=l.kitchenJob().deadline();
        while(l.activeTicks()<deadline)l.advance(true,false);
        h.assertTrue(l.kitchenJob()==null&&l.foodBudget()==reserved+4&&l.credits(b)==0&&l.civilOutcome(b).reason()==CivilOutcomes.Reason.EXPIRED,"Expiry restores escrow without XP");
        h.assertTrue(l.linkReceipts(a).stream().anyMatch(r->r.kind()==LinkReceipts.Kind.COOK)&&l.linkReceipts(b).isEmpty(),"Private journal");
        LogUtils.getLogger().info("CV_GT_PASS district_kitchen_contracts");h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtProfessionalTalents(GameTestHelper h){
        var l=new WorkshopLedger();l.bindMap();var a=UUID.randomUUID();var b=UUID.randomUUID();
        var t=l.professionalTalents;var n=ProfessionalTalents.Node.COOK_SPEED;
        h.assertTrue(!t.unlock(l,a,n)&&t.points(l,a,WorkshopLedger.Profession.COOK)==0,"Novices have no points");
        l=rankFixture(h,l,a,"Cook",2);t=l.professionalTalents;
        h.assertTrue(t.unlock(l,a,n)&&!t.unlock(l,a,n)&&!t.unlock(l,a,ProfessionalTalents.Node.COOK_SUPPLY)&&t.cookTicks(a,100)==80&&t.cookTicks(b,100)==100,"One point per rank, no foreign effect");
        for(int i=0;i<WorkshopLedger.DAY;i++)l.advance(true,false);
        l=rankFixture(h,l,a,"Cook",3);t=l.professionalTalents;
        h.assertTrue(t.unlock(l,a,ProfessionalTalents.Node.COOK_SUPPLY)&&!t.unlock(l,a,ProfessionalTalents.Node.COOK_PRECISION),"Branch prerequisite and rank");
        for(int i=0;i<WorkshopLedger.DAY;i++)l.advance(true,false);
        l=rankFixture(h,l,a,"Cook",4);t=l.professionalTalents;
        h.assertTrue(t.unlock(l,a,ProfessionalTalents.Node.COOK_PRECISION)&&t.cookTicks(a,100)==65,"Capstone effective");
        l=rankFixture(h,l,a,"Logistics",2);t=l.professionalTalents;
        h.assertTrue(t.unlock(l,a,ProfessionalTalents.Node.LOGISTICS_LOAD)&&l.deliveryLimit(a)==5,"Separate professional currency and effect");
        var reg=h.getLevel().registryAccess();l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);
        h.assertTrue(l.professionalTalents.has(a,n)&&l.professionalTalents.cookTicks(a,100)==65&&l.professionalTalents.cookTicks(b,100)==100,"Persistent private tree");
        h.assertTrue(CareerGuide.treeRows(l,a).size()==35&&CareerGuide.treeRows(l,b).stream().noneMatch(r->r.choice().equals("OWNED")),"Server career snapshots contain seven professional trees without leaking");
        LogUtils.getLogger().info("CV_GT_PASS district_professional_talents");h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtFoodMenu(GameTestHelper h){
        var l=new WorkshopLedger();l.bindMap();l.enableBioFood();var cook=UUID.randomUUID();var customer=UUID.randomUUID();var inv=new SimpleContainer(4);
        for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(!l.specialOffer(cook,MenuFood.PIZZA)&&!l.specialOffer(cook,MenuFood.FRESH),"Skill gates distinct recipes");
        l=rankFixture(h,l,cook,"Cook",2);
        h.assertTrue(l.professionalTalents.unlock(l,cook,ProfessionalTalents.Node.COOK_SUPPLY)&&l.specialOffer(cook,MenuFood.PIZZA),"Real recipe unlocked");
        int protein=l.protein(),base=l.ingredients(),budget=l.foodBudget();
        h.assertTrue(l.acceptSpecial(cook,MenuFood.PIZZA)==WorkshopLedger.KitchenResult.OK&&l.foodBudget()==budget-3&&!l.preparePizza(),"Escrow and exclusive bench");
        var job=l.kitchenJob();var reg=h.getLevel().registryAccess();l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);
        h.assertTrue(job.equals(l.kitchenJob())&&l.completeKitchen(job.id(),customer)==WorkshopLedger.KitchenResult.NOT_OWNER,"Recipe and owner persistent");
        h.assertTrue(l.completeKitchen(job.id(),cook)==WorkshopLedger.KitchenResult.OK&&l.protein()==protein-2&&l.ingredients()==base&&l.menuStock(MenuFood.PIZZA)==1&&l.credits(cook)==3,"Exact pizza conversion");
        h.assertTrue(l.buyMenu(customer,inv,4,MenuFood.PIZZA)==WorkshopLedger.Trade.NO_FUNDS,"Luxury cannot be claimed free");
        inv.setItem(0,new ItemStack(WorkshopContent.ELECTRONICS.get(),3));
        for(int i=0;i<3;i++)h.assertTrue(l.sell(customer,inv,4,WorkshopContent.ELECTRONICS.get())==WorkshopLedger.Trade.SOLD,"Actual earned credits");
        h.assertTrue(l.buyMenu(customer,inv,4,MenuFood.PIZZA)==WorkshopLedger.Trade.BOUGHT&&l.menuStock(MenuFood.PIZZA)==0&&InventoryOps.count(inv,4,WorkshopContent.BIO_PIZZA.get())==1,"Purchase distinct edible item");
        for(int day=0;day<2;day++)for(int i=0;i<WorkshopLedger.DAY;i++)l.advance(true,false);
        l=rankFixture(h,l,cook,"Cook",4);
        h.assertTrue(l.professionalTalents.unlock(l,cook,ProfessionalTalents.Node.COOK_SPEED)&&l.professionalTalents.unlock(l,cook,ProfessionalTalents.Node.COOK_PRECISION),"Advanced cook");
        h.assertTrue(l.freshIngredients()==2&&l.menuStock(MenuFood.FRESH)==0&&l.specialOffer(cook,MenuFood.FRESH),"Two daily paid fresh inputs, no finished goods minted");
        h.assertTrue(l.acceptSpecial(cook,MenuFood.FRESH)==WorkshopLedger.KitchenResult.OK,"Fresh order");
        var fresh=l.kitchenJob();h.assertTrue(l.completeKitchen(fresh.id(),cook)==WorkshopLedger.KitchenResult.OK&&l.freshIngredients()==1&&l.menuStock(MenuFood.FRESH)==1,"Fresh parcel consumed once");
        h.assertTrue(l.buyMenu(customer,inv,4,MenuFood.FRESH)==WorkshopLedger.Trade.BOUGHT&&InventoryOps.count(inv,4,WorkshopContent.FRESH_MEAL.get())==1,"Real luxury item delivered");
        l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);
        h.assertTrue(l.menuStock(MenuFood.FRESH)==0&&l.freshIngredients()==1&&l.menuStock(MenuFood.PIZZA)==0,"No reset of finished stock");
        LogUtils.getLogger().info("CV_GT_PASS district_food_menu");h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtBioculture(GameTestHelper h){
        var l=new WorkshopLedger();l.bindMap();l.enableBioFood();l.enableSewer();l.enableAgriculture();
        var id=UUID.randomUUID();var inv=new SimpleContainer(2);var reg=h.getLevel().registryAccess();
        h.assertTrue(!l.feedCulture(0,null),"Closed culture cannot start");
        for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(!l.feedCulture(1,id)&&!l.feedCulture(0,null),"No free public culture or needless industrial production");
        var state=l.save(new CompoundTag(),reg);var food=state.getCompound("FoodProduction");food.putInt("Protein",2);state.put("FoodProduction",food);state.putInt("Rations",7);l=WorkshopLedger.load(state,reg);
        int inputs=l.ingredients(),water=l.agriculture.drinkingStock(),cash=l.foodBudget();
        h.assertTrue(l.feedCulture(0,null)&&l.ingredients()==inputs-2&&l.agriculture.drinkingStock()==water-1&&l.foodBudget()==cash-4&&!l.feedCulture(0,null),"Fallback uses actual inputs once");
        for(int i=0;i<600;i++)l.advance(true,false);
        l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);
        h.assertTrue(l.cultureRemaining(0)==WorkshopLedger.CULTURE_GROW-600,"Growth persists");
        for(int i=0;i<600;i++)l.advance(false,false);
        h.assertTrue(l.cultureRemaining(0)==WorkshopLedger.CULTURE_GROW-600,"Offline time does not grow culture");
        for(int i=600;i<WorkshopLedger.CULTURE_GROW;i++)l.advance(true,false);
        h.assertTrue(!l.harvestCulture(0,id,inv,2)&&l.harvestCulture(0,null,null,0)&&l.protein()==6&&!l.harvestCulture(0,null,null,0),"Only NPC harvests industrial reserve");
        h.assertTrue(!l.feedCulture(0,null)&&!l.feedCulture(1,id),"No repeat or public farming");
        // Crisis-only second lot, paid and limited, with no public access.
        var severe=l.save(new CompoundTag(),reg);var severeFood=severe.getCompound("FoodProduction");
        severeFood.putInt("Protein",0);severe.put("FoodProduction",severeFood);severe.putInt("Rations",1);
        var emergency=WorkshopLedger.load(severe,reg);
        int substrate=emergency.ingredients(),drink=emergency.agriculture.drinkingStock(),funds=emergency.foodBudget();
        h.assertTrue(emergency.industrialBatchesToday()==1&&emergency.feedCulture(0,null)
            &&emergency.industrialBatchesToday()==2&&emergency.ingredients()==substrate-2
            &&emergency.agriculture.drinkingStock()==drink-1&&emergency.foodBudget()==funds-4,
            "Critical resident shortage permits exactly one additional paid lot");
        emergency=WorkshopLedger.load(emergency.save(new CompoundTag(),reg),reg);
        for(int i=0;i<WorkshopLedger.CULTURE_GROW;i++)emergency.advance(true,false);
        h.assertTrue(emergency.harvestCulture(0,null,null,0)&&emergency.industrialBatchesToday()==2,
            "Second lot quota persists across reload and harvest");
        var exhausted=emergency.save(new CompoundTag(),reg);exhausted.getCompound("FoodProduction").putInt("Protein",0);
        emergency=WorkshopLedger.load(exhausted,reg);
        h.assertTrue(!emergency.feedCulture(0,null),"No third lot even under critical conditions");
        var late=WorkshopLedger.load(severe,reg);
        while(late.activeTicks()%WorkshopLedger.DAY<3L*WorkshopLedger.PHASE-WorkshopLedger.CULTURE_GROW)late.advance(true,false);
        h.assertTrue(!late.feedCulture(0,null),"Extra lot cannot start too late to serve residents");
        var old=severe.copy();old.getCompound("FoodProduction").remove("IndustrialCultureBatches");
        h.assertTrue(WorkshopLedger.load(old,reg).industrialBatchesToday()==1,"Legacy daily marker migrates as one already paid lot");

        // Seed a historical public lot, and honor it without starting another.
        var legacy=l.save(new CompoundTag(),reg);var legacyFood=legacy.getCompound("FoodProduction");legacyFood.putLongArray("CultureReady",new long[]{-1,l.activeTicks()});legacyFood.putUUID("CultureOwner",id);legacy.put("FoodProduction",legacyFood);l=WorkshopLedger.load(legacy,reg);
        h.assertTrue(!l.harvestCulture(1,UUID.randomUUID(),inv,2)&&l.harvestCulture(1,id,inv,2)&&InventoryOps.count(inv,2,WorkshopContent.BIOPROTEIN.get())==4&&!l.harvestCulture(1,id,inv,2),"Honor exactly one historical public batch");
        h.assertTrue(!l.feedCulture(1,id),"Historical migration cannot mint more batches");
        LogUtils.getLogger().info("CV_GT_PASS district_bioculture");h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtFoodProduction(GameTestHelper h){
        var l=new WorkshopLedger();l.bindMap();
        var reg=h.getLevel().registryAccess();
        h.assertTrue(!l.prepareFood()&&!l.serveNeighborhood(),"No production outside shift");
        for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(l.mealDemand()==8&&l.rations()==20&&l.ingredients()==12,"Clock opens finite demand, creates no finished goods");
        for(int i=0;i<8;i++)h.assertTrue(l.serveNeighborhood(),"Finite paid household order");
        h.assertTrue(!l.serveNeighborhood()&&l.foodBudget()==124&&l.rations()==12&&l.mealServed()==8,"Demand and income bounded");
        for(int i=0;i<2;i++)h.assertTrue(l.prepareFood(),"Actual preparation consumes ingredients");
        h.assertTrue(!l.prepareFood()&&l.rations()==16&&l.ingredients()==8&&l.foodPreparedPhase()==4,"Exact conversion and phase cap");
        l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);
        h.assertTrue(l.mealServed()==8&&l.ingredients()==8&&!l.prepareFood(),"Persist production and demand");
        l.advance(false,false);h.assertTrue(l.activeTicks()==WorkshopLedger.PHASE,"Offline clock paused");
        for(int i=0;i<3*WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(l.rations()==16&&l.ingredients()==20&&l.foodBudget()==100,"Raw imports cost 24, no finished rations minted");
        for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(l.mealDemand()==8&&l.mealServed()==0,"Next active day renews demand once");
        h.assertTrue(!l.serveResident(WorkerNpc.Role.VERA),"No premature named meal");
        while(l.activeTicks()%WorkshopLedger.DAY<12900)l.advance(true,false);
        int before=l.foodBudget(),food=l.rations();
        h.assertTrue(l.serveResident(WorkerNpc.Role.VERA)&&!l.serveResident(WorkerNpc.Role.VERA)&&!l.serveResident(WorkerNpc.Role.ADA),"Named allowance, window and replay gate");
        l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);
        h.assertTrue(l.residentMealsServed()==1&&l.foodBudget()==before+3&&l.rations()==food-1&&!l.serveResident(WorkerNpc.Role.VERA),"Named purchase persists");
        while(l.activeTicks()%WorkshopLedger.DAY<14500)l.advance(true,false);
        h.assertTrue(l.serveResident(WorkerNpc.Role.ADA)&&l.residentMealsServed()==2,"Staggered second resident");
        LogUtils.getLogger().info("CV_GT_PASS district_food_production");h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtRetailBatches(GameTestHelper h){
        var l=new WorkshopLedger();var a=UUID.randomUUID();var b=UUID.randomUUID();var inv=new SimpleContainer(8);
        var ch=WorkshopContent.SCRAP.get();var el=WorkshopContent.ELECTRONICS.get();var kit=WorkshopContent.REPAIR_KIT.get();
        l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        inv.setItem(0,new ItemStack(kit,5));
        h.assertTrue(l.trade(a,inv,8,kit,false,5)==WorkshopLedger.Trade.SOLD&&l.credits(a)==160&&l.merchantKits()==7,"Single sale of five actual kits");
        int funds=l.merchantBudget();var lot=UUID.randomUUID();
        h.assertTrue(l.reserveDelivery(lot,b,3),"Reserve shared stock for other player");
        int stock=l.merchantScrap();
        h.assertTrue(l.trade(a,inv,8,ch,true,5)==WorkshopLedger.Trade.NO_STOCK&&l.merchantScrap()==stock&&l.credits(a)==160&&l.merchantBudget()==funds,"Cannot buy reserved stock or partially debit");
        h.assertTrue(l.trade(a,inv,8,ch,true,3)==WorkshopLedger.Trade.BOUGHT&&InventoryOps.count(inv,8,ch)==3&&l.credits(a)==130&&l.merchantScrap()==stock-3,"Exact atomic purchase");
        h.assertTrue(l.trade(a,inv,8,ch,false,5)==WorkshopLedger.Trade.NO_STOCK&&InventoryOps.count(inv,8,ch)==3,"Cannot sell missing units");
        var full=new SimpleContainer(2);full.setItem(0,new ItemStack(Items.STONE,64));full.setItem(1,new ItemStack(Items.DIRT,64));
        h.assertTrue(l.trade(a,full,2,el,true,1)==WorkshopLedger.Trade.FULL&&l.credits(a)==130,"No partial inventory transaction");
        h.assertTrue(l.trade(a,inv,8,WorkshopContent.RATION.get(),true,5)==WorkshopLedger.Trade.BOUGHT&&l.credits(a)==105,"Batch food");
        h.assertTrue(l.trade(a,inv,8,ch,true,0)==WorkshopLedger.Trade.INVALID&&TradeBatch.parse("buy_scrap_999")==null,"Invalid quantity rejected");
        h.assertTrue(l.linkReceipts(a).size()==3&&l.linkReceipts(a).getLast().credits()==25&&l.linkReceipts(a).getLast().detail().contains("×5"),"One receipt per completed batch");
        h.assertTrue(l.credits(b)==0&&l.linkReceipts(b).isEmpty()&&l.profession(a,WorkshopLedger.Profession.LOGISTICS).xp()==0,"Private account and no trade XP");
        var batch=TradeBatch.parse("sell_scrap_3");
        h.assertTrue(batch!=null&&batch.quote(l,a,inv,8).enabled()&&batch.price()==18,"Live quote matches settlement");
        LogUtils.getLogger().info("CV_GT_PASS district_retail_batches");h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void workshopMarket(GameTestHelper h){
        var ledger=new WorkshopLedger();var inv=new SimpleContainer(36);UUID worker=UUID.randomUUID(),other=UUID.randomUUID();
        var ch=WorkshopContent.SCRAP.get();var el=WorkshopContent.ELECTRONICS.get();var ration=WorkshopContent.RATION.get();
        h.assertTrue(ledger.buyRation(worker,inv,36)==WorkshopLedger.Trade.NO_FUNDS,"Zero credit player cannot buy");
        inv.setItem(0,new ItemStack(ch,4));inv.setItem(1,new ItemStack(el,1));
        h.assertTrue(ledger.accept(worker)==WorkshopLedger.Result.ACCEPTED&&ledger.deliver(worker,inv,36)==WorkshopLedger.Result.DELIVERED,"Earn 70 with real materials");
        h.assertTrue(ledger.sell(worker,inv,36,ch)==WorkshopLedger.Trade.SOLD,"Sell surplus scrap for six credits");
        h.assertTrue(ledger.credits(worker)==76&&ledger.merchantBudget()==394&&ledger.merchantScrap()==7,"Conservation of credits and goods");
        h.assertTrue(ledger.sell(worker,inv,36,ch)==WorkshopLedger.Trade.NO_STOCK,"Cannot sell same scrap twice");
        h.assertTrue(ledger.buyRation(other,inv,36)==WorkshopLedger.Trade.NO_FUNDS,"Another account cannot spend worker's credits");
        var full=new SimpleContainer(36);for(int i=0;i<36;i++)full.setItem(i,new ItemStack(Items.STONE,64));
        h.assertTrue(ledger.buyRation(worker,full,36)==WorkshopLedger.Trade.FULL&&ledger.credits(worker)==76&&ledger.rations()==20,"Full inventory cannot charge or remove stock");
        h.assertTrue(ledger.buyRation(worker,inv,36)==WorkshopLedger.Trade.BOUGHT,"Purchase usable ration");
        h.assertTrue(ledger.credits(worker)==71&&ledger.foodBudget()==105&&ledger.rations()==19&&InventoryOps.count(inv,36,ration)==1,"Exact food sale accounting");
        h.assertTrue(ledger.sell(worker,inv,36,ration)==WorkshopLedger.Trade.INVALID,"Food cannot be sold to material merchant");
        ledger=WorkshopLedger.load(ledger.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(ledger.credits(worker)==71&&ledger.merchantBudget()==394&&ledger.merchantScrap()==7&&ledger.foodBudget()==105&&ledger.rations()==19,"Merchant state round-trip");
        inv.setItem(0,new ItemStack(ch,64));
        for(int i=7;i<30;i++)h.assertTrue(ledger.sell(worker,inv,36,ch)==WorkshopLedger.Trade.SOLD,"Merchant accepts until capacity");
        h.assertTrue(ledger.sell(worker,inv,36,ch)==WorkshopLedger.Trade.FULL&&ledger.merchantScrap()==30&&InventoryOps.count(inv,36,ch)==41,"Storage cap preserves unsold stock");
        LogUtils.getLogger().info("CV_GT_PASS workshop_market");h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void workshopCrafting(GameTestHelper h){
        var level=h.getLevel();
        var ch=WorkshopContent.SCRAP.get();var el=WorkshopContent.ELECTRONICS.get();var kit=WorkshopContent.REPAIR_KIT.get();
        var input=net.minecraft.world.item.crafting.CraftingInput.of(3,1,java.util.List.of(new ItemStack(ch),new ItemStack(ch),new ItemStack(el)));
        var recipe=level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,input,level);
        h.assertTrue(recipe.isPresent(),"Native recipe must be registered and match exact components");
        var output=recipe.get().value().assemble(input,level.registryAccess());
        h.assertTrue(output.is(kit)&&output.getCount()==1,"Exactly one kit output");
        var wrong=net.minecraft.world.item.crafting.CraftingInput.of(3,1,java.util.List.of(new ItemStack(ch),new ItemStack(ch),new ItemStack(Items.REDSTONE)));
        var incorrect=level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,wrong,level);
        h.assertTrue(incorrect.isEmpty()||!incorrect.get().value().assemble(wrong,level.registryAccess()).is(kit),"Vanilla redstone is not an electronics substitute");
        var inv=new SimpleContainer(36);inv.setItem(0,output);var ledger=new WorkshopLedger();UUID worker=UUID.randomUUID();
        h.assertTrue(ledger.sell(worker,inv,36,kit)==WorkshopLedger.Trade.SOLD&&ledger.credits(worker)==32&&ledger.merchantKits()==3&&ledger.merchantBudget()==368,"Crafted kit enters finite market");
        LogUtils.getLogger().info("CV_GT_PASS workshop_crafting");h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void workshopProduction(GameTestHelper h){
        var ledger=new WorkshopLedger();var inv=new SimpleContainer(36);UUID worker=UUID.randomUUID();
        inv.setItem(0,new ItemStack(WorkshopContent.SCRAP.get(),4));
        inv.setItem(1,new ItemStack(WorkshopContent.ELECTRONICS.get(),1));
        h.assertTrue(ledger.accept(worker)==WorkshopLedger.Result.ACCEPTED&&ledger.deliver(worker,inv,36)==WorkshopLedger.Result.DELIVERED,"Complete contract before production");
        h.assertTrue(ledger.trust(worker)==0&&ledger.credits(worker)==70,"Legacy pay without emergency trust");
        h.assertTrue(ledger.deliver(worker,inv,36)==WorkshopLedger.Result.NO_CONTRACT&&ledger.trust(worker)==0,"Duplicate cannot grant trust");
        for(int i=0;i<6000;i++)ledger.advance(false,true);
        h.assertTrue(ledger.activeTicks()==0&&ledger.workshopKits()==0,"No offline production");
        for(int i=0;i<5999;i++)ledger.advance(true,true);
        h.assertTrue(ledger.workshopKits()==0&&ledger.scrap()==7,"No premature phase production");
        ledger.advance(true,true);
        h.assertTrue(ledger.scrap()==7&&ledger.electronics()==3&&ledger.workshopKits()==0,"Clock alone cannot produce");
        h.assertTrue(ledger.produceOne()&&ledger.produceOne()&&!ledger.produceOne(),"Two morning kits maximum");
        h.assertTrue(ledger.scrap()==3&&ledger.electronics()==1&&ledger.workshopKits()==2,"Morning consumes exact inputs");
        h.assertTrue(ledger.available(),"Consumption creates new supply demand");
        ledger=WorkshopLedger.load(ledger.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(ledger.activeTicks()==6000&&ledger.trust(worker)==0&&ledger.workshopKits()==2,"Clock, stock and trust persist");
        for(int i=0;i<6000;i++)ledger.advance(true,true);
        h.assertTrue(ledger.workshopKits()==2&&ledger.merchantKits()==2,"No goods teleport at phase boundary");
        h.assertTrue(ledger.produceOne()&&!ledger.produceOne(),"Afternoon limited by resources");
        h.assertTrue(ledger.loadKits()&&ledger.carrierKits()==2&&ledger.merchantKits()==2,"Loading creates exclusive transit lot, not sale");
        h.assertTrue(ledger.deliverKits()&&!ledger.deliverKits(),"Deliver lot once");
        h.assertTrue(ledger.scrap()==1&&ledger.electronics()==0&&ledger.workshopKits()==1,"Afternoon production and delivery conserve materials");
        h.assertTrue(ledger.merchantKits()==4&&ledger.merchantBudget()==336&&ledger.workshopFunds()==64,"Transport transfers stock and payment once");
        for(int i=0;i<12000;i++)ledger.advance(true,true);
        // Export 3 kits for 96, 1 electronics for 18, 1 scrap for 6, exactly cap 120.
        h.assertTrue(ledger.merchantKits()==1&&ledger.merchantElectronics()==2&&ledger.merchantScrap()==5&&ledger.merchantBudget()==456,"Bounded external exports preserve minimum inventory");
        h.assertTrue(ledger.budget()==600&&ledger.rations()==30&&ledger.foodBudget()==70&&ledger.activeTicks()==24000,"Daily grants and paid ration imports");
        ledger.advance(true,true);
        h.assertTrue(ledger.merchantBudget()==456&&ledger.rations()==30,"No repeated day boundary");
        LogUtils.getLogger().info("CV_GT_PASS workshop_production");h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void workshopContractExpiry(GameTestHelper h){
        var ledger=new WorkshopLedger();UUID worker=UUID.randomUUID(),other=UUID.randomUUID();
        h.assertTrue(ledger.accept(worker)==WorkshopLedger.Result.ACCEPTED,"Initial reservation");
        for(int i=0;i<11999;i++)ledger.advance(true,true);
        h.assertTrue(worker.equals(ledger.owner())&&ledger.contractTicks()==11999,"Not expired early");
        for(int i=0;i<200;i++)ledger.advance(false,true);
        for(int i=0;i<200;i++)ledger.advance(true,false);
        h.assertTrue(worker.equals(ledger.owner())&&ledger.contractTicks()==11999,"Deadline pauses without district activity or owner online");
        ledger=WorkshopLedger.load(ledger.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(ledger.contractTicks()==11999,"Remaining deadline persisted");
        ledger.advance(true,true);
        h.assertTrue(ledger.owner()==null&&ledger.contractTicks()==0&&ledger.credits(worker)==0&&ledger.budget()==600,"Expiry releases reservation without payment or material loss");
        h.assertTrue(ledger.accept(other)==WorkshopLedger.Result.ACCEPTED,"Another worker can take available contract");
        LogUtils.getLogger().info("CV_GT_PASS workshop_contract_expiry");h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=1800)
    public static void workshopWorkerCycle(GameTestHelper h){
        var level=h.getLevel();var ledger=new WorkshopLedger();
        java.util.function.BiFunction<Integer,Integer,BlockPos> p=(x,z)->h.absolutePos(new BlockPos(x,2,z));
        var roles=new WorkerNpc.Role[]{WorkerNpc.Role.SIMA,WorkerNpc.Role.ROOK,WorkerNpc.Role.TARO,WorkerNpc.Role.NELA,WorkerNpc.Role.IVO};
        var homes=new java.util.EnumMap<WorkerNpc.Role,BlockPos>(WorkerNpc.Role.class);
        var workers=new java.util.ArrayList<WorkerNpc>();
        for(int i=0;i<roles.length;i++){
            homes.put(roles[i],p.apply(1+i*2,9));
            var w=h.spawn(Cyberspace.WORKER.get(),new BlockPos(1+i*2,2,9));w.assign(roles[i]);workers.add(w);
        }
        var g=new WorkerCycle.Layout(p.apply(0,0),p.apply(2,2),p.apply(2,3),p.apply(4,3),p.apply(7,2),p.apply(7,4),p.apply(9,6),p.apply(8,6),p.apply(10,8),homes);
        level.setBlockAndUpdate(g.node(),WorkshopContent.ELECTRONICS_NODE.get().defaultBlockState());
        // An actual obstacle in the transport route. No fixture teleport after spawn.
        for(int z=4;z<=7;z++)for(int y=2;y<=4;y++)h.setBlock(5,y,z,net.minecraft.world.level.block.Blocks.STONE_BRICKS);
        for(int t=1;t<=1600;t++){
            final int now=t;
            h.runAfterDelay(t,()->{
                if(now==20){
                    h.assertTrue(ledger.workshopKits()==0&&ledger.merchantKits()==2,"No work in rest phase");
                    for(int i=0;i<WorkshopLedger.PHASE;i++)ledger.advance(true,false);
                    h.assertTrue(ledger.workshopKits()==0,"No production without physical workers");
                }
                if(now==700){
                    h.assertTrue(ledger.workshopKits()==2&&ledger.scrap()==0,"Taro physically reached work and made exactly two kits");
                    h.assertTrue(ledger.electronics()==1&&ledger.collectorCargo()==0&&ledger.depotElectronics()==0&&ledger.carrierElectronics()==0,"Sima recovered one electronic and Rook delivered it");
                    h.assertTrue(level.getBlockState(g.node()).getValue(RecoveryNodeBlock.DEPLETED),"NPC uses actual shared node");
                    h.assertTrue(WorkerCycle.at(workers.get(WorkerNpc.Role.NELA.ordinal()),g.merchant()),"Nela physically at merchant station");
                    while(ledger.phase()!=2)ledger.advance(true,false);
                    h.assertTrue(ledger.merchantKits()==2,"No abstract transfer at afternoon boundary");
                }
                if(now==1200){
                    h.assertTrue(ledger.merchantKits()==4&&ledger.workshopKits()==0&&ledger.carrierKits()==0,"Rook physically delivers kits to Nela");
                    h.assertTrue(ledger.merchantBudget()==336&&ledger.workshopFunds()==64,"Merchant pays workshop exact amount");
                    while(ledger.phase()!=3)ledger.advance(true,false);
                }
                ledger.advance(true,false);WorkerCycle.step(level,ledger,g,workers,true);
                if(now==1600){
                    for(var w:workers)h.assertTrue(WorkerCycle.at(w,homes.get(w.role())),"Worker must return home: "+w.role());
                    h.assertTrue(h.getBlockState(new BlockPos(5,2,5)).is(net.minecraft.world.level.block.Blocks.STONE_BRICKS),"Workers never break the obstacle");
                    LogUtils.getLogger().info("CV_GT_PASS workshop_worker_cycle");h.succeed();
                }
            });
        }
    }
    @GameTest(template="lab_flat",timeoutTicks=200)
    public static void workshopWorkerAbsence(GameTestHelper h){
        var ledger=new WorkshopLedger();
        for(int i=0;i<WorkshopLedger.PHASE;i++)ledger.advance(true,false);
        var g=WorkerCycle.Layout.real();
        for(int i=0;i<120;i++){ledger.advance(true,false);WorkerCycle.step(h.getLevel(),ledger,g,java.util.List.of(),true);}
        h.assertTrue(ledger.workshopKits()==0&&ledger.scrap()==4&&ledger.electronics()==2,"No mechanic means no production");
        h.assertTrue(ledger.merchantKits()==2&&ledger.workshopFunds()==0,"No transporter means no trade");
        h.assertTrue(ledger.collectorCargo()==0&&ledger.depotElectronics()==0,"No collector means no resources");
        LogUtils.getLogger().info("CV_GT_PASS workshop_worker_absence");h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void workshopScrapSupply(GameTestHelper h){
        var ledger=new WorkshopLedger();var level=h.getLevel();
        for(int i=0;i<WorkshopLedger.PHASE;i++)ledger.advance(true,false);
        var node=WorkshopContent.SCRAP_NODE.get();var inv=new SimpleContainer(1);
        var p=h.absolutePos(new BlockPos(2,2,3));level.setBlockAndUpdate(p,node.defaultBlockState());
        h.assertTrue(ledger.canCollectScrap()&&node.extract(level,p,inv,1)==RecoveryNodeBlock.Result.EXTRACTED,"Physical scrap recovery");
        ledger.recordScrap();
        h.assertTrue(ledger.collectorScrap()==2&&ledger.depotScrap()==0&&ledger.scrap()==4,"Cargo not duplicated");
        h.assertTrue(ledger.depositScrap()&&ledger.loadScrap(),"Move recovered scrap to carrier");
        h.assertTrue(ledger.collectorScrap()==0&&ledger.depotScrap()==0&&ledger.carrierScrap()==2&&ledger.scrap()==4,"Exclusive in-transit lot");
        ledger.bindMap();
        ledger=WorkshopLedger.load(ledger.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
        h.assertTrue(ledger.mapBound()&&ledger.carrierScrap()==2,"Map and cargo persist");
        h.assertTrue(ledger.deliverScrap()&&!ledger.deliverScrap()&&ledger.scrap()==6&&ledger.carrierScrap()==0,"Deliver exactly once");
        LogUtils.getLogger().info("CV_GT_PASS workshop_scrap_supply");h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void workshopFixerOffers(GameTestHelper h){
        var l=new WorkshopLedger();l.bindMap();var player=UUID.randomUUID();
        h.assertTrue(!l.publishOffer()&&l.accept(player)==WorkshopLedger.Result.NO_DEMAND,"No new work in rest phase");
        for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(l.accept(player)==WorkshopLedger.Result.NO_DEMAND,"Demand alone does not publish a contract");
        h.assertTrue(l.publishOffer()&&l.published()&&!l.publishOffer(),"One published offer reserves capacity");
        var contacts=new LinkPersonalData();contacts.discover(player,LinkPersonalData.Contact.TARO,true);contacts.discover(player,LinkPersonalData.Contact.MARA,true);
        var replies=new LinkReplies();var inbox=new LinkInboxData();
        var firstOffer=DistrictInboxService.reachableNotices(l,contacts,player).stream().filter(n->n.channel()==LinkInboxData.Channel.FIXER_OFFER).findFirst().orElseThrow();
        var firstRow=FixerDesk.supplyRows(l,player,l.supplyPriority(),null,0).getFirst();
        h.assertTrue(inbox.observe(player,firstOffer)&&replies.choose(l,contacts,player,firstOffer.channel(),firstOffer.key(),LinkReplies.Choice.INTERESTED)==LinkReplies.Result.OK,"Original offer interest");
        inbox.read(player,firstOffer);
        long sameTick=l.activeTicks(),sameDeadline=l.supplyOfferDeadline();
        l.closeOffer();h.assertTrue(l.publishOffer()&&l.activeTicks()==sameTick&&l.supplyOfferDeadline()==sameDeadline,"Same-tick republication");
        var newOffer=DistrictInboxService.reachableNotices(l,contacts,player).stream().filter(n->n.channel()==LinkInboxData.Channel.FIXER_OFFER).findFirst().orElseThrow();
        h.assertTrue(!newOffer.key().equals(firstOffer.key())&&inbox.observe(player,newOffer)&&replies.reply(player,newOffer)==null
            &&replies.choose(l,contacts,player,firstOffer.channel(),firstOffer.key(),LinkReplies.Choice.LATER)==LinkReplies.Result.STALE,"New offer is unread and rejects obsolete interest");
        h.assertTrue(FixerDesk.resolve(FixerDesk.supplyRows(l,player,l.supplyPriority(),null,0),firstRow.id(),firstRow.key())==null,"Obsolete service quote rejected");
        l=WorkshopLedger.load(l.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(l.supplyOfferKey().equals(newOffer.key()),"Published identity survives restart");
        h.assertTrue(l.published()&&l.accept(player)==WorkshopLedger.Result.ACCEPTED&&!l.published(),"Persisted offer can be accepted once");
        h.assertTrue(l.accept(UUID.randomUUID())==WorkshopLedger.Result.BUSY,"Cannot double reserve");
        h.assertTrue(l.cancel(player)==WorkshopLedger.Result.CANCELLED&&l.publishOffer(),"Cancellation releases offer capacity");
        for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(!l.published()&&l.accept(player)==WorkshopLedger.Result.NO_DEMAND,"Unaccepted offer expires");
        h.assertTrue(l.publishOffer()&&l.accept(player)==WorkshopLedger.Result.ACCEPTED,"Afternoon offer");
        for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        var inv=new SimpleContainer(36);inv.setItem(0,new ItemStack(WorkshopContent.SCRAP.get(),3));inv.setItem(1,new ItemStack(WorkshopContent.ELECTRONICS.get(),1));
        h.assertTrue(l.deliver(player,inv,36)==WorkshopLedger.Result.DELIVERED&&l.credits(player)==103&&l.trust(player)==0,"Existing contract can settle at night");
        h.assertTrue(l.linkReceipts(player).getLast().kind()==LinkReceipts.Kind.SUPPLY_WORKSHOP&&l.linkReceipts(player).getLast().notice().sender().equals("Taro"),"Ordinary workshop supply receipt names Taro");
        h.assertTrue(!l.publishOffer()&&!l.published(),"No nighttime publication");
        LogUtils.getLogger().info("CV_GT_PASS workshop_fixer_offers");h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void workshopRetail(GameTestHelper h){
        var l=new WorkshopLedger();var player=UUID.randomUUID();var inv=new SimpleContainer(36);
        var ch=WorkshopContent.SCRAP.get();var el=WorkshopContent.ELECTRONICS.get();var ki=WorkshopContent.REPAIR_KIT.get();
        h.assertTrue(l.buyMaterial(player,inv,36,ch)==WorkshopLedger.Trade.NO_FUNDS,"Zero balance cannot buy");
        inv.setItem(0,new ItemStack(ch,3));inv.setItem(1,new ItemStack(el));
        h.assertTrue(l.accept(player)==WorkshopLedger.Result.ACCEPTED&&l.deliver(player,inv,36)==WorkshopLedger.Result.DELIVERED,"Earn funds");
        h.assertTrue(l.buyMaterial(player,inv,36,ki)==WorkshopLedger.Trade.BOUGHT&&l.credits(player)==15&&l.merchantBudget()==455&&l.merchantKits()==1,"Buy exact kit at retail");
        h.assertTrue(l.sell(player,inv,36,ki)==WorkshopLedger.Trade.SOLD&&l.credits(player)==47&&l.merchantKits()==2&&l.merchantBudget()==423,"Round trip cannot create credits");
        h.assertTrue(l.buyMaterial(player,inv,36,el)==WorkshopLedger.Trade.BOUGHT&&l.credits(player)==19&&l.merchantElectronics()==2,"Buy electronics");
        h.assertTrue(l.buyRation(player,inv,36)==WorkshopLedger.Trade.BOUGHT&&l.sellRation(player,inv,36)==WorkshopLedger.Trade.SOLD,"Food buy and sell");
        h.assertTrue(l.credits(player)==16&&l.rations()==20&&l.foodBudget()==103,"Food round trip costs three credits");
        var full=new SimpleContainer(36);for(int i=0;i<36;i++)full.setItem(i,new ItemStack(Items.STONE,64));
        h.assertTrue(l.buyMaterial(player,full,36,ch)==WorkshopLedger.Trade.FULL&&l.credits(player)==16&&l.merchantScrap()==6,"Full inventory does not debit");
        LogUtils.getLogger().info("CV_GT_PASS workshop_retail");h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void workshopCombinedCargo(GameTestHelper h){
        var l=new WorkshopLedger();l.bindMap();
        for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(l.publishOffer(),"Initial demand reserved");
        l.recordScrap();l.depositScrap();l.recordCollection();l.depositCollection();
        h.assertTrue(l.loadSupplies()&&l.carrierScrap()==2&&l.carrierElectronics()==1,"One exclusive mixed cargo");
        h.assertTrue(l.scrap()==4&&l.electronics()==2&&l.depotScrap()==0&&l.depotElectronics()==0,"Loading is not delivery");
        h.assertTrue(!l.loadSupplies(),"Cannot load twice");
        l=WorkshopLedger.load(l.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(l.deliverSupplies()&&!l.deliverSupplies(),"Mixed cargo delivers once after reload");
        h.assertTrue(l.scrap()==6&&l.electronics()==3&&!l.available()&&l.published(),"Demand filled, but previous reservation remains");
        UUID p=UUID.randomUUID();
        h.assertTrue(l.accept(p)==WorkshopLedger.Result.ACCEPTED,"Published offer remains valid after new NPC supplies");
        var inv=new SimpleContainer(36);inv.setItem(0,new ItemStack(WorkshopContent.SCRAP.get(),3));inv.setItem(1,new ItemStack(WorkshopContent.ELECTRONICS.get(),1));
        h.assertTrue(l.deliver(p,inv,36)==WorkshopLedger.Result.DELIVERED&&l.scrap()==9&&l.electronics()==4&&l.credits(p)==103&&l.trust(p)==0,"Reservation fits alongside NPC cargo");
        LogUtils.getLogger().info("CV_GT_PASS workshop_combined_cargo");h.succeed();
    }


    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtRecoveryReservation(GameTestHelper h){
        var level=h.getLevel();var pos=h.absolutePos(new BlockPos(2,2,3));var node=WorkshopContent.SCRAP_NODE.get();
        level.setBlockAndUpdate(pos,node.defaultBlockState());
        var a=java.util.UUID.randomUUID();var b=java.util.UUID.randomUUID();var bag=new SimpleContainer(1);
        var emptyLock=new RecoveryWork.ToolLock(0,ItemStack.EMPTY);
        h.assertTrue(emptyLock.matches(0,ItemStack.EMPTY)&&!emptyLock.matches(1,ItemStack.EMPTY),"Empty-hand extraction cannot move to another empty hotbar slot");
        var wrench=new ItemStack(WorkshopContent.RECOVERY_WRENCH.get());
        var toolLock=new RecoveryWork.ToolLock(2,wrench);
        h.assertTrue(toolLock.matches(2,wrench)&&!toolLock.matches(3,wrench)&&!toolLock.matches(2,wrench.copy()),"Extraction requires the exact tool instance and slot");
        h.assertTrue(RecoveryWork.reserve(a,level,pos,node,0,40),"One player reserves node");
        h.assertTrue(!RecoveryWork.reserve(b,level,pos,node,0,40),"Second player cannot reserve same node");
        h.assertTrue(node.extract(level,pos,bag,1)==RecoveryNodeBlock.Result.BUSY&&bag.isEmpty(),"NPC cannot take reserved lot");
        RecoveryWork.release(a);
        h.assertTrue(node.extract(level,pos,bag,1)==RecoveryNodeBlock.Result.EXTRACTED&&bag.getItem(0).getCount()==2,"One physical lot after release");
        h.assertTrue(node.extract(level,pos,new SimpleContainer(1),1)==RecoveryNodeBlock.Result.DEPLETED,"No duplicated lot");
        h.assertTrue(DistrictProtection.restricted(true,new BlockPos(48,65,96),false),"Mapped public environment protected");
        h.assertTrue(!DistrictProtection.restricted(false,new BlockPos(48,65,96),false)&&!DistrictProtection.restricted(true,new BlockPos(48,65,96),true)&&!DistrictProtection.restricted(true,new BlockPos(96,65,96),false),"Unbound, admin and outside not blocked");
        LogUtils.getLogger().info("CV_GT_PASS district_recovery_reservation");h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtClinicEconomy(GameTestHelper h){
        var l=new WorkshopLedger();var p=UUID.randomUUID();var q=UUID.randomUUID();
        var empty=dev.cyberspace.cyberware.Cyberware.Profile.empty();
        var legacy=empty.install("cortex_civil").profile();
        h.assertTrue(l.implantProfile(p,legacy).equals(legacy),"Legacy imported once");
        h.assertTrue(l.implantProfile(p,empty).equals(legacy),"Canonical ledger ignores stale legacy");
        l.bindMap();l.setClinicStation(new BlockPos(50,65,105));
        h.assertTrue(l.fabricateImplant("arm_r1")==WorkshopLedger.Clinic.CLOSED,"No fabrication while closed");
        for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(l.fabricateImplant("arm_r1")==WorkshopLedger.Clinic.OK&&l.scrap()==2&&l.electronics()==1&&l.clinicStock("arm_r1")==1,"Real manufacturing consumes workshop stock");
        h.assertTrue(l.fabricateImplant("eye_scrap")==WorkshopLedger.Clinic.OK&&l.fabricateImplant("leg_r1")==WorkshopLedger.Clinic.NO_MATERIALS,"Finite materials");
        h.assertTrue(l.operate(q,"arm_r1",null,0,0)==WorkshopLedger.Clinic.NO_FUNDS&&l.clinicStock("arm_r1")==1,"Insufficient funds leaves stock");
        var bag=new SimpleContainer(36);bag.setItem(0,new ItemStack(WorkshopContent.ELECTRONICS.get(),10));
        for(int i=0;i<10;i++)h.assertTrue(l.sell(p,bag,36,WorkshopContent.ELECTRONICS.get())==WorkshopLedger.Trade.SOLD,"Earn credits");
        h.assertTrue(l.operate(p,"arm_r1",null,0,0)==WorkshopLedger.Clinic.STALE,"Reject stale revision");
        h.assertTrue(l.operate(p,"arm_r1",null,legacy.revision(),0)==WorkshopLedger.Clinic.OK,"Install via clinic");
        var installed=l.implantProfile(p,empty);
        h.assertTrue(installed.installed().containsValue("arm_r1")&&l.credits(p)==90&&l.clinicFunds()==90&&l.clinicStock("arm_r1")==0,"Money, stock and profile move together");
        h.assertTrue(l.operate(p,"arm_r1",null,legacy.revision(),0)==WorkshopLedger.Clinic.STALE,"Duplicate request cannot debit");
        h.assertTrue(l.operate(p,"eye_scrap",null,installed.revision(),0)==WorkshopLedger.Clinic.NO_FUNDS,"No debit when too expensive");
        var saved=WorkshopLedger.load(l.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(saved.implantProfile(p,empty).equals(installed)&&saved.clinicFunds()==90&&saved.clinicStock("arm_r1")==0,"One snapshot persists all transaction state");
        h.assertTrue(saved.operate(p,null,dev.cyberspace.cyberware.Cyberware.Slot.ARM_RIGHT,installed.revision(),0)==WorkshopLedger.Clinic.OK&&saved.credits(p)==75&&saved.clinicFunds()==105,"Paid removal");
        h.assertTrue(saved.implantProfile(p,legacy).installed().size()==1&&saved.clinicStock("arm_r1")==0,"Removed piece cannot resurrect or mint stock");
        LogUtils.getLogger().info("CV_GT_PASS district_clinic_economy");h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtClinicalApprenticeship(GameTestHelper h){
        var l=new WorkshopLedger();l.bindMap();l.setClinicStation(new BlockPos(40,65,84));for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        var a=UUID.randomUUID();var b=UUID.randomUUID();var bag=new SimpleContainer(4);
        h.assertTrue(!l.clinicalQualified(a,"arm_r1")&&l.completeClinicalPractice(a,"arm_r1",bag,4)==WorkshopLedger.Clinic.NO_MATERIALS,"Practice requires actual personal material");
        bag.setItem(0,new ItemStack(WorkshopContent.SCRAP.get(),4));bag.setItem(1,new ItemStack(WorkshopContent.ELECTRONICS.get(),2));
        h.assertTrue(l.completeClinicalPractice(a,"arm_r1",bag,4)==WorkshopLedger.Clinic.OK&&l.clinicStock("arm_r1")==1&&l.clinicalPractice(a)==1&&!l.clinicalQualified(a,"arm_r1"),"One real donated implant");
        h.assertTrue(l.completeClinicalPractice(a,"arm_r1",bag,4)==WorkshopLedger.Clinic.OCCUPIED&&l.completeClinicalPractice(a,"os_deck",bag,4)==WorkshopLedger.Clinic.UNKNOWN,"No repeat or advanced fabrication");
        h.assertTrue(l.completeClinicalPractice(a,"eye_scrap",bag,4)==WorkshopLedger.Clinic.OK&&l.clinicStock("eye_scrap")==1&&l.clinicalQualified(a,"leg_r1")&&l.profession(a,WorkshopLedger.Profession.RIPPERDOC).level()==1&&!l.clinicalQualified(a,"os_deck")&&!l.clinicalQualified(b,"arm_r1"),"Distinct training, rank and privacy");
        h.assertTrue(InventoryOps.count(bag,4,WorkshopContent.SCRAP.get())==0&&InventoryOps.count(bag,4,WorkshopContent.ELECTRONICS.get())==0&&l.profession(a,WorkshopLedger.Profession.RIPPERDOC).xp()==30&&l.credits(a)==0,"Stock and XP not free credits");
        var reg=h.getLevel().registryAccess();l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);
        h.assertTrue(l.clinicalPractice(a)==2&&l.clinicalQualified(a,"arm_r1")&&!l.clinicalQualified(b,"arm_r1"),"Persistent accreditation");
        // More trainees than storage spaces can still obtain their distinct accreditations.
        var fullTag=l.save(new CompoundTag(),reg);var stockTag=fullTag.getCompound("ClinicStock");
        stockTag.putInt("arm_r1",2);stockTag.putInt("eye_scrap",2);fullTag.put("ClinicStock",stockTag);
        var full=WorkshopLedger.load(fullTag,reg);var training=new SimpleContainer(4);
        training.setItem(0,new ItemStack(WorkshopContent.SCRAP.get(),2));training.setItem(1,new ItemStack(WorkshopContent.ELECTRONICS.get(),1));
        h.assertTrue(full.clinicStock("arm_r1")==2&&full.completeClinicalPractice(b,"arm_r1",training,4)==WorkshopLedger.Clinic.OK
            &&full.completeClinicalPractice(b,"eye_scrap",training,4)==WorkshopLedger.Clinic.OK&&full.clinicalQualified(b,"arm_r1")
            &&full.clinicStock("arm_r1")==2&&full.clinicStock("eye_scrap")==2&&training.getItem(0).getCount()==2&&training.getItem(1).getCount()==1
            &&full.completeClinicalPractice(b,"arm_r1",training,4)==WorkshopLedger.Clinic.OCCUPIED,"Full stock allows one-time reversible training without creating items");
        LogUtils.getLogger().info("CV_GT_PASS district_clinical_apprenticeship");h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtClinicalTreatment(GameTestHelper h){
        var l=new WorkshopLedger();l.bindMap();l.setClinicStation(new BlockPos(40,65,84));
        for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        var a=UUID.randomUUID();var b=UUID.randomUUID();var other=UUID.randomUUID();
        var empty=dev.cyberspace.cyberware.Cyberware.Profile.empty();
        h.assertTrue(l.fabricateImplant("arm_r1")==WorkshopLedger.Clinic.OK,"Actual fabricated stock");
        var bag=new SimpleContainer(36);bag.setItem(0,new ItemStack(WorkshopContent.ELECTRONICS.get(),10));
        for(int i=0;i<10;i++)h.assertTrue(l.sell(a,bag,36,WorkshopContent.ELECTRONICS.get())==WorkshopLedger.Trade.SOLD,"Fund patient with actual inventory");
        h.assertTrue(l.treat(a,a,"arm_r1",0)==WorkshopLedger.Clinic.SELF_SERVICE&&l.treat(b,a,"arm_r1",0)==WorkshopLedger.Clinic.NO_CONSENT,"No self payment or unsolicited treatment");
        h.assertTrue(l.consent(a,b,"arm_r1",0,0)==WorkshopLedger.Clinic.OK,"Patient explicitly authorizes");
        h.assertTrue(l.treat(other,a,"arm_r1",1)==WorkshopLedger.Clinic.NO_CONSENT&&l.treat(b,a,"eye_scrap",1)==WorkshopLedger.Clinic.NO_CONSENT,"Consent bound to exact operator and implant");
        h.assertTrue(l.treat(b,a,"arm_r1",600)==WorkshopLedger.Clinic.NO_CONSENT,"Consent expires");
        l.consent(a,b,"arm_r1",0,601);l.revokeConsent(a);
        h.assertTrue(l.treat(b,a,"arm_r1",601)==WorkshopLedger.Clinic.NO_CONSENT,"Revocation");
        l.consent(a,b,"arm_r1",0,602);
        var reg=h.getLevel().registryAccess();l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);
        h.assertTrue(l.treat(b,a,"arm_r1",602)==WorkshopLedger.Clinic.NO_CONSENT,"Restart revokes consent");
        l.consent(a,b,"arm_r1",0,603);
        var first=l.clinicalConsent(a,603);
        l.consent(a,b,"arm_r1",0,604);var current=l.clinicalConsent(a,604);
        h.assertTrue(!first.token().equals(current.token())&&l.treat(b,a,"arm_r1",604,first.token())==WorkshopLedger.Clinic.NO_CONSENT,"Stale UI action cannot spend renewed consent");
        h.assertTrue(l.treat(b,a,"arm_r1",604,current.token())==WorkshopLedger.Clinic.OK,"Consented treatment succeeds");
        h.assertTrue(l.treat(b,a,"arm_r1",604)==WorkshopLedger.Clinic.NO_CONSENT&&l.clinicStock("arm_r1")==0&&l.credits(a)==90&&l.credits(b)==18&&l.clinicFunds()==72,"Exact single settlement, fee conserved");
        var skill=WorkshopLedger.Profession.RIPPERDOC;
        h.assertTrue(l.implantProfile(a,empty).installed().containsValue("arm_r1")&&l.implantProfile(b,empty).installed().isEmpty(),"Only patient receives implant");
        h.assertTrue(l.profession(b,skill).xp()==12&&l.profession(a,skill).xp()==0&&l.profession(other,skill).xp()==0,"Only successful operator earns independent practice");
        h.assertTrue(l.linkReceipts(b).size()==1&&l.linkReceipts(b).getFirst().kind()==LinkReceipts.Kind.CLINIC_SERVICE&&l.linkReceipts(b).getFirst().credits()==18,"Operator receipt");
        l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);
        h.assertTrue(l.profession(b,skill).xp()==12&&l.credits(b)==18&&l.linkReceipts(b).size()==1,"Ledger persists");
        l.awardProfession(b,skill,228);l.awardProfession(b,skill,40);
        h.assertTrue(l.profession(b,skill).xp()==250&&l.profession(b,WorkshopLedger.Profession.MECHANIC).xp()==0&&l.claimUniform(b,skill,new SimpleContainer(1),1)==WorkshopLedger.UniformResult.LOCKED,"Daily cap and no premature rewards");
        l.consent(other,b,"arm_r1",0,605);l.revokeParticipant(b);
        h.assertTrue(l.clinicalConsent(other,605)==null,"Operator logout invalidates patient authorization");
        var sample=new ClinicalCollaborationNet.View(true,true,"arm_r1","Brazo",90,"","",java.util.List.of(new ClinicalCollaborationNet.Row("grant",b.toString(),"Operador","arm_r1","Brazo",90,"0",30,true,"Disponible")));
        h.assertTrue(ClinicalCollaborationNet.View.decode(sample.encode()).equals(sample),"Private collaboration codec");
        LogUtils.getLogger().info("CV_GT_PASS district_clinical_treatment");h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtClinicQuotes(GameTestHelper h){
        var empty=dev.cyberspace.cyberware.Cyberware.Profile.empty();
        var part=dev.cyberspace.cyberware.Cyberware.find("arm_r1").orElseThrow();
        var quote=new dev.cyberspace.cyberware.ClinicView(true,true,120,java.util.Map.of("arm_r1",1));
        h.assertTrue(dev.cyberspace.cyberware.ClinicView.decode(quote.encode()).equals(quote),"Private quote round trip");
        h.assertTrue(quote.allowed(empty,part)&&quote.price(empty,part)==90,"Quote matches installation");
        var installed=empty.install("arm_r1").profile();
        h.assertTrue(quote.allowed(installed,part)&&quote.price(installed,part)==15,"Quote matches removal");
        var occupied=empty.install("arm_r2").profile();
        h.assertTrue(quote.price(occupied,part)==105,"Replacement includes surgery fee");
        h.assertTrue(!new dev.cyberspace.cyberware.ClinicView(true,false,120,java.util.Map.of("arm_r1",1)).allowed(empty,part),"Closed clinic disabled");
        h.assertTrue(!dev.cyberspace.cyberware.ClinicView.absent().allowed(empty,part),"Outside clinic disabled");
        h.assertTrue(!new dev.cyberspace.cyberware.ClinicView(true,true,89,java.util.Map.of("arm_r1",1)).allowed(empty,part),"Cannot afford");
        h.assertTrue(!new dev.cyberspace.cyberware.ClinicView(true,true,120,java.util.Map.of("arm_r1",0)).allowed(empty,part),"No stock");
        try{dev.cyberspace.cyberware.ClinicView.decode("1;120;arm_r1=1;arm_r1=2");throw new AssertionError("Duplicate stock accepted");}catch(IllegalArgumentException ok){}
        var locked=new dev.cyberspace.cyberware.ClinicView(true,true,200,java.util.Map.of("arm_r1",2),java.util.Set.of("arm_r1"));
        h.assertTrue(dev.cyberspace.cyberware.ClinicView.decode(locked.encode()).equals(locked),"Rank gate and real stock round trip");
        h.assertTrue(locked.reason(empty,part)==dev.cyberspace.cyberware.ClinicView.BlockReason.RANK&&locked.stock().get("arm_r1")==2,"Rank distinguished from stock");
        h.assertTrue(locked.allowed(installed,part),"Rank never traps installed part");
        h.assertTrue(new dev.cyberspace.cyberware.ClinicView(true,true,200,java.util.Map.of()).reason(empty,part)==dev.cyberspace.cyberware.ClinicView.BlockReason.NOT_OFFERED,"Unlisted part not confused with stock");
        h.assertTrue(new dev.cyberspace.cyberware.ClinicView(true,true,200,java.util.Map.of()).allowed(installed,part),"Unlisted installed part can be removed");
        LogUtils.getLogger().info("CV_GT_PASS district_clinic_quotes");h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void workshopServiceAdvice(GameTestHelper h){
        var l=new WorkshopLedger();
        h.assertTrue(WorkerNpc.serviceAdvice(WorkerNpc.Role.TARO,l).contains("Cerrado"),"Mechanic reports closure");
        for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(WorkerNpc.serviceAdvice(WorkerNpc.Role.TARO,l).contains("Producción disponible"),"Mechanic reports live production");
        l.recordCollection();l.depositCollection();l.loadSupplies();
        h.assertTrue(WorkerNpc.serviceAdvice(WorkerNpc.Role.ROOK,l).contains("1 EL"),"Carrier reports actual cargo");
        h.assertTrue(l.deliverSupplies(),"Delivery");
        h.assertTrue(WorkerNpc.serviceAdvice(WorkerNpc.Role.ROOK,l).contains("0 EL"),"Advice reflects completed delivery");
        h.assertTrue(l.credits(java.util.UUID.randomUUID())==0,"Advice creates no credits");
        h.assertTrue(WorkerNpc.serviceAdvice(WorkerNpc.Role.VERA,l).contains("05–08"),"Housing information");
        h.assertTrue(WorkerNpc.serviceAdvice(WorkerNpc.Role.ADA,l).contains("No entrega bienes"),"Assistant cannot mint goods");
        LogUtils.getLogger().info("CV_GT_PASS workshop_service_advice");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtHousingLedger(GameTestHelper h){
        var l=new WorkshopLedger();var p=UUID.randomUUID();var other=UUID.randomUUID();
        h.assertTrue(l.rent(p,5)==WorkshopLedger.Housing.NOT_BOUND,"Housing cannot open in legacy workshop");
        l.bindMap();h.assertTrue(l.rent(p,5)==WorkshopLedger.Housing.CLOSED,"Reception hours");
        for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(l.rent(p,4)==WorkshopLedger.Housing.INVALID&&l.rent(p,5)==WorkshopLedger.Housing.NO_FUNDS,"No resident displacement or free rental");
        var moneyReg=h.getLevel().registryAccess();var money=l.save(new net.minecraft.nbt.CompoundTag(),moneyReg);money.getCompound("Balances").putInt(p.toString(),600);l=WorkshopLedger.load(money,moneyReg);
        var bag=new SimpleContainer(36);bag.setItem(0,new ItemStack(WorkshopContent.SCRAP.get(),3));bag.setItem(1,new ItemStack(WorkshopContent.ELECTRONICS.get(),1));
        h.assertTrue(l.publishOffer()&&l.accept(p)==WorkshopLedger.Result.ACCEPTED&&l.deliver(p,bag,36)==WorkshopLedger.Result.DELIVERED,"Earn rent with existing economy");
        h.assertTrue(l.rent(p,5)==WorkshopLedger.Housing.RENTED&&l.credits(p)==103&&l.housingFunds()==600,"Exact transfer, no second money");
        h.assertTrue(l.rent(p,6)==WorkshopLedger.Housing.ALREADY_HOUSED&&l.rent(other,5)==WorkshopLedger.Housing.OCCUPIED,"One tenant and exclusive unit");
        var u=HousingService.unit(5);
        h.assertTrue(HousingService.canUse(l,p,u.storage(),false)&&!HousingService.canUse(l,other,u.storage(),false),"Private container access");
        h.assertTrue(!HousingService.canUse(l,other,HousingService.unit(6).bed(),false),"Unallocated unit locked");
        var saved=WorkshopLedger.load(l.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(saved.home(p)==5&&saved.occupant(5).equals(p)&&saved.credits(p)==103&&saved.housingFunds()==600,"Persistent allocation and credit conservation");
        h.assertTrue(HousingService.unit(5).entrance().equals(new BlockPos(10,75,77))&&HousingService.unit(8).storage().equals(new BlockPos(21,80,68)),"Matches B upper unit contract");
        LogUtils.getLogger().info("CV_GT_PASS district_housing_ledger");h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void workshopDeliveryReservation(GameTestHelper h){
        var l=new WorkshopLedger();var a=UUID.randomUUID();var b=UUID.randomUUID();var id=UUID.randomUUID();
        l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(l.reserveDelivery(id,a,6),"Reserve existing stock");
        h.assertTrue(!l.reserveDelivery(id,b,1)&&!l.reserveDelivery(UUID.randomUUID(),b,1),"No duplicate or oversell");
        h.assertTrue(l.merchantScrap()==6&&l.reservedMerchantScrap()==6&&l.credits(a)==0,"Reservation creates no goods or money");
        h.assertTrue(l.buyMaterial(b,new SimpleContainer(36),36,WorkshopContent.SCRAP.get())==WorkshopLedger.Trade.NO_STOCK,"Retail cannot consume reserved stock");
        l=WorkshopLedger.load(l.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(l.deliveryReservation(id).acceptant().equals(a)&&l.reservedMerchantScrap()==6,"Reservation survives save");
        for(int i=0;i<18000;i++)l.advance(true,false);
        h.assertTrue(l.merchantScrap()==6,"Daily export respects reservation");
        h.assertTrue(!l.cancelDeliveryReservation(id,b)&&l.cancelDeliveryReservation(id,a)&&!l.cancelDeliveryReservation(id,a),"Only owner cancels once");
        h.assertTrue(l.reservedMerchantScrap()==0&&l.merchantScrap()==6,"Cancellation releases stock without minting");
        l=WorkshopLedger.load(l.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(!l.reserveDelivery(id,b,1)&&l.reserveDelivery(UUID.randomUUID(),b,6),"Cancelled identity cannot replay; stock reusable");
        LogUtils.getLogger().info("CV_GT_PASS workshop_delivery_reservation");h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void workshopDeliveryPickup(GameTestHelper h){
        var l=new WorkshopLedger();var a=UUID.randomUUID();var b=UUID.randomUUID();var id=UUID.randomUUID();
        l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(l.reserveDelivery(id,a,4),"Reserve cargo");
        h.assertTrue(!l.pickUpDelivery(id,b,"merchant")&&!l.pickUpDelivery(id,a,"workshop"),"Reject wrong actor and station");
        h.assertTrue(l.pickUpDelivery(id,a,"merchant")&&!l.pickUpDelivery(id,a,"merchant"),"Exactly one pickup");
        h.assertTrue(l.merchantScrap()==2&&l.transitMerchantScrap()==4&&l.reservedMerchantScrap()==0,"Conserve goods in transit");
        h.assertTrue(!l.cancelDeliveryReservation(id,a)&&!l.returnDelivery(id,a,"merchant",3)&&!l.returnDelivery(id,b,"merchant",4),"Require full owner return");
        l=WorkshopLedger.load(l.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(l.transitMerchantScrap()==4&&l.merchantScrap()==2,"Persist cargo");
        h.assertTrue(l.returnDelivery(id,a,"merchant",4)&&!l.returnDelivery(id,a,"merchant",4),"Exactly one return");
        h.assertTrue(l.merchantScrap()==6&&l.transitMerchantScrap()==0&&l.credits(a)==0,"No duplicated stock or payment");
        LogUtils.getLogger().info("CV_GT_PASS workshop_delivery_pickup");h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void workshopDeliverySettlement(GameTestHelper h){
        var l=new WorkshopLedger();var a=UUID.randomUUID();var b=UUID.randomUUID();var id=UUID.randomUUID();
        l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        int stock=l.scrap(), funds=l.budget(), merchant=l.merchantBudget();
        h.assertTrue(l.reserveDelivery(id,a,4)&&l.pickUpDelivery(id,a,"merchant"),"Collect actual lot");
        h.assertTrue(!l.completeDelivery(id,b,"workshop")&&!l.completeDelivery(id,a,"merchant"),"Wrong actor or station");
        h.assertTrue(l.completeDelivery(id,a,"workshop"),"Settle once");
        h.assertTrue(l.scrap()==stock+4&&l.merchantScrap()==2&&l.transitMerchantScrap()==0,"Conserve goods");
        h.assertTrue(l.budget()==funds-64&&l.merchantBudget()==merchant+24&&l.credits(a)==40&&l.credits(b)==0,"Conserve credits");
        l=WorkshopLedger.load(l.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(l.deliveryReservation(id).state()==DeliveryLot.State.DELIVERED&&!l.completeDelivery(id,a,"workshop")&&!l.returnDelivery(id,a,"merchant",4),"Terminal state persists");
        h.assertTrue(l.credits(a)==40&&l.scrap()==stock+4,"No replay");
        LogUtils.getLogger().info("CV_GT_PASS workshop_delivery_settlement");h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtUnifiedLedger(GameTestHelper h){
        var l=new WorkshopLedger();var p=UUID.randomUUID();var id=UUID.randomUUID();
        var empty=dev.cyberspace.cyberware.Cyberware.Profile.empty();
        l.bindMap();h.assertTrue(l.setClinicStation(new BlockPos(50,65,105)),"Clinic bound");
        for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        var moneyReg=h.getLevel().registryAccess();var money=l.save(new net.minecraft.nbt.CompoundTag(),moneyReg);money.getCompound("Balances").putInt(p.toString(),600);l=WorkshopLedger.load(money,moneyReg);
        var bag=new SimpleContainer(36);bag.setItem(0,new ItemStack(WorkshopContent.ELECTRONICS.get(),10));
        for(int i=0;i<10;i++)h.assertTrue(l.sell(p,bag,36,WorkshopContent.ELECTRONICS.get())==WorkshopLedger.Trade.SOLD,"Earn credits in shared economy");
        h.assertTrue(l.rent(p,5)==WorkshopLedger.Housing.RENTED&&l.credits(p)==180,"Housing debits same balance");
        h.assertTrue(l.fabricateImplant("arm_r1")==WorkshopLedger.Clinic.OK,"Manufacture from existing materials");
        h.assertTrue(l.operate(p,"arm_r1",null,0,0)==WorkshopLedger.Clinic.OK&&l.credits(p)==90,"Clinic debits same balance");
        h.assertTrue(l.reserveDelivery(id,p,4)&&l.pickUpDelivery(id,p,"merchant")&&l.completeDelivery(id,p,"workshop"),"Logistics settles in same ledger");
        var loaded=WorkshopLedger.load(l.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(loaded.credits(p)==130&&loaded.housingFunds()==600&&loaded.clinicFunds()==90&&loaded.home(p)==5,"One persistent balance and service funds");
        h.assertTrue(loaded.implantProfile(p,empty).installed().containsValue("arm_r1")&&loaded.clinicStock("arm_r1")==0,"Implant and stock persist");
        h.assertTrue(!loaded.completeDelivery(id,p,"workshop")&&loaded.credits(p)==130,"Cannot replay settlement after restart");
        LogUtils.getLogger().info("CV_GT_PASS district_unified_ledger");h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtSharedRecoveryLease(GameTestHelper h){
        var level=h.getLevel();var pos=h.absolutePos(new BlockPos(2,2,3));
        var node=WorkshopContent.SCRAP_NODE.get();level.setBlockAndUpdate(pos,node.defaultBlockState());
        var a=UUID.randomUUID();var b=UUID.randomUUID();long now=level.getGameTime();
        try{
            h.assertTrue(RecoveryWork.reserveNpc(a,level,pos,now),"NPC holds shared node");
            h.assertTrue(!RecoveryWork.reserveNpc(b,level,pos,now)&&!RecoveryWork.reserve(b,level,pos,node,now,40),"No competing NPC or player");
            h.assertTrue(node.extract(level,pos,new SimpleContainer(1),1)==RecoveryNodeBlock.Result.BUSY,"Reservation prevents early extraction");
            RecoveryWork.releaseNpc(b,level,pos);
            h.assertTrue(RecoveryWork.npcOwns(a,level,pos,now),"Wrong owner cannot release");
            h.assertTrue(RecoveryWork.reserveNpc(a,level,pos,now+20)&&RecoveryWork.npcOwns(a,level,pos,now+59),"Renewal preserves ownership");
            h.assertTrue(!RecoveryWork.npcOwns(a,level,pos,now+60),"Abandoned lease expires");
            h.assertTrue(RecoveryWork.reserve(b,level,pos,node,now,40)&&!RecoveryWork.reserveNpc(a,level,pos,now),"Player gets same exclusive lock");
            RecoveryWork.release(b);
            h.assertTrue(RecoveryWork.reserveNpc(a,level,pos,now),"NPC reacquires");
            RecoveryWork.releaseNpc(a,level,pos);
            var bag=new SimpleContainer(1);
            h.assertTrue(node.extract(level,pos,bag,1)==RecoveryNodeBlock.Result.EXTRACTED&&bag.getItem(0).getCount()==2,"One real lot");
            h.assertTrue(node.extract(level,pos,new SimpleContainer(1),1)==RecoveryNodeBlock.Result.DEPLETED,"No duplicate");
            LogUtils.getLogger().info("CV_GT_PASS district_shared_recovery_lease");h.succeed();
        }finally{RecoveryWork.release(b);RecoveryWork.releaseNpc(a,level,pos);RecoveryWork.releaseNpc(b,level,pos);}
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void workshopDeliveryStations(GameTestHelper h){
        var l=new WorkshopLedger();l.bindMap();var g=WorkerCycle.Layout.district();
        var n=Cyberspace.WORKER.get().create(h.getLevel());h.assertTrue(n!=null,"Attendant");
        try{
            n.assign(WorkerNpc.Role.NELA);var pos=g.merchant();n.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
            var near=net.minecraft.world.phys.Vec3.atBottomCenterOf(pos);
            h.assertTrue(!DeliveryService.accessible(l,DeliveryService.Action.PICKUP,g,n,near),"Closed service");
            for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
            h.assertTrue(DeliveryService.accessible(l,DeliveryService.Action.PICKUP,g,n,near),"At actual merchant");
            h.assertTrue(!DeliveryService.accessible(l,DeliveryService.Action.PICKUP,g,n,near.add(10,0,0)),"No remote pickup");
            h.assertTrue(!DeliveryService.accessible(l,DeliveryService.Action.DELIVER,g,n,near),"No settlement at origin");
            var p=UUID.randomUUID();var id=UUID.randomUUID();
            h.assertTrue(l.reserveDelivery(id,p,2)&&!l.reserveDelivery(UUID.randomUUID(),p,1),"Only one active delivery");
            h.assertTrue(l.activeDelivery(p).id().equals(id)&&l.pickUpDelivery(id,p,"merchant"),"Actual cargo");
            h.assertTrue(l.returnDelivery(id,p,"merchant",2)&&l.activeDelivery(p)==null,"Return clears active cargo");
            n.frightened(l.activeTicks());h.assertTrue(!DeliveryService.accessible(l,DeliveryService.Action.PICKUP,g,n,near),"No service during danger");
            LogUtils.getLogger().info("CV_GT_PASS workshop_delivery_stations");h.succeed();
        }finally{n.discard();}
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtEnvironmentalProtection(GameTestHelper h){
        var inside=new BlockPos(0,64,64);var outside=new BlockPos(-1,64,64);
        var upper=new BlockPos(95,87,127);var above=new BlockPos(95,88,127);
        var mixed=new java.util.ArrayList<>(java.util.List.of(outside,inside,upper,above));
        DistrictProtection.filterExplosion(false,mixed);h.assertTrue(mixed.size()==4,"Unbound world unchanged");
        DistrictProtection.filterExplosion(true,mixed);h.assertTrue(mixed.equals(java.util.List.of(outside,above)),"Explosion retains only outside positions");
        h.assertTrue(DistrictProtection.anyRestricted(true,java.util.List.of(outside,inside),false),"Multi-place crossing boundary denied");
        h.assertTrue(!DistrictProtection.anyRestricted(true,java.util.List.of(outside,inside),true),"Creative administrator exemption for placement");
        h.assertTrue(DistrictProtection.pistonTouches(true,new BlockPos(-3,64,64),new BlockPos(-2,64,64),java.util.List.of(outside),java.util.List.of(),net.minecraft.core.Direction.EAST),"Push from outside into district denied");
        h.assertTrue(DistrictProtection.pistonTouches(true,new BlockPos(-3,64,64),new BlockPos(-2,64,64),java.util.List.of(inside),java.util.List.of(),net.minecraft.core.Direction.WEST),"Pull across boundary denied");
        h.assertTrue(DistrictProtection.pistonTouches(true,outside,outside,java.util.List.of(),java.util.List.of(inside),net.minecraft.core.Direction.EAST),"Piston destruction denied");
        h.assertTrue(!DistrictProtection.pistonTouches(true,new BlockPos(-4,64,64),new BlockPos(-3,64,64),java.util.List.of(new BlockPos(-2,64,64)),java.util.List.of(),net.minecraft.core.Direction.EAST),"Unrelated mechanisms permitted");
        h.assertTrue(!DistrictProtection.restricted(true,above,false)&&DistrictProtection.restricted(true,upper,false),"Vertical boundary exact");
        LogUtils.getLogger().info("CV_GT_PASS district_environmental_protection");h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void workshopDeliveryExpiryAndDemand(GameTestHelper h){
        var l=new WorkshopLedger();var a=UUID.randomUUID();var b=UUID.randomUUID();var id=UUID.randomUUID();var second=UUID.randomUUID();
        l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(l.deliveryOffer()==4,"Real workshop demand");
        h.assertTrue(l.reserveDelivery(id,a,4)&&l.deliveryOffer()==0,"Reserved lot consumes target capacity and budget");
        h.assertTrue(l.reservedDeliveryUnits()==4&&l.reservedDeliveryBudget()==64,"Reserved capacity and credits");
        h.assertTrue(!l.reserveDelivery(second,b,5),"Competing request cannot overbook capacity");
        h.assertTrue(l.reserveDelivery(second,b,2)&&l.pickUpDelivery(second,b,"merchant"),"Second nonoverlapping lot");
        long remaining=l.deliveryRemaining(id);
        for(int i=0;i<100;i++)l.advance(false,false);
        h.assertTrue(l.deliveryRemaining(id)==remaining,"Inactive clock does not expire a lot");
        for(int i=0;i<100;i++)l.advance(true,false);
        l=WorkshopLedger.load(l.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(l.deliveryRemaining(id)==remaining-100,"Reload preserves deadline");
        for(int i=0;i<remaining-100;i++)l.advance(true,false);
        h.assertTrue(l.activeDelivery(a)==null&&l.deliveryReservation(id).state()==DeliveryLot.State.CANCELLED,"Uncollected lot expires once");
        h.assertTrue(l.activeDelivery(b)!=null&&l.transitMerchantScrap()==2&&l.reservedDeliveryBudget()==42,"Picked-up cargo has an independent longer custody deadline");
        h.assertTrue(!l.pickUpDelivery(id,a,"merchant")&&!l.cancelDeliveryReservation(id,a),"Expired id cannot replay");
        h.assertTrue(l.returnDelivery(second,b,"merchant",2)&&l.reservedDeliveryBudget()==0,"Return releases money and capacity");
        h.assertTrue(l.credits(a)==0&&l.credits(b)==0,"No payment on expiry or return");
        LogUtils.getLogger().info("CV_GT_PASS workshop_delivery_expiry_demand");h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtProfessionalProgress(GameTestHelper h){
        var l=new WorkshopLedger();var a=UUID.randomUUID();var b=UUID.randomUUID();
        var skill=WorkshopLedger.Profession.RECOVERY;var logistics=WorkshopLedger.Profession.LOGISTICS;
        l.awardProfession(a,skill,50);h.assertTrue(l.profession(a,skill).xp()==0,"No progression outside bound map");
        l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        for(int i=0;i<20;i++)l.awardProfession(a,skill,5);
        l.awardProfession(a,skill,140);l.awardProfession(a,skill,40);
        h.assertTrue(l.profession(a,skill).xp()==250&&l.profession(a,skill).level()==1&&l.profession(a,skill).recoveryDuration(40)==40,"240 full XP plus quarter-rate excess; no premature rank");
        h.assertTrue(l.profession(b,skill).xp()==0&&l.profession(a,logistics).xp()==0,"Player and skill isolation");
        var id=UUID.randomUUID();h.assertTrue(l.reserveDelivery(id,a,4)&&l.pickUpDelivery(id,a,"merchant")&&l.completeDelivery(id,a,"workshop"),"Real delivery");
        h.assertTrue(l.profession(a,logistics).xp()==16&&!l.completeDelivery(id,a,"workshop")&&l.profession(a,logistics).xp()==16,"Only successful settlement earns XP");
        l=WorkshopLedger.load(l.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        l.awardProfession(a,skill,40);h.assertTrue(l.profession(a,skill).xp()==260&&l.profession(a,logistics).xp()==16,"Persist XP and real-day soft cap");
        for(int i=0;i<WorkshopLedger.DAY-WorkshopLedger.PHASE;i++)l.advance(true,false);
        l.awardProfession(a,skill,40);h.assertTrue(l.profession(a,skill).xp()==270,"Active day does not reset UTC practice quota");
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);var skills=tag.getCompound("RecoveryProgress");var prior=skills.getCompound(a.toString());prior.putInt("XP",590);prior.putLong("Day",DistrictBalance.day()-1);prior.putInt("Today",240);skills.put(a.toString(),prior);tag.put("RecoveryProgress",skills);l=WorkshopLedger.load(tag,reg);
        l.awardProfession(a,skill,10);h.assertTrue(l.profession(a,skill).xp()==600&&l.profession(a,skill).level()==2&&l.profession(a,skill).earnedToday()==10,"UTC rollover crosses actual rank threshold");
        h.assertTrue(l.profession(a,skill).recoveryDuration(20)==20&&l.profession(a,skill).recoveryDuration(40)==39,"No bypass hard floor");
        LogUtils.getLogger().info("CV_GT_PASS district_professional_progress");h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtProfessionalRewards(GameTestHelper h){
        var l=new WorkshopLedger();var a=UUID.randomUUID();var b=UUID.randomUUID();var r=WorkshopLedger.Profession.RECOVERY;var d=WorkshopLedger.Profession.LOGISTICS;
        var bag=new SimpleContainer(1);l.bindMap();
        h.assertTrue(l.claimUniform(a,r,bag,1)==WorkshopLedger.UniformResult.LOCKED,"No free uniform at novice");
        l=rankFixture(h,l,a,"Recovery",2);l=rankFixture(h,l,a,"Logistics",2);
        bag.setItem(0,new ItemStack(Items.STONE,64));
        h.assertTrue(l.claimUniform(a,r,bag,1)==WorkshopLedger.UniformResult.FULL&&!l.uniformClaimed(a,r),"Full bag does not consume reward");
        bag.setItem(0,ItemStack.EMPTY);
        h.assertTrue(l.claimUniform(a,r,bag,1)==WorkshopLedger.UniformResult.OK&&bag.getItem(0).is(dev.cyberspace.gear.DistrictGear.RECLAIMER.get()),"Rank outfit issued once");
        h.assertTrue(!l.professionalImplantAllowed(a,"arm_r2")&&!l.professionalImplantAllowed(b,"arm_r2")&&l.professionalImplantAllowed(b,"arm_r1"),"Specialist implant gate independent of basic access");
        l=WorkshopLedger.load(l.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(l.claimUniform(a,r,bag,1)==WorkshopLedger.UniformResult.CLAIMED&&l.deliveryLimit(a)==4,"Claim persists");
        l=rankFixture(h,l,a,"Recovery",5);l=rankFixture(h,l,a,"Logistics",5);
        h.assertTrue(l.profession(a,r).xp()==DistrictBalance.professionThreshold(5)&&l.profession(a,r).level()==5&&l.professionalImplantAllowed(a,"arm_r2")&&l.deliveryLimit(a)==6,"Veteran perks and cap");
        h.assertTrue(!l.professionalImplantAllowed(b,"leg_r2")&&l.profession(b,d).xp()==0,"No shared unlock");
        LogUtils.getLogger().info("CV_GT_PASS district_professional_rewards");h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtCleanupJobs(GameTestHelper h){
        var l=new WorkshopLedger();var a=UUID.randomUUID();var b=UUID.randomUUID();var market=CleanupJob.Kind.MARKET;var incident=CleanupJob.Kind.INCIDENT;var bag=new SimpleContainer(1);
        l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(l.publishCleanup(market,0)&&!l.publishCleanup(market,0)&&l.publishCleanup(incident,1),"Unique causal sources");
        h.assertTrue(l.acceptCleanup(incident,a)==WorkshopLedger.CleanupResult.LOCKED,"Rank gate");
        int funds=l.merchantBudget();
        h.assertTrue(l.acceptCleanup(market,a)==WorkshopLedger.CleanupResult.OK&&l.merchantBudget()==funds-12,"Escrow");
        h.assertTrue(l.acceptCleanup(market,b)==WorkshopLedger.CleanupResult.BUSY&&l.collectWaste(market,b,bag,1)==WorkshopLedger.CleanupResult.NOT_OWNER,"Exclusive custody");
        h.assertTrue(l.settleCleanup(market,a,false)==WorkshopLedger.CleanupResult.INCOMPLETE,"No premature pay");
        h.assertTrue(l.collectWaste(market,a,bag,1)==WorkshopLedger.CleanupResult.OK&&bag.getItem(0).isEmpty(),"Ordinary rubbish no loot");
        bag.setItem(0,new ItemStack(Items.STONE,64));
        h.assertTrue(l.collectWaste(market,a,bag,1)==WorkshopLedger.CleanupResult.FULL&&l.cleanup(market).remaining()==2,"Full inventory no loss");
        bag.setItem(0,ItemStack.EMPTY);
        l=WorkshopLedger.load(l.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(l.collectWaste(market,a,bag,1)==WorkshopLedger.CleanupResult.OK&&bag.getItem(0).is(WorkshopContent.SCRAP.get()),"Salvage survives reload");
        h.assertTrue(l.collectWaste(market,a,bag,1)==WorkshopLedger.CleanupResult.OK&&l.settleCleanup(market,a,false)==WorkshopLedger.CleanupResult.OK,"Finish actual work");
        h.assertTrue(l.credits(a)==12&&l.profession(a,WorkshopLedger.Profession.RECOVERY).xp()==12&&l.settleCleanup(market,a,false)==WorkshopLedger.CleanupResult.NO_JOB&&!l.publishCleanup(market,0),"No replay");
        l=rankFixture(h,l,a,"Recovery",3);
        h.assertTrue(l.profession(a,WorkshopLedger.Profession.RECOVERY).level()>=3&&l.acceptCleanup(incident,a)==WorkshopLedger.CleanupResult.OK,"Experienced collector authorized");
        bag.setItem(0,ItemStack.EMPTY);
        h.assertTrue(l.collectWaste(incident,a,bag,1)==WorkshopLedger.CleanupResult.OK&&bag.getItem(0).is(WorkshopContent.ELECTRONICS.get()),"Incident yields limited electronics");
        h.assertTrue(l.settleCleanup(incident,a,true)==WorkshopLedger.CleanupResult.OK&&l.cleanup(incident).remaining()==3&&l.cleanup(incident).owner()==null&&l.credits(a)==18,"Partial pay, refund and residual waste");
        // A player who actually removed all refuse cannot monopolize the next day's public work.
        var finished=new WorkshopLedger();finished.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)finished.advance(true,false);
        var owner=UUID.randomUUID();var nextOwner=UUID.randomUUID();var reg=h.getLevel().registryAccess();
        var wasteBag=new SimpleContainer(2);
        h.assertTrue(finished.publishCleanup(market,0)&&finished.acceptCleanup(market,owner)==WorkshopLedger.CleanupResult.OK,"Reserve complete cleanup fixture");
        h.assertTrue(finished.collectWaste(market,owner,null,0)==WorkshopLedger.CleanupResult.FULL&&finished.cleanup(market).remaining()==3,"Invalid inventory cannot remove rubbish");
        for(int i=0;i<3;i++)h.assertTrue(finished.collectWaste(market,owner,wasteBag,2)==WorkshopLedger.CleanupResult.OK,"Collect all physical waste");
        long deadline=finished.cleanup(market).deadline();
        while(finished.activeTicks()<deadline-1)finished.advance(true,false);
        finished=WorkshopLedger.load(finished.save(new CompoundTag(),reg),reg);
        h.assertTrue(finished.cleanup(market)!=null&&finished.credits(owner)==0,"No settlement before deadline");
        var dueSnapshot=finished.save(new CompoundTag(),reg);dueSnapshot.putLong("ActiveTicks",deadline);
        var loadedDue=WorkshopLedger.load(dueSnapshot,reg);
        h.assertTrue(loadedDue.cleanup(market)==null&&loadedDue.credits(owner)==12
            &&loadedDue.completedDistrictJobs(owner)==1&&loadedDue.profession(owner,WorkshopLedger.Profession.RECOVERY).xp()==12
            &&loadedDue.linkReceipts(owner).stream().anyMatch(x->x.kind()==LinkReceipts.Kind.MARKET),
            "Restoring a due complete cleanup settles exactly once after progression is loaded");
        finished.advance(true,false);
        h.assertTrue(finished.cleanup(market)==null&&finished.credits(owner)==12&&finished.completedDistrictJobs(owner)==1
            &&finished.civilOutcome(owner)==null&&finished.settleCleanup(market,owner,false)==WorkshopLedger.CleanupResult.NO_JOB,
            "Automatic completion grants actual wages and bonus, not a false cancellation");
        finished=WorkshopLedger.load(finished.save(new CompoundTag(),reg),reg);
        h.assertTrue(finished.credits(owner)==12&&finished.publishCleanup(market,1)&&finished.acceptCleanup(market,nextOwner)==WorkshopLedger.CleanupResult.OK,
            "Next player can take the next causal cleanup");
        h.assertTrue(finished.collectWaste(market,nextOwner,wasteBag,2)==WorkshopLedger.CleanupResult.OK,"Partial second job");
        long nextDeadline=finished.cleanup(market).deadline();
        while(finished.activeTicks()<nextDeadline)finished.advance(true,false);
        h.assertTrue(finished.cleanup(market).remaining()==2&&finished.cleanup(market).owner()==null&&finished.credits(nextOwner)==4
            &&finished.civilOutcome(nextOwner).reason()==CivilOutcomes.Reason.EXPIRED&&finished.completedDistrictJobs(nextOwner)==0,
            "Partial expiry pays only earned wages and releases residue");
        LogUtils.getLogger().info("CV_GT_PASS district_cleanup_jobs");h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtMechanicOrders(GameTestHelper h){
        var l=new WorkshopLedger();var a=UUID.randomUUID();var b=UUID.randomUUID();var skill=WorkshopLedger.Profession.MECHANIC;
        l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(l.mechanicOffer(a)==1&&l.acceptMechanic(a,2)==WorkshopLedger.MechanicResult.LOCKED,"Rank controls batch size");
        int money=l.budget();int ch=l.scrap(),el=l.electronics();
        h.assertTrue(l.acceptMechanic(a,1)==WorkshopLedger.MechanicResult.OK&&l.budget()==money-14,"Reserved budget");
        var order=l.mechanicJob().id();h.assertTrue(l.acceptMechanic(b,1)==WorkshopLedger.MechanicResult.BUSY&&l.completeMechanic(order,b)==WorkshopLedger.MechanicResult.NOT_OWNER,"Exclusive order");
        h.assertTrue(l.produceOne()&&!l.produceOne()&&l.scrap()==ch-2&&l.electronics()==el-1,"NPC cannot consume reserved inputs");
        var registry=h.getLevel().registryAccess();l=WorkshopLedger.load(l.save(new CompoundTag(),registry),registry);
        h.assertTrue(l.mechanicJob().id().equals(order)&&l.budget()==money-14,"Reservation persists");
        h.assertTrue(l.completeMechanic(order,a)==WorkshopLedger.MechanicResult.OK&&l.scrap()==ch-4&&l.electronics()==el-2&&l.workshopKits()==2&&l.credits(a)==14&&l.profession(a,skill).xp()==15,"Actual production and pay");
        h.assertTrue(l.completeMechanic(order,a)==WorkshopLedger.MechanicResult.STALE&&l.mechanicOffer(a)==0&&l.credits(a)==14,"One settlement per active day");
        l.awardProfession(a,skill,80);var bag=new SimpleContainer(1);
        h.assertTrue(l.profession(a,skill).xp()==95&&l.claimUniform(a,skill,bag,1)==WorkshopLedger.UniformResult.LOCKED,"Real practice does not bypass the new rank threshold");
        l=rankFixture(h,l,a,"Mechanic",2);
        h.assertTrue(l.profession(a,skill).xp()==DistrictBalance.professionThreshold(2)&&l.profession(b,skill).xp()==0&&l.claimUniform(a,skill,bag,1)==WorkshopLedger.UniformResult.OK&&bag.getItem(0).is(dev.cyberspace.gear.DistrictGear.MECHANIC.get()),"Independent XP and uniform");
        l=WorkshopLedger.load(l.save(new CompoundTag(),registry),registry);
        h.assertTrue(l.uniformClaimed(a,skill)&&l.profession(a,skill).xp()==DistrictBalance.professionThreshold(2)&&l.mechanicOffer(a)==0,"Rewards and cooldown persist");
        var other=new WorkshopLedger();other.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)other.advance(true,false);
        int funds=other.budget();h.assertTrue(other.acceptMechanic(a,1)==WorkshopLedger.MechanicResult.OK&&other.cancelMechanic(a)==WorkshopLedger.MechanicResult.OK&&other.budget()==funds&&other.scrap()==4&&other.electronics()==2&&other.credits(a)==0,"Cancellation returns payment, no materials consumed");
        h.assertTrue(other.acceptMechanic(a,1)==WorkshopLedger.MechanicResult.OK,"Reopen cancelled work");
        for(int i=0;i<WorkshopLedger.DAY;i++)other.advance(true,false);
        h.assertTrue(other.mechanicJob()==null&&other.credits(a)==0&&other.profession(a,skill).xp()==0,"Expired job has no wage or XP");
        LogUtils.getLogger().info("CV_GT_PASS district_mechanic_orders");h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtTerritoryLifecycle(GameTestHelper h){
        var e=new SewerEcology();var ids=new java.util.ArrayList<UUID>();
        for(int i=0;i<SewerEcology.NORMAL_LIMIT;i++){var id=UUID.randomUUID();ids.add(id);h.assertTrue(e.arrive(id,i*200,false),"Timed normal arrival");}
        h.assertTrue(!e.canArrive(2000,false)&&e.count()==10,"Normal cap");
        h.assertTrue(e.lost(ids.getFirst(),2000,false)&&!e.lost(ids.getFirst(),2000,false),"Death registered once");
        var restored=new SewerEcology();restored.load(e.save(),2000);
        h.assertTrue(!restored.canArrive(3199,false)&&restored.canArrive(3200,false),"Persisted 60-second cooldown");
        var mutant=new SewerEcology();for(int i=0;i<SewerEcology.MUTANT_LIMIT;i++)h.assertTrue(mutant.arrive(UUID.randomUUID(),i*200,true),"Timed mutant arrival");
        h.assertTrue(mutant.count()==8&&!mutant.canArrive(3000,true),"Mutant cap");
        h.assertTrue(DangerZones.CREW_COUNT==8&&DangerZones.RESPAWN==2400&&DangerZones.crewIndex("S03-BOSS")==DangerZones.BOSS,"Six common NPCs plus chief and deep guard");
        LogUtils.getLogger().info("CV_GT_PASS district_territory_lifecycle");h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtStarterLease(GameTestHelper h){
        var l=new WorkshopLedger();l.bindMap();var a=UUID.randomUUID();var b=UUID.randomUUID();
        h.assertTrue(l.starterHome(a,5)&&l.credits(a)==0&&!l.starterHome(b,5)&&!l.starterHome(a,6),"Free exclusive starter allocation");
        h.assertTrue(!l.starterHome(b,9),"No phantom annex allocation");
        l.enableHousingExpansion();var third=UUID.randomUUID();h.assertTrue(l.starterHome(third,20)&&HousingService.label(20).equals("H03-06"),"Annex is opt-in and capacity is real");
        var stash=l.stash(a);var old=new SimpleContainer(27);old.setItem(0,new ItemStack(Items.STONE,9));
        h.assertTrue(stash.migrate(old)&&old.isEmpty()&&stash.getItem(0).getCount()==9&&l.stash(b).isEmpty(),"Owner storage and migration");
        var reg=h.getLevel().registryAccess();var saved=l.save(new CompoundTag(),reg);
        // Seed character XP in test fixture only, so the nonlinear level crosses 5.
        var experience=saved.getCompound("CharacterXP");experience.putInt(a.toString(),DistrictBalance.threshold(6));saved.put("CharacterXP",experience);
        l=WorkshopLedger.load(saved,reg);
        h.assertTrue(DistrictTalents.level(l,a)==6&&l.stash(a).getItem(0).getCount()==9,"Level and stash round trip");
        long now=System.currentTimeMillis();l.updateLease(a,now);h.assertTrue(l.rentDue(a)==now&&!l.renew(a,now),"First rent due on N6");
        h.assertTrue(!l.overdue(a,now+WorkshopLedger.GRACE-1)&&l.overdue(a,now+WorkshopLedger.GRACE),"72 real hours, independent of game ticks");
        h.assertTrue(l.evict(a,5,now+WorkshopLedger.GRACE)&&l.home(a)==0&&!l.starterEligible(a)&&l.starterHome(b,5),"Eviction and reallocation");
        h.assertTrue(l.stash(a).getItem(0).getCount()==9&&l.stash(b).isEmpty(),"No transfer of private stash");
        // A new tenant can receive a vacant subsidized unit, while an evicted tenant must pay reentry.
        while(l.activeTicks()<WorkshopLedger.PHASE)l.advance(true,false);
        h.assertTrue(l.rentCheck(a,6,true)==WorkshopLedger.Housing.NO_FUNDS&&l.rentCheck(b,6,true)==WorkshopLedger.Housing.ALREADY_HOUSED,
            "Rental quote distinguishes reentry from existing tenancy");
        var leaseQuote=l.save(new CompoundTag(),reg);
        leaseQuote.getCompound("Balances").putInt(a.toString(),l.entryPrice(a));
        leaseQuote.putInt("HousingFunds",Integer.MAX_VALUE);
        var fullHousing=WorkshopLedger.load(leaseQuote,reg);
        h.assertTrue(fullHousing.rentCheck(a,6,true)==WorkshopLedger.Housing.NO_FUNDS&&fullHousing.rent(a,6)==WorkshopLedger.Housing.NO_FUNDS&&fullHousing.home(a)==0,
            "Reception quote cannot offer a payment the treasury cannot accept");
        var fresh=UUID.randomUUID();
        h.assertTrue(fullHousing.rentCheck(fresh,6,true)==WorkshopLedger.Housing.RENTED&&fullHousing.rentCheck(fresh,6,false)==WorkshopLedger.Housing.NO_FUNDS,
            "Subsidy is explicitly distinct from a paid lease");
        leaseQuote.putInt("HousingFunds",0);
        var paidHousing=WorkshopLedger.load(leaseQuote,reg);
        int fee=paidHousing.entryPrice(a);
        var housingBag=new SimpleContainer(4);
        var freeRow=LocalServiceRows.rows(paidHousing,fresh,WorkerNpc.Role.VERA,housingBag,4,true,false,n->n==6).stream().filter(r->r.id().equals("rent_6")).findFirst().orElseThrow();
        var paidRows=LocalServiceRows.rows(paidHousing,a,WorkerNpc.Role.VERA,housingBag,4,true,false,n->n==6);
        var paidRow=paidRows.stream().filter(r->r.id().equals("rent_6")).findFirst().orElseThrow();
        h.assertTrue(freeRow.enabled()&&paidRow.enabled()&&freeRow.key().equals("unit:6:0")&&paidRow.key().equals("unit:6:"+fee)
            &&FixerDesk.resolve(paidRows,"rent_6",freeRow.key())==null,"A free quote cannot authorize a paid reentry");
        h.assertTrue(paidHousing.rentCheck(a,6,true)==WorkshopLedger.Housing.RENTED&&paidHousing.rent(a,6)==WorkshopLedger.Housing.RENTED
            &&paidHousing.housingFunds()==fee&&paidHousing.credits(a)==0&&paidHousing.debt(a)==0&&paidHousing.stash(a).getItem(0).getCount()==9,
            "Paid reentry clears debt and restores only the original tenant's storage");

        l.enableInventory();l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);h.assertTrue(l.inventoryLimited(),"Inventory opt-in persists");
        LogUtils.getLogger().info("CV_GT_PASS district_starter_lease");h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtBackpackStorage(GameTestHelper h){
        var l=new WorkshopLedger();l.bindMap();l.enableInventory();var id=UUID.randomUUID();var other=UUID.randomUUID();
        var bag=new ItemStack(WorkshopContent.BACKPACK.get());h.assertTrue(l.equipBack(id,bag)&&!l.equipBack(id,bag),"One dedicated equipped bag");
        var store=new BackpackStorage(l,id,l.back(id));h.assertTrue(store.getContainerSize()==9&&!store.canPlaceItem(0,bag),"Nine independent slots, no nesting");
        store.setItem(8,new ItemStack(Items.STONE,7));var reg=h.getLevel().registryAccess();l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);
        h.assertTrue(new BackpackStorage(l,id,l.back(id)).getItem(8).getCount()==7&&l.back(other).isEmpty(),"Storage and equipment survive reload per owner");
        var inv=new SimpleContainer(1);inv.setItem(0,new ItemStack(Items.DIRT,64));h.assertTrue(!l.unequipBack(id,inv,1)&&!l.back(id).isEmpty(),"No space cannot delete equipped bag");
        inv.clearContent();h.assertTrue(l.unequipBack(id,inv,1)&&l.back(id).isEmpty()&&BackpackStorage.valid(inv.getItem(0)),"Unequip moves full item once");
        h.assertTrue(inv.getItem(0).get(net.minecraft.core.component.DataComponents.CONTAINER).stream().anyMatch(s->s.is(Items.STONE)&&s.getCount()==7),"Contents follow item");
        var shop=new WorkshopLedger();shop.bindMap();shop.enableInventory();
        for(int i=0;i<WorkshopLedger.PHASE;i++)shop.advance(true,false);
        var buyer=UUID.randomUUID();var courier=UUID.randomUUID();var shopTag=shop.save(new CompoundTag(),reg);
        shopTag.getCompound("Balances").putInt(buyer.toString(),200);shop=WorkshopLedger.load(shopTag,reg);
        var purchaseInv=new SimpleContainer(2);var reserved=UUID.randomUUID();int stock=shop.merchantScrap(),funds=shop.merchantBudget();
        h.assertTrue(shop.reserveDelivery(reserved,courier,5)&&shop.backpackCheck(buyer,purchaseInv,2)==WorkshopLedger.Trade.NO_STOCK
            &&!shop.buyBackpack(buyer,purchaseInv,2)&&shop.merchantScrap()==stock&&shop.credits(buyer)==200,
            "Backpack purchases cannot consume reserved delivery materials");
        h.assertTrue(LocalServiceRows.rows(shop,buyer,WorkerNpc.Role.VERA,purchaseInv,2,true,false).stream().anyMatch(row->row.id().equals("backpack_buy")&&!row.enabled()&&row.detail().contains("Material libre")),
            "Housing desk reflects actual material shortage");
        h.assertTrue(shop.cancelDeliveryReservation(reserved,courier),"Cancellation releases material");
        purchaseInv.setItem(0,new ItemStack(Items.DIRT,64));purchaseInv.setItem(1,new ItemStack(Items.STONE,64));
        h.assertTrue(shop.backpackCheck(buyer,purchaseInv,2)==WorkshopLedger.Trade.FULL&&!shop.buyBackpack(buyer,purchaseInv,2)&&shop.merchantScrap()==stock,
            "No payment or materials lost when purchase cannot fit");
        purchaseInv.clearContent();
        h.assertTrue(shop.buyBackpack(buyer,purchaseInv,2)&&!shop.buyBackpack(buyer,purchaseInv,2)&&shop.merchantScrap()==stock-2
            &&shop.merchantBudget()==funds+WorkshopLedger.BACKPACK_PRICE&&shop.credits(buyer)==200-WorkshopLedger.BACKPACK_PRICE,
            "A real purchase conserves money, materials and bag ownership");
        shop=WorkshopLedger.load(shop.save(new CompoundTag(),reg),reg);
        h.assertTrue(shop.linkReceipts(buyer).stream().anyMatch(x->x.kind()==LinkReceipts.Kind.BACKPACK_BUY&&x.credits()==WorkshopLedger.BACKPACK_PRICE&&x.notice().sender().equals("Vera"))&&shop.linkReceipts(courier).isEmpty(),
            "Backpack expense persists only for its buyer");
        LogUtils.getLogger().info("CV_GT_PASS district_backpack_storage");h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtFactionAffinity(GameTestHelper h){
        var l=new WorkshopLedger();l.bindMap();var a=UUID.randomUUID();var b=UUID.randomUUID();
        var scrap=FactionAffinity.Faction.CHATARREROS;var chem=FactionAffinity.Faction.QUIMIOBARONES;var mil=FactionAffinity.Faction.MILITECH;
        h.assertTrue(!DangerZones.entryAllowed(l,a,DangerZones.Zone.YARD)&&!DangerZones.entryAllowed(l,a,DangerZones.Zone.DEEP),"New player cannot enter frontier");
        for(int day=0;day<5;day++){
            h.assertTrue(l.affinity.award(a,scrap,12,day),"Settled gain");
            h.assertTrue(!l.affinity.award(a,scrap,1,day),"Daily gain cap");
        }
        h.assertTrue(l.affinity.score(a,scrap)==60&&l.affinity.score(b,scrap)==0&&l.affinity.score(a,chem)==0,"Per-player and per-faction isolation");
        h.assertTrue(DangerZones.entryAllowed(l,a,DangerZones.Zone.YARD)&&!DangerZones.hostile(l,a)&&DangerZones.hostile(l,b),"Ally access independent of level and Mara");
        h.assertTrue(!DangerZones.meritAllowed(DangerZones.MERIT_LEVEL-1,12)&&!DangerZones.meritAllowed(DangerZones.MERIT_LEVEL,11)&&DangerZones.meritAllowed(DangerZones.MERIT_LEVEL,12),"Both merit thresholds required");
        for(int i=0;i<12;i++)l.recordMaraJob(b);
        h.assertTrue(l.maraJobs(b)==12&&l.maraJobs(a)==0&&!DangerZones.entryAllowed(l,b,DangerZones.Zone.YARD),"Mara contracts count independently; level still needed");
        h.assertTrue(!l.professionalImplantAllowed(a,"os_scrap"),"Affinity alone does not authorize member implant");
        h.assertTrue(l.affinity.join(a,scrap,4)&&!l.affinity.join(a,mil,4),"Exclusive affiliation");
        h.assertTrue(l.professionalImplantAllowed(a,"os_scrap")&&!l.professionalImplantAllowed(a,"os_mil"),"Faction implant eligibility");
        var copy=new FactionAffinity();copy.load(l.affinity.save(),4);
        h.assertTrue(copy.member(a)==scrap&&copy.score(a,scrap)==60&&copy.leave(a,4)&&!copy.canJoin(a,scrap,5)&&copy.canJoin(a,scrap,6),"Persistent membership and cooldown");
        for(int day=0;day<3;day++)l.affinity.award(a,chem,12,day);
        h.assertTrue(DangerZones.entryAllowed(l,a,DangerZones.Zone.DEEP)&&!DangerZones.entryAllowed(l,b,DangerZones.Zone.DEEP),"Allied access independent per territory");
        for(int i=0;i<4;i++)l.affinity.penalize(a,mil,4);
        h.assertTrue(DangerZones.entryAllowed(l,a,DangerZones.Zone.YARD),"Local ally does not require police permission");
        h.assertTrue(DangerZones.quantity(DangerZones.Deposit.SCRAP)==1&&DangerZones.quantity(DangerZones.Deposit.COMPONENTS)==1&&DangerZones.quantity(DangerZones.Deposit.SUBSTRATE)==1&&ResourceYield.max(ResourceYield.Family.SCRAP,3)==3&&ResourceYield.max(ResourceYield.Family.COMPONENT,3)==2,"Bounded T3 yields");
        LogUtils.getLogger().info("CV_GT_PASS district_faction_affinity");h.succeed();
    }

}
