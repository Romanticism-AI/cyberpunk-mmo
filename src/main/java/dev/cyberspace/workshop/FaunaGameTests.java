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
public final class FaunaGameTests {
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void faunaTierIntegration(GameTestHelper h){
        var w=new WorkshopLedger();w.bindMap();w.enableSewer();w.enableBioFood();w.enableAgriculture();
        var id=UUID.randomUUID();var inv=new SimpleContainer(4);
        var guano=BatColony.GUANO.getFirst();var other=BatColony.GUANO.getLast();
        var seed=new CompoundTag();seed.putIntArray("GuanoPatches",new int[]{1,2});w.batColony.load(seed,0);
        var block=RecoveryTiers.node(guano,WorkshopContent.GUANO_NODE.get());var scoop=new ItemStack(WorkshopContent.RECOVERY_SCOOP.get());var cutter=new ItemStack(WorkshopContent.RECOVERY_CUTTER.get());
        h.assertTrue(!RecoveryTiers.allowedFor(block,5,5,scoop)&&!RecoveryTiers.allowedFor(block,6,1,scoop)&&!RecoveryTiers.allowedFor(block,15,3,cutter)&&RecoveryTiers.allowedFor(block,6,2,scoop),"Independent character, profession and exact tool gates");
        inv.setItem(0,new ItemStack(Items.STONE,64));var full=new SimpleContainer(1);full.setItem(0,new ItemStack(Items.STONE,64));
        h.assertTrue(w.agriculture.recoverGuano(w,guano,full,1,1)==DistrictAgriculture.Result.FULL&&w.batColony.guano(guano)==1,"No stock consumed when inventory full");
        h.assertTrue(w.agriculture.recoverGuano(w,guano,inv,4,2)==DistrictAgriculture.Result.OK&&w.batColony.guano(guano)==0&&w.batColony.guano(other)==2&&ResourceQuality.quote(inv,4,WorkshopContent.BAT_GUANO.get(),1,20)==24,"Spatial stock and tier quality");
        var reg=h.getLevel().registryAccess();w=WorkshopLedger.load(w.save(new CompoundTag(),reg),reg);
        h.assertTrue(w.batColony.guano(guano)==0&&w.batColony.guano(other)==2,"Independent guano patch persistence");
        var mutants=new SewerEcology();mutants.waste(12);
        h.assertTrue(!mutants.produceCondensed(0,1)&&mutants.produceCondensed(0,2)&&mutants.organic()==9&&!mutants.produceCondensed(3599,2)&&mutants.produceCondensed(3600,2),"Condensation needs living mutants, waste and time");
        var bat=Cyberspace.SEWER_BAT.get().create(h.getLevel());h.assertTrue(bat!=null,"Native registered bat");if(bat!=null)bat.discard();
        h.assertTrue(ResourceAccess.hunt(1,1)&&!ResourceAccess.hunt(5,2)&&ResourceAccess.hunt(6,2)&&!ResourceAccess.hunt(14,3),"Fauna level boundaries");
        h.succeed();
    }
}
