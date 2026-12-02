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
public final class CivicProcurementGameTests {
    private static WorkshopLedger scenario(GameTestHelper h,int rations,int protein,int funds){
        var l=new WorkshopLedger();l.bindMap();l.enableSewer();l.enableBioFood();l.enableAgriculture();
        for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);
        tag.putInt("Rations",rations);tag.putInt("FoodBudget",funds);
        var food=tag.getCompound("FoodProduction");food.putInt("Protein",protein);tag.put("FoodProduction",food);
        return WorkshopLedger.load(tag,reg);
    }
    private static void sell(GameTestHelper h,WorkshopLedger l,UUID id,int grade){
        var inv=new SimpleContainer(2);inv.setItem(0,ResourceQuality.harvested(WorkshopContent.BAT_GUANO.get(),1,grade,2));
        h.assertTrue(l.sellFertilizer(id,inv,2,false)==WorkshopLedger.Trade.SOLD&&inv.isEmpty(),"finite incoming fertilizer");
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void civicProcurement(GameTestHelper h){
        var ada=UUID.randomUUID();var seller=UUID.randomUUID();var reg=h.getLevel().registryAccess();
        var l=scenario(h,4,2,100);
        sell(h,l,seller,0);h.assertTrue(l.civicFertilizerKey()<0&&!l.purchaseCivicFertilizer(),"contaminated lot is not a civic purchase");
        sell(h,l,seller,1);
        int market=l.merchantBudget(),food=l.foodBudget();
        h.assertTrue(l.civicFertilizerKey()==29&&l.purchaseCivicFertilizer()&&l.civicGarden.nutrient()&&l.lotStock(29)==0&&l.lotStock(28)==1,"transfer exactly one clean lot");
        h.assertTrue(l.foodBudget()==food-31&&l.merchantBudget()==market+31&&!l.purchaseCivicFertilizer(),"cash conserved, no double purchase");
        l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);
        h.assertTrue(l.civicGarden.nutrient(),"physical cargo survives restart");
        var bag=new SimpleContainer(2);bag.setItem(0,new ItemStack(Items.BEETROOT_SEEDS));bag.setItem(1,new ItemStack(WorkshopContent.FILTERED_WATER.get()));
        h.assertTrue(l.agriculture.plant(l,seller,CivicGarden.PLOT,bag,2,true)==DistrictAgriculture.Result.LOCKED&&InventoryOps.count(bag,2,Items.BEETROOT_SEEDS)==1,"community plot reserved; no input lost");
        int water=l.agriculture.drinkingStock(),seeds=l.agriculture.supplies();
        h.assertTrue(l.civicGarden.plant(l,ada)&&!l.civicGarden.nutrient()&&l.agriculture.drinkingStock()==water-1&&l.agriculture.supplies()==seeds-1,"consume carried nutrient, water and seeds");
        var plot=l.agriculture.plot(CivicGarden.PLOT);
        h.assertTrue(plot.yield()==4&&plot.ready()-plot.started()==4080,"fertilized civic growth");
        h.assertTrue(l.agriculture.harvest(l,seller,CivicGarden.PLOT,bag,2)==DistrictAgriculture.Result.LOCKED&&!l.civicGarden.harvest(l,ada),"no theft or premature harvest");
        for(int i=0;i<4080;i++)l.advance(true,false);
        h.assertTrue(l.civicGarden.harvest(l,ada)&&l.civicGarden.cargo()==4&&l.civicGarden.stock()==0,"harvest does not teleport");
        l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);
        h.assertTrue(l.civicGarden.deliver(l)&&l.civicGarden.stock()==4&&l.civicGarden.cargo()==0&&!l.civicGarden.deliver(l),"delivery once across restart");
        var normal=scenario(h,8,2,100);sell(h,normal,seller,1);
        h.assertTrue(!normal.purchaseCivicFertilizer()&&normal.lotStock(29)==1,"no unnecessary procurement");
        var low=scenario(h,4,2,60);sell(h,low,seller,1);
        h.assertTrue(!low.purchaseCivicFertilizer()&&low.lotStock(29)==1&&low.foodBudget()==60,"reserve protected");
        var overnight=scenario(h,4,2,100);sell(h,overnight,seller,1);sell(h,overnight,seller,0);
        while(overnight.activeTicks()<WorkshopLedger.DAY)overnight.advance(true,false);
        h.assertTrue(overnight.lotStock(29)==1&&overnight.lotStock(28)==0,"night export preserves one useful local lot and sells surplus");
        System.out.println("CV_GT_PASS district_civic_procurement");h.succeed();
    }
}
