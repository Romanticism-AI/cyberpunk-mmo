package dev.cyberspace.workshop;

import dev.cyberspace.Cyberspace;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Cyberspace.ID)
@PrefixGameTestTemplate(false)
public final class MetroEventGameTests {
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void metroDemandQuota(GameTestHelper h){
        var e=new UrbanEvents();var k=UrbanEvents.Kind.WATER;
        var day0=new UrbanEvents.Offer(k,0,false);
        var a=UUID.randomUUID();var b=UUID.randomUUID();var c=UUID.randomUUID();var d=UUID.randomUUID();
        h.assertTrue(e.mark(day0,a,true)&&!e.mark(day0,a,true),"One account cannot repeat same turn");
        h.assertTrue(e.mark(day0,b,true)&&e.remaining(k,0,true)==1,"Two distinct participants, one slot remains");
        var persisted=new UrbanEvents();persisted.load(e.save(),0);
        h.assertTrue(!persisted.mark(day0,a,true)&&persisted.mark(day0,c,true),"Persistence retains participant and accepts third");
        h.assertTrue(!persisted.mark(day0,d,true)&&persisted.settled(k,0,true),"Global capacity capped");
        h.assertTrue(persisted.mark(new UrbanEvents.Offer(k,1,false),a,true)&&persisted.remaining(k,1,true)==2,"Next active day resets quota");
        var legacy=new UrbanEvents();h.assertTrue(legacy.mark(day0)&&!legacy.mark(day0),"V6 settlement unchanged");
        h.succeed();
    }
}
