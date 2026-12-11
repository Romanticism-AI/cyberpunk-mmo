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
        h.assertTrue(beds.size()==40&&HousingService.unit(61)==null,"Finite supply");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroCivilianSchedules(GameTestHelper h){
        var ids=new java.util.HashSet<String>();var positions=new java.util.HashSet<net.minecraft.core.BlockPos>();
        h.assertTrue(MetroLife.EMPLOYEES.stream().map(e->e.name().split(" · ")[0]).distinct().count()==MetroLife.EMPLOYEES.size(),"No ambiguous duplicate personal names in metropolitan register");
        h.assertTrue(MetroPopulation.ALL.size()==14&&MetroLife.EMPLOYEES.size()==62,"Fourteen scheduled civilians, 62 metropolitan identities");
        h.assertTrue(MetroLife.EMPLOYEES.stream().anyMatch(e->e.key().equals("TRAUMA_DESK")&&e.terminal().equals(MetroTrauma.DESK))&&MetroLife.EMPLOYEES.stream().anyMatch(e->e.key().equals("TRAUMA_BENCH")&&e.terminal().equals(MetroTrauma.BENCH)),"Corporate staff own two distinct physical stations");
        for(var route:MetroNeighborhoodWater.Route.values())h.assertTrue(MetroLife.EMPLOYEES.stream().anyMatch(e->e.terminal().equals(route.terminal)&&e.name().startsWith(route.attendant+" ·")),"Physical neighborhood attendant: "+route.label);
        for(var visit:MetroNeighborhoodWater.Visit.values())h.assertTrue(MetroPopulation.byKey(visit.employee)!=null&&visit.queue.equals(visit.route.terminal.south()),"Named resident and physical queue");
        h.assertTrue(MetroLife.EMPLOYEES.stream().anyMatch(e->e.key().equals("SOCIAL_HOST")&&e.terminal().equals(MetroSocialRun.DESK)),"Lex has a canonical physical venue");
        for(var routine:MetroPopulation.ALL){
            var e=MetroLife.EMPLOYEES.stream().filter(n->n.key().equals(routine.key())).findFirst().orElseThrow();
            h.assertTrue(ids.add(routine.key())&&positions.add(e.station())&&positions.add(e.rest())&&positions.add(routine.social()),"Unique civilian stops");
            h.assertTrue(routine.target(e,0).equals(e.rest())&&routine.target(e,routine.leave()).equals(e.station())&&routine.target(e,routine.visit()).equals(routine.social())&&routine.target(e,routine.returnAt()).equals(e.rest()),"Daily transitions");
            h.assertTrue(routine.target(e,WorkshopLedger.DAY+routine.visit()).equals(routine.social()),"Repeat only daily routine, not identity");
        }
        h.assertTrue(MetroPopulation.ALL.stream().map(MetroPopulation.Routine::leave).distinct().count()>=8,"Staggered movement rather than one synchronized crowd");
        h.succeed();
    }
}
