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
public final class IndustrialEconomyGameTests {
    private static WorkshopLedger fixture(GameTestHelper h,UUID id){
        var l=new WorkshopLedger();l.bindMap();l.enableSewer();l.enableBioFood();l.enableAgriculture();
        for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        var reg=h.getLevel().registryAccess();var tag=l.save(new CompoundTag(),reg);
        var balances=tag.getCompound("Balances");balances.putInt(id.toString(),200);tag.put("Balances",balances);
        var xp=tag.getCompound("CharacterXP");xp.putInt(id.toString(),DistrictBalance.threshold(15));tag.put("CharacterXP",xp);
        for(String skill:new String[]{"Recovery","Chemist"}){
            var p=tag.getCompound(skill+"Progress");var row=new CompoundTag();row.putInt("XP",DistrictBalance.professionThreshold(3));row.putLong("Day",DistrictBalance.day());p.put(id.toString(),row);tag.put(skill+"Progress",p);
        }
        var ag=tag.getCompound("Agriculture");var practices=ag.getCompound("Practices");practices.putInt(id.toString(),3);ag.put("Practices",practices);tag.put("Agriculture",ag);
        return WorkshopLedger.load(tag,reg);
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void industrialEconomy(GameTestHelper h){
        var id=UUID.randomUUID();var l=fixture(h,id);var a=l.agriculture;var bag=new SimpleContainer(8);
        bag.setItem(0,ResourceQuality.harvested(WorkshopContent.SUBSTRATE.get(),2,1,3));
        h.assertTrue(a.supplyFilter(l,id,bag,8,0)==DistrictAgriculture.Result.BUSY,"no invented procurement before real demand");
        bag.setItem(1,new ItemStack(WorkshopContent.RAW_WATER.get(),12));
        for(int i=0;i<12;i++)h.assertTrue(a.filter(l,id,bag,8)==DistrictAgriculture.Result.OK,"paid treatment");
        h.assertTrue(a.filterDemand()==12&&a.utilityFunds()==48&&l.credits(id)==152,"actual treatment builds treasury and demand");
        h.assertTrue(a.supplyFilter(l,id,bag,8,0)==DistrictAgriculture.Result.OK&&a.filterCharges()==16&&a.utilityFunds()==8&&l.credits(id)==192&&bag.getItem(0).getCount()==1,"one physical T3 input; funds conserved");
        h.assertTrue(a.supplyFilter(l,id,bag,8,0)==DistrictAgriculture.Result.BUSY,"no repeated purchase while stocked");
        var reg=h.getLevel().registryAccess();l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);a=l.agriculture;
        h.assertTrue(a.filterFee()==3&&a.filterCharges()==16,"filter state persists");
        bag.setItem(1,new ItemStack(WorkshopContent.RAW_WATER.get(),1));
        h.assertTrue(a.filter(l,id,bag,8)==DistrictAgriculture.Result.OK&&a.filterCharges()==15&&a.utilityFunds()==11&&l.credits(id)==189,"discount consumes one machine charge and one raw bottle");
        var materials=new SimpleContainer(8);
        materials.setItem(0,new ItemStack(WorkshopContent.SCRAP.get(),20));materials.setItem(1,new ItemStack(WorkshopContent.ELECTRONICS.get(),14));
        var t=RecoveryTiers.Tool.CIRCUIT;
        h.assertTrue(!RecoveryTiers.canMake(l,id,materials,8,t)&&!RecoveryTiers.make(l,id,materials,8,t)&&materials.getItem(0).getCount()==20,"T1-only stock cannot build T3");
        materials.setItem(2,ResourceQuality.harvested(WorkshopContent.SCRAP.get(),2,1,2));
        materials.setItem(3,ResourceQuality.harvested(WorkshopContent.ELECTRONICS.get(),5,1,2));
        h.assertTrue(!RecoveryTiers.canMake(l,id,materials,8,t),"precision part required");
        materials.setItem(4,ResourceQuality.harvested(WorkshopContent.ELECTRONICS.get(),1,2,2));
        materials.setItem(5,ResourceQuality.harvested(WorkshopContent.ELECTRONICS.get(),1,3,3));
        h.assertTrue(RecoveryTiers.canMake(l,id,materials,8,t)&&RecoveryTiers.make(l,id,materials,8,t)&&materials.getItem(0).getCount()==10&&materials.getItem(1).getCount()==5&&materials.getItem(3).getCount()==1&&materials.getItem(5).getCount()==1,"consume exact T2 slots; preserve rare T3");
        int toolSlot=DistrictAgriculture.firstSlot(materials,8,t.item());var used=materials.getItem(toolSlot).copy();used.setDamageValue(t.durability/2);materials.setItem(toolSlot,used);
        // Use an isolated maintenance inventory to verify material and damage conservation.
        var maintenance=new SimpleContainer(6);maintenance.setItem(0,used);maintenance.setItem(1,new ItemStack(WorkshopContent.SCRAP.get(),3));maintenance.setItem(2,new ItemStack(WorkshopContent.ELECTRONICS.get(),3));
        h.assertTrue(!RecoveryTiers.repair(l,id,maintenance,6,t)&&maintenance.getItem(0).getDamageValue()==70&&maintenance.getItem(1).getCount()==3,"T1 alone cannot repair industrial electronics");
        maintenance.setItem(3,ResourceQuality.harvested(WorkshopContent.SCRAP.get(),1,1,2));maintenance.setItem(4,ResourceQuality.harvested(WorkshopContent.ELECTRONICS.get(),1,1,2));
        h.assertTrue(RecoveryTiers.repair(l,id,maintenance,6,t)&&maintenance.getItem(0).getDamageValue()==0&&maintenance.getItem(1).getCount()==1&&maintenance.getItem(2).getCount()==1&&maintenance.getItem(3).isEmpty()&&maintenance.getItem(4).isEmpty(),"one atomic repair uses exact tiers");
        var serum=new SimpleContainer(8);serum.setItem(0,ResourceQuality.harvested(WorkshopContent.BAT_GUANO.get(),1,0,2));serum.setItem(1,ResourceQuality.harvested(WorkshopContent.SUBSTRATE.get(),1,1,3));
        serum.setItem(2,new ItemStack(WorkshopContent.FILTERED_WATER.get(),3));serum.setItem(3,new ItemStack(Items.GLASS_BOTTLE,6));serum.setItem(4,new ItemStack(Items.BEETROOT_SEEDS));
        h.assertTrue(a.serumBatch(l,id,serum,8,0)==DistrictAgriculture.Result.NO_INPUT&&a.serumBatch(l,id,serum,8,1)==DistrictAgriculture.Result.OK,"exact selected clean fertilizer only");
        var full=new SimpleContainer(4);full.setItem(0,ResourceQuality.harvested(WorkshopContent.SUBSTRATE.get(),2,1,3));full.setItem(1,new ItemStack(WorkshopContent.FILTERED_WATER.get(),3));full.setItem(2,new ItemStack(Items.GLASS_BOTTLE,7));full.setItem(3,new ItemStack(Items.STONE,64));
        h.assertTrue(a.serumBatch(l,id,full,4,0)==DistrictAgriculture.Result.FULL&&full.getItem(0).getCount()==2&&full.getItem(1).getCount()==3&&full.getItem(2).getCount()==7,"full inventory cannot consume the batch");
        int serumSlot=DistrictAgriculture.firstSlot(serum,8,WorkshopContent.GROWTH_SERUM.get());
        h.assertTrue(serumSlot>=0&&serum.getItem(serumSlot).getCount()==8&&ResourceQuality.tier(serum.getItem(serumSlot))==3&&InventoryOps.count(serum,8,Items.GLASS_BOTTLE)==0&&InventoryOps.count(serum,8,WorkshopContent.FILTERED_WATER.get())==1,"bottles and water accounted; tier retained");
        h.assertTrue(a.plantSelected(l,id,2,serum,8,true,serumSlot)==DistrictAgriculture.Result.OK&&a.plot(2).yield()==10&&InventoryOps.count(serum,8,WorkshopContent.GROWTH_SERUM.get())==7&&InventoryOps.count(serum,8,Items.GLASS_BOTTLE)==2,"one dose, no stacking, protected yield bounded");
        System.out.println("CV_GT_PASS district_industrial_economy");h.succeed();
    }
}
