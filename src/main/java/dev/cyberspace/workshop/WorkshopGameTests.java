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
        h.assertTrue(ledger.trust(worker)==5&&ledger.credits(worker)==70,"Trust reward once");
        h.assertTrue(ledger.deliver(worker,inv,36)==WorkshopLedger.Result.NO_CONTRACT&&ledger.trust(worker)==5,"Duplicate cannot grant trust");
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
        h.assertTrue(ledger.activeTicks()==6000&&ledger.trust(worker)==5&&ledger.workshopKits()==2,"Clock, stock and trust persist");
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
        l=WorkshopLedger.load(l.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(l.published()&&l.accept(player)==WorkshopLedger.Result.ACCEPTED&&!l.published(),"Persisted offer can be accepted once");
        h.assertTrue(l.accept(UUID.randomUUID())==WorkshopLedger.Result.BUSY,"Cannot double reserve");
        h.assertTrue(l.cancel(player)==WorkshopLedger.Result.CANCELLED&&l.publishOffer(),"Cancellation releases offer capacity");
        for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(!l.published()&&l.accept(player)==WorkshopLedger.Result.NO_DEMAND,"Unaccepted offer expires");
        h.assertTrue(l.publishOffer()&&l.accept(player)==WorkshopLedger.Result.ACCEPTED,"Afternoon offer");
        for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        var inv=new SimpleContainer(36);inv.setItem(0,new ItemStack(WorkshopContent.SCRAP.get(),3));inv.setItem(1,new ItemStack(WorkshopContent.ELECTRONICS.get(),1));
        h.assertTrue(l.deliver(player,inv,36)==WorkshopLedger.Result.DELIVERED&&l.credits(player)==70,"Existing contract can settle at night");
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
        h.assertTrue(l.deliver(p,inv,36)==WorkshopLedger.Result.DELIVERED&&l.scrap()==9&&l.electronics()==4&&l.credits(p)==70,"Reservation fits alongside NPC cargo");
        LogUtils.getLogger().info("CV_GT_PASS workshop_combined_cargo");h.succeed();
    }


    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtRecoveryReservation(GameTestHelper h){
        var level=h.getLevel();var pos=h.absolutePos(new BlockPos(2,2,3));var node=WorkshopContent.SCRAP_NODE.get();
        level.setBlockAndUpdate(pos,node.defaultBlockState());
        var a=java.util.UUID.randomUUID();var b=java.util.UUID.randomUUID();var bag=new SimpleContainer(1);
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
        var bag=new SimpleContainer(36);bag.setItem(0,new ItemStack(WorkshopContent.SCRAP.get(),3));bag.setItem(1,new ItemStack(WorkshopContent.ELECTRONICS.get(),1));
        h.assertTrue(l.publishOffer()&&l.accept(p)==WorkshopLedger.Result.ACCEPTED&&l.deliver(p,bag,36)==WorkshopLedger.Result.DELIVERED,"Earn rent with existing economy");
        h.assertTrue(l.rent(p,5)==WorkshopLedger.Housing.RENTED&&l.credits(p)==25&&l.housingFunds()==45,"Exact transfer, no second money");
        h.assertTrue(l.rent(p,6)==WorkshopLedger.Housing.ALREADY_HOUSED&&l.rent(other,5)==WorkshopLedger.Housing.OCCUPIED,"One tenant and exclusive unit");
        var u=HousingService.unit(5);
        h.assertTrue(HousingService.canUse(l,p,u.storage(),false)&&!HousingService.canUse(l,other,u.storage(),false),"Private container access");
        h.assertTrue(!HousingService.canUse(l,other,HousingService.unit(6).bed(),false),"Unallocated unit locked");
        var saved=WorkshopLedger.load(l.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(saved.home(p)==5&&saved.occupant(5).equals(p)&&saved.credits(p)==25&&saved.housingFunds()==45,"Persistent allocation and credit conservation");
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
        h.assertTrue(l.budget()==funds-32&&l.merchantBudget()==merchant+24&&l.credits(a)==8&&l.credits(b)==0,"Conserve credits");
        l=WorkshopLedger.load(l.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(l.deliveryReservation(id).state()==DeliveryLot.State.DELIVERED&&!l.completeDelivery(id,a,"workshop")&&!l.returnDelivery(id,a,"merchant",4),"Terminal state persists");
        h.assertTrue(l.credits(a)==8&&l.scrap()==stock+4,"No replay");
        LogUtils.getLogger().info("CV_GT_PASS workshop_delivery_settlement");h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtUnifiedLedger(GameTestHelper h){
        var l=new WorkshopLedger();var p=UUID.randomUUID();var id=UUID.randomUUID();
        var empty=dev.cyberspace.cyberware.Cyberware.Profile.empty();
        l.bindMap();h.assertTrue(l.setClinicStation(new BlockPos(50,65,105)),"Clinic bound");
        for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        var bag=new SimpleContainer(36);bag.setItem(0,new ItemStack(WorkshopContent.ELECTRONICS.get(),10));
        for(int i=0;i<10;i++)h.assertTrue(l.sell(p,bag,36,WorkshopContent.ELECTRONICS.get())==WorkshopLedger.Trade.SOLD,"Earn credits in shared economy");
        h.assertTrue(l.rent(p,5)==WorkshopLedger.Housing.RENTED&&l.credits(p)==135,"Housing debits same balance");
        h.assertTrue(l.fabricateImplant("arm_r1")==WorkshopLedger.Clinic.OK,"Manufacture from existing materials");
        h.assertTrue(l.operate(p,"arm_r1",null,0,0)==WorkshopLedger.Clinic.OK&&l.credits(p)==45,"Clinic debits same balance");
        h.assertTrue(l.reserveDelivery(id,p,4)&&l.pickUpDelivery(id,p,"merchant")&&l.completeDelivery(id,p,"workshop"),"Logistics settles in same ledger");
        var loaded=WorkshopLedger.load(l.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(loaded.credits(p)==53&&loaded.housingFunds()==45&&loaded.clinicFunds()==90&&loaded.home(p)==5,"One persistent balance and service funds");
        h.assertTrue(loaded.implantProfile(p,empty).installed().containsValue("arm_r1")&&loaded.clinicStock("arm_r1")==0,"Implant and stock persist");
        h.assertTrue(!loaded.completeDelivery(id,p,"workshop")&&loaded.credits(p)==53,"Cannot replay settlement after restart");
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
        h.assertTrue(l.reservedDeliveryUnits()==4&&l.reservedDeliveryBudget()==32,"Reserved capacity and credits");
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
        h.assertTrue(l.activeDelivery(b)!=null&&l.transitMerchantScrap()==2&&l.reservedDeliveryBudget()==16,"Picked-up cargo never expires");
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
        h.assertTrue(l.profession(a,skill).xp()==60&&l.profession(a,skill).level()==2&&l.profession(a,skill).recoveryDuration(40)==39,"Practice, daily cap, bounded speed");
        h.assertTrue(l.profession(b,skill).xp()==0&&l.profession(a,logistics).xp()==0,"Player and skill isolation");
        var id=UUID.randomUUID();h.assertTrue(l.reserveDelivery(id,a,4)&&l.pickUpDelivery(id,a,"merchant")&&l.completeDelivery(id,a,"workshop"),"Real delivery");
        h.assertTrue(l.profession(a,logistics).xp()==16&&!l.completeDelivery(id,a,"workshop")&&l.profession(a,logistics).xp()==16,"Only successful settlement earns XP");
        l=WorkshopLedger.load(l.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        l.awardProfession(a,skill,5);h.assertTrue(l.profession(a,skill).xp()==60&&l.profession(a,logistics).xp()==16,"Persist XP and daily cap");
        for(int i=0;i<WorkshopLedger.DAY-WorkshopLedger.PHASE;i++)l.advance(true,false);
        l.awardProfession(a,skill,50);h.assertTrue(l.profession(a,skill).xp()==110&&l.profession(a,skill).level()==3,"New active day unlocks practice");
        h.assertTrue(l.profession(a,skill).recoveryDuration(20)==20&&l.profession(a,skill).recoveryDuration(40)==38,"No bypass hard floor");
        LogUtils.getLogger().info("CV_GT_PASS district_professional_progress");h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtProfessionalRewards(GameTestHelper h){
        var l=new WorkshopLedger();var a=UUID.randomUUID();var b=UUID.randomUUID();var r=WorkshopLedger.Profession.RECOVERY;var d=WorkshopLedger.Profession.LOGISTICS;
        var bag=new SimpleContainer(1);l.bindMap();
        h.assertTrue(l.claimUniform(a,r,bag,1)==WorkshopLedger.UniformResult.LOCKED,"No free uniform at novice");
        l.awardProfession(a,r,60);l.awardProfession(a,d,60);
        bag.setItem(0,new ItemStack(Items.STONE,64));
        h.assertTrue(l.claimUniform(a,r,bag,1)==WorkshopLedger.UniformResult.FULL&&!l.uniformClaimed(a,r),"Full bag does not consume reward");
        bag.setItem(0,ItemStack.EMPTY);
        h.assertTrue(l.claimUniform(a,r,bag,1)==WorkshopLedger.UniformResult.OK&&bag.getItem(0).is(dev.cyberspace.gear.DistrictGear.RECLAIMER.get()),"Rank outfit issued once");
        h.assertTrue(!l.professionalImplantAllowed(a,"arm_r2")&&!l.professionalImplantAllowed(b,"arm_r2")&&l.professionalImplantAllowed(b,"arm_r1"),"Specialist implant gate independent of basic access");
        l=WorkshopLedger.load(l.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(l.claimUniform(a,r,bag,1)==WorkshopLedger.UniformResult.CLAIMED&&l.deliveryLimit(a)==4,"Claim persists");
        for(int day=1;day<=4;day++){for(int i=0;i<WorkshopLedger.DAY;i++)l.advance(true,false);l.awardProfession(a,r,60);l.awardProfession(a,d,60);}
        h.assertTrue(l.profession(a,r).xp()==300&&l.profession(a,r).level()==5&&l.professionalImplantAllowed(a,"arm_r2")&&l.deliveryLimit(a)==6,"Veteran perks and cap");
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
        l.awardProfession(a,WorkshopLedger.Profession.RECOVERY,60);
        for(int i=0;i<WorkshopLedger.DAY;i++)l.advance(true,false);
        l.awardProfession(a,WorkshopLedger.Profession.RECOVERY,60);
        h.assertTrue(l.profession(a,WorkshopLedger.Profession.RECOVERY).level()>=3&&l.acceptCleanup(incident,a)==WorkshopLedger.CleanupResult.OK,"Experienced collector authorized");
        bag.setItem(0,ItemStack.EMPTY);
        h.assertTrue(l.collectWaste(incident,a,bag,1)==WorkshopLedger.CleanupResult.OK&&bag.getItem(0).is(WorkshopContent.ELECTRONICS.get()),"Incident yields limited electronics");
        h.assertTrue(l.settleCleanup(incident,a,true)==WorkshopLedger.CleanupResult.OK&&l.cleanup(incident).remaining()==3&&l.cleanup(incident).owner()==null&&l.credits(a)==18,"Partial pay, refund and residual waste");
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
        h.assertTrue(l.profession(a,skill).xp()==60&&l.profession(b,skill).xp()==0&&l.claimUniform(a,skill,bag,1)==WorkshopLedger.UniformResult.OK&&bag.getItem(0).is(dev.cyberspace.gear.DistrictGear.MECHANIC.get()),"Independent XP and uniform");
        l=WorkshopLedger.load(l.save(new CompoundTag(),registry),registry);
        h.assertTrue(l.uniformClaimed(a,skill)&&l.profession(a,skill).xp()==60&&l.mechanicOffer(a)==0,"Rewards and cooldown persist");
        var other=new WorkshopLedger();other.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)other.advance(true,false);
        int funds=other.budget();h.assertTrue(other.acceptMechanic(a,1)==WorkshopLedger.MechanicResult.OK&&other.cancelMechanic(a)==WorkshopLedger.MechanicResult.OK&&other.budget()==funds&&other.scrap()==4&&other.electronics()==2&&other.credits(a)==0,"Cancellation returns payment, no materials consumed");
        h.assertTrue(other.acceptMechanic(a,1)==WorkshopLedger.MechanicResult.OK,"Reopen cancelled work");
        for(int i=0;i<WorkshopLedger.DAY;i++)other.advance(true,false);
        h.assertTrue(other.mechanicJob()==null&&other.credits(a)==0&&other.profession(a,skill).xp()==0,"Expired job has no wage or XP");
        LogUtils.getLogger().info("CV_GT_PASS district_mechanic_orders");h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtMissionJournal(GameTestHelper h){
        var l=new WorkshopLedger();var a=UUID.randomUUID();var b=UUID.randomUUID();
        h.assertTrue(!MissionBoard.build(l,a).bound(),"No journal for unbound map");
        l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        l.publishCleanup(CleanupJob.Kind.MARKET,0);l.publishCleanup(CleanupJob.Kind.INCIDENT,1);
        var first=MissionBoard.build(l,a);
        h.assertTrue(MissionJournal.decode(first.encode()).equals(first)&&first.entries().size()==4,"Four professional views encode losslessly");
        var market=first.find(MissionJournal.Kind.MARKET).orElseThrow();
        h.assertTrue(market.primary()==MissionJournal.Action.ACCEPT&&market.acceptMax()==1&&market.pay()==12,"Market offer");
        var incident=first.find(MissionJournal.Kind.INCIDENT).orElseThrow();
        h.assertTrue(incident.state()==MissionJournal.State.LOCKED&&!incident.allows(MissionJournal.Action.ACCEPT,1,incident.token()),"Professional gate visible");
        h.assertTrue(l.acceptCleanup(CleanupJob.Kind.MARKET,a)==WorkshopLedger.CleanupResult.OK,"Reserve real offer");
        var active=MissionBoard.build(l,a).find(MissionJournal.Kind.MARKET).orElseThrow();
        var busy=MissionBoard.build(l,b).find(MissionJournal.Kind.MARKET).orElseThrow();
        h.assertTrue(active.owned()&&active.state()==MissionJournal.State.COLLECTING&&active.target()==MissionJournal.Target.MARKET_BIN&&!active.allows(MissionJournal.Action.ACCEPT,1,market.token()),"Changed quote cannot replay");
        h.assertTrue(busy.state()==MissionJournal.State.BUSY&&busy.pay()==0&&!MissionBoard.build(l,b).encode().contains(a.toString()),"No private owner leakage");
        var delivery=first.find(MissionJournal.Kind.DELIVERY).orElseThrow();
        h.assertTrue(delivery.allows(MissionJournal.Action.ACCEPT,1,delivery.token())&&!delivery.allows(MissionJournal.Action.ACCEPT,7,delivery.token()),"Bounded quantity");
        var id=UUID.randomUUID();h.assertTrue(l.reserveDelivery(id,a,1)&&l.pickUpDelivery(id,a,"merchant"),"Real cargo");
        var inTransit=MissionBoard.build(l,a).find(MissionJournal.Kind.DELIVERY).orElseThrow();
        h.assertTrue(inTransit.primary()==MissionJournal.Action.DELIVER&&inTransit.secondary()==MissionJournal.Action.RETURN&&inTransit.target()==MissionJournal.Target.TARO,"Custody target");
        h.assertTrue(l.acceptMechanic(b,1)==WorkshopLedger.MechanicResult.OK,"Real mechanic order");
        var own=MissionBoard.build(l,b).find(MissionJournal.Kind.MECHANIC).orElseThrow();
        h.assertTrue(own.primary()==MissionJournal.Action.WORK&&own.pay()==14&&own.allows(MissionJournal.Action.WORK,0,own.token())&&!own.allows(MissionJournal.Action.WORK,0,"old"),"Work quote");
        l=WorkshopLedger.load(l.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(MissionBoard.build(l,b).find(MissionJournal.Kind.MECHANIC).orElseThrow().token().equals(own.token()),"Stable identity through reload");
        var cleanupPin=MissionTracking.pin(active).orElseThrow();
        var cargoPin=MissionTracking.pin(inTransit).orElseThrow();
        h.assertTrue(cleanupPin.resolve(MissionBoard.build(l,a)).isPresent()&&cargoPin.resolve(MissionBoard.build(l,a)).isPresent(),"Resolve after reload");
        var trackedBag=new SimpleContainer(3);
        for(int i=0;i<3;i++)h.assertTrue(l.collectWaste(CleanupJob.Kind.MARKET,a,trackedBag,3)==WorkshopLedger.CleanupResult.OK,"Collection progresses");
        var ready=cleanupPin.resolve(MissionBoard.build(l,a)).orElseThrow();
        h.assertTrue(ready.state()==MissionJournal.State.READY&&ready.target()==MissionJournal.Target.NELA,"Marker returns to issuer");
        h.assertTrue(l.settleCleanup(CleanupJob.Kind.MARKET,a,false)==WorkshopLedger.CleanupResult.OK&&cleanupPin.resolve(MissionBoard.build(l,a)).isEmpty(),"Marker clears after settlement");
        h.assertTrue(cargoPin.resolve(MissionJournal.absent()).isEmpty()&&cargoPin.resolve(MissionBoard.build(l,b)).isEmpty(),"No marker across owners or unbound worlds");
        LogUtils.getLogger().info("CV_GT_PASS district_mission_tracking");
        LogUtils.getLogger().info("CV_GT_PASS district_mission_journal");h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtProfessionProfile(GameTestHelper h){
        var l=new WorkshopLedger();var a=UUID.randomUUID();var b=UUID.randomUUID();var skill=WorkshopLedger.Profession.RECOVERY;var job=ProfessionCatalog.Job.RECOVERY;
        h.assertTrue(!ProfessionProfileService.build(l,a,false).bound(),"No profile outside map");
        l.bindMap();l.awardProfession(a,skill,60);var profile=ProfessionProfileService.build(l,a,false);
        var entry=profile.find(job).orElseThrow();
        h.assertTrue(ProfessionProfile.decode(profile.encode()).equals(profile)&&profile.entries().size()==3,"Owner-only live catalogue");
        h.assertTrue(entry.level()==2&&entry.availableXp()==0&&entry.canClaim()&&!profile.reception(),"Rank and daily cap reflect ledger");
        h.assertTrue(ProfessionProfileService.build(l,b,false).find(job).orElseThrow().xp()==0&&profile.find(ProfessionCatalog.Job.RIPPERDOC).isEmpty(),"Other owner and planned roles excluded");
        var bag=new SimpleContainer(1);h.assertTrue(l.claimUniform(a,skill,bag,1)==WorkshopLedger.UniformResult.OK,"Real reward");
        l=WorkshopLedger.load(l.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        entry=ProfessionProfileService.build(l,a,false).find(job).orElseThrow();
        h.assertTrue(entry.uniform()&&!entry.canClaim()&&entry.daily()==60,"Claim and allowance survive reload");
        for(int i=0;i<WorkshopLedger.DAY;i++)l.advance(true,false);
        entry=ProfessionProfileService.build(l,a,false).find(job).orElseThrow();
        h.assertTrue(entry.daily()==0&&entry.availableXp()==60&&entry.xp()==60,"New day resets allowance not experience");
        LogUtils.getLogger().info("CV_GT_PASS district_profession_profile");h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtContactReputation(GameTestHelper h){
        var l=new WorkshopLedger();var a=UUID.randomUUID();var b=UUID.randomUUID();
        var mara=ContactStanding.Contact.MARA;var nela=ContactStanding.Contact.NELA;var taro=ContactStanding.Contact.TARO;
        var logistics=WorkshopLedger.Profession.LOGISTICS;
        l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        var id=UUID.randomUUID();
        h.assertTrue(l.reserveDelivery(id,a,1)&&l.pickUpDelivery(id,a,"merchant"),"Reserve and collect");
        h.assertTrue(l.contact(a,mara).points()==0&&l.contact(a,nela).points()==0,"No trust until settlement");
        h.assertTrue(l.completeDelivery(id,a,"workshop"),"Complete real delivery");
        h.assertTrue(l.contact(a,mara).points()==3&&l.contact(a,nela).points()==2&&l.contact(a,taro).points()==3,"Three distinct contacts");
        h.assertTrue(!l.completeDelivery(id,a,"workshop")&&l.contact(a,taro).completed()==1,"Replay cannot build trust");
        l.publishCleanup(CleanupJob.Kind.MARKET,0);h.assertTrue(l.acceptCleanup(CleanupJob.Kind.MARKET,b)==WorkshopLedger.CleanupResult.OK,"Other worker");
        var bag=new SimpleContainer(3);
        h.assertTrue(l.collectWaste(CleanupJob.Kind.MARKET,b,bag,3)==WorkshopLedger.CleanupResult.OK&&l.settleCleanup(CleanupJob.Kind.MARKET,b,true)==WorkshopLedger.CleanupResult.OK,"Partial cancellation");
        h.assertTrue(l.contact(b,nela).points()==0&&l.contact(b,mara).points()==0,"No trust from cancellation");
        // Fixture simulates historical completed jobs across active days; actual settlement checked above.
        l.recordContact(a,mara,12);l.recordContact(a,taro,12);l.awardProfession(a,logistics,60);l.awardProfession(b,logistics,60);
        for(int i=0;i<WorkshopLedger.DAY;i++)l.advance(true,false);
        l.recordContact(a,taro,12);l.awardProfession(a,logistics,60);l.awardProfession(b,logistics,60);
        for(int i=0;i<WorkshopLedger.DAY;i++)l.advance(true,false);
        l.recordContact(a,taro,5);
        h.assertTrue(l.preferredSupplier(a)&&!l.preferredSupplier(b)&&l.priorityProcurement(a),"Same skill, different relationships");
        int baseOffer=l.deliveryOffer(b),preferred=l.deliveryOffer(a);
        h.assertTrue(preferred>baseOffer&&preferred<=l.deliveryLimit(a),"Priority adds bounded demand");
        var registry=h.getLevel().registryAccess();l=WorkshopLedger.load(l.save(new CompoundTag(),registry),registry);
        h.assertTrue(l.preferredSupplier(a)&&l.deliveryOffer(a)==preferred&&l.contact(a,taro).points()==29,"Contact records survive reload");
        var profile=ProfessionProfileService.build(l,a,false);
        h.assertTrue(ProfessionProfile.decode(profile.encode()).equals(profile)&&profile.priority()&&profile.preferredSupplier()&&profile.contact(taro).orElseThrow().points()==29,"Owner profile shows real unlock");
        h.assertTrue(!ProfessionProfileService.build(l,b,false).preferredSupplier(),"No shared unlock");
        LogUtils.getLogger().info("CV_GT_PASS district_contact_reputation");h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtNpcDialogue(GameTestHelper h){
        var l=new WorkshopLedger();var a=UUID.randomUUID();var b=UUID.randomUUID();var token=UUID.randomUUID();
        l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        var shop=DialogueService.build(l,a,DialogueView.Speaker.NELA,true,token,id->true);
        h.assertTrue(DialogueView.decode(shop.encode()).equals(shop)&&!shop.allows(DialogueView.Action.BUY_SCRAP,token),"No funds quote");
        h.assertTrue(l.credits(a)==0&&l.merchantScrap()==6,"Opening is read-only");
        h.assertTrue(l.publishOffer(),"Supply offer");
        var mara=DialogueService.build(l,a,DialogueView.Speaker.MARA,true,token,id->true);
        h.assertTrue(mara.allows(DialogueView.Action.SUPPLY_ACCEPT,token)&&!mara.allows(DialogueView.Action.BUY_RATION,token),"Role-specific options");
        h.assertTrue(l.accept(a)==WorkshopLedger.Result.ACCEPTED,"Explicit acceptance");
        var active=DialogueService.build(l,a,DialogueView.Speaker.MARA,true,UUID.randomUUID(),id->true);
        h.assertTrue(active.allows(DialogueView.Action.SUPPLY_DELIVER,active.token())&&!active.allows(DialogueView.Action.SUPPLY_DELIVER,token),"Rotated quote");
        h.assertTrue(!DialogueService.build(l,b,DialogueView.Speaker.MARA,true,token,id->true).allows(DialogueView.Action.SUPPLY_ACCEPT,token),"Exclusive owner");
        h.assertTrue(!DialogueService.build(l,a,DialogueView.Speaker.MARA,false,token,id->true).allows(DialogueView.Action.SUPPLY_DELIVER,token),"Closed station");
        var bag=new SimpleContainer(4);bag.setItem(0,new ItemStack(WorkshopContent.SCRAP.get(),3));bag.setItem(1,new ItemStack(WorkshopContent.ELECTRONICS.get(),1));
        h.assertTrue(l.deliver(a,bag,4)==WorkshopLedger.Result.DELIVERED,"Real payment");
        var food=DialogueService.build(l,a,DialogueView.Speaker.IVO,true,token,id->true);
        h.assertTrue(food.allows(DialogueView.Action.BUY_RATION,token)&&l.credits(a)==70,"No automatic purchase");
        h.assertTrue(l.buyRation(a,bag,4)==WorkshopLedger.Trade.BOUGHT&&l.credits(a)==65,"Purchase only on action");
        var housing=DialogueService.build(l,a,DialogueView.Speaker.VERA,true,token,id->id==5);
        h.assertTrue(housing.allows(DialogueView.Action.RENT_05,token)&&!housing.allows(DialogueView.Action.RENT_06,token),"Only prepared unit");
        LogUtils.getLogger().info("CV_GT_PASS district_npc_dialogue");h.succeed();
    }
}
