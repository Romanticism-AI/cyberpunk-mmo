package dev.calleviva.workshop;

import com.mojang.logging.LogUtils;
import dev.calleviva.CalleViva;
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

@GameTestHolder(CalleViva.ID)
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
}
