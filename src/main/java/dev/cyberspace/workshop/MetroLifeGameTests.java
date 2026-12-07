package dev.cyberspace.workshop;

import dev.cyberspace.Cyberspace;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Cyberspace.ID)
@PrefixGameTestTemplate(false)
public final class MetroLifeGameTests {
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroCrimeQuota(GameTestHelper h){
        var crime=new MetroCrime();var a=UUID.randomUUID();var b=UUID.randomUUID();
        h.assertTrue(crime.take(a,MetroCrime.Site.CALDERAS,1),"First night raid");
        h.assertTrue(!crime.take(a,MetroCrime.Site.PUERTO,1)&&!crime.take(b,MetroCrime.Site.CALDERAS,1),"One per account and depot");
        var restored=new MetroCrime();restored.load(crime.save(),1);
        h.assertTrue(!restored.take(a,MetroCrime.Site.SUMIDERO,1)&&!restored.take(b,MetroCrime.Site.CALDERAS,1),"Persisted ownership and depletion");
        h.assertTrue(restored.take(b,MetroCrime.Site.PUERTO,1)&&restored.take(a,MetroCrime.Site.CALDERAS,2),"Distinct stock opportunity and next day");
        var security=new MilitechSecurity();security.recordTheft(a,10,true);
        h.assertTrue(security.flagged(a,10)&&!security.flagged(a,10+MilitechSecurity.ALERT),"Witnessed crime has temporary alert");
        var item=MetroCrime.stolenStack(WorkshopContent.SCRAP.get(),2);
        h.assertTrue(MetroCrime.stolen(item)&&!ResourceQuality.harvested(item),"Stolen provenance never counts as recovered");
        var inv=new net.minecraft.world.SimpleContainer(2);inv.setItem(0,item);
        h.assertTrue(MetroCrime.selectedStolen(inv,2,WorkshopContent.SCRAP.get(),1),"Legal retail recognizes stolen first unit");
        h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroHousingContract(GameTestHelper h){
        var beds=new java.util.HashSet<net.minecraft.core.BlockPos>();var stashes=new java.util.HashSet<net.minecraft.core.BlockPos>();
        for(int id=21;id<=HousingService.MAX;id++){
            var u=HousingService.unit(id);
            h.assertTrue(u!=null&&beds.add(u.bed())&&stashes.add(u.storage()),"Unique apartment and stash");
            h.assertTrue(MetroLife.nearUnit(Vec3.atCenterOf(u.entrance()),id),"Residence directory matches physical unit");
        }
        h.assertTrue(beds.size()==32&&HousingService.unit(53)==null,"Finite supply");
        h.succeed();
    }
}
