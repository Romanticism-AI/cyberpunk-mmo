package dev.cyberspace.workshop;

import dev.cyberspace.Cyberspace;
import java.util.UUID;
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
public final class FreshProduceGameTests {
    private static WorkshopLedger scenario(GameTestHelper h,int rations,int funds){
        var l=new WorkshopLedger();l.bindMap();l.enableSewer();l.enableBioFood();l.enableAgriculture();
        for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);
        tag.putInt("Rations",rations);tag.putInt("FoodBudget",funds);
        return WorkshopLedger.load(tag,reg);
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void freshProduce(GameTestHelper h){
        var farmer=UUID.randomUUID();var l=scenario(h,20,100);var bag=new SimpleContainer(6);
        bag.setItem(0,ResourceQuality.stack(Items.BEETROOT,5,0));
        bag.setItem(1,ResourceQuality.stack(Items.BEETROOT,1,1));
        bag.setItem(2,ResourceQuality.stack(Items.BEETROOT,1,2));
        h.assertTrue(l.freshProduceCheck(farmer,bag,6)==WorkshopLedger.Trade.NO_STOCK&&bag.getItem(1).getCount()==1,"no partial lot consumed");
        bag.setItem(3,ResourceQuality.stack(Items.BEETROOT,1,3));
        h.assertTrue(l.freshProducePay(bag,6)==15&&l.sellFreshProduce(farmer,bag,6)==WorkshopLedger.Trade.SOLD,"mixed clean grades quote and settle");
        h.assertTrue(l.foodBudget()==85&&l.credits(farmer)==15&&l.freshIngredients()==1&&bag.getItem(0).getCount()==5&&bag.getItem(1).isEmpty()&&bag.getItem(2).isEmpty()&&bag.getItem(3).isEmpty(),"exact clean inputs removed; cash conserved");
        h.assertTrue(!l.canPrepareFresh(),"one portion remains for trained player during early work hours");
        bag.setItem(1,new ItemStack(Items.BEETROOT,6));
        h.assertTrue(l.sellFreshProduce(farmer,bag,6)==WorkshopLedger.Trade.SOLD&&l.credits(farmer)==27&&l.freshIngredients()==2&&bag.getItem(1).getCount()==3,"second portion only");
        h.assertTrue(l.sellFreshProduce(farmer,bag,6)==WorkshopLedger.Trade.FULL&&bag.getItem(1).getCount()==3,"cap is not infinite buyer");
        var reg=h.getLevel().registryAccess();l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);
        h.assertTrue(l.prepareFresh()&&l.freshIngredients()==1&&l.menuStock(MenuFood.FRESH)==1&&!l.prepareFresh(),"NPC transforms one physical portion");
        h.assertTrue(l.freshProduceCheck(farmer,bag,6)==WorkshopLedger.Trade.FULL,"finished meal also occupies demand capacity");
        h.assertTrue(l.buyMenu(farmer,bag,6,MenuFood.FRESH)==WorkshopLedger.Trade.BOUGHT&&l.menuStock(MenuFood.FRESH)==0&&l.credits(farmer)==0&&InventoryOps.count(bag,6,WorkshopContent.FRESH_MEAL.get())==1,"real meal sale releases pantry capacity");
        var poor=scenario(h,20,41);h.assertTrue(poor.freshProduceCheck(farmer,bag,6)==WorkshopLedger.Trade.NO_FUNDS,"budget floor");
        var crisis=scenario(h,4,100);h.assertTrue(crisis.freshProduceCheck(farmer,bag,6)==WorkshopLedger.Trade.INVALID,"emergency spending prioritizes staple foods");
        var fallback=scenario(h,20,100);
        while(fallback.activeTicks()<WorkshopLedger.DAY)fallback.advance(true,false);
        h.assertTrue(fallback.freshIngredients()==1,"one paid import when local shelf is empty");
        while(fallback.activeTicks()<2L*WorkshopLedger.DAY)fallback.advance(true,false);
        h.assertTrue(fallback.freshIngredients()==1,"no accumulation of competing imports");
        System.out.println("CV_GT_PASS district_fresh_produce");h.succeed();
    }
}
