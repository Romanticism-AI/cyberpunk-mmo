package dev.cyberspace.workshop;

import com.mojang.logging.LogUtils;
import dev.cyberspace.Cyberspace;
import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static dev.cyberspace.workshop.DistrictTalents.Talent;
import static dev.cyberspace.workshop.DistrictTalents.Result;

@GameTestHolder(Cyberspace.ID)
@PrefixGameTestTemplate(false)
public final class DistrictTalentGameTests {
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtTalents(GameTestHelper h){
        var a=UUID.randomUUID();var b=UUID.randomUUID();var l=new WorkshopLedger();var t=new DistrictTalents();
        h.assertTrue(t.unlock(l,a,Talent.STREET_LEGS)==Result.OFFLINE,"Requires district");
        l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(t.unlock(l,a,Talent.STREET_LEGS)==Result.NO_POINTS,"No free points");
        var cancelled=UUID.randomUUID();h.assertTrue(l.reserveDelivery(cancelled,a,1)&&l.cancelDeliveryReservation(cancelled,a),"Cancelled delivery");
        h.assertTrue(t.available(l,a)==0,"Cancellation cannot earn point");
        for(int i=0;i<3;i++){
            var id=UUID.randomUUID();h.assertTrue(l.reserveDelivery(id,a,1)&&l.pickUpDelivery(id,a,"merchant")&&l.completeDelivery(id,a,"workshop"),"Actual settled job");
        }
        h.assertTrue(t.available(l,a)==2&&t.available(l,b)==0,"Milestones and isolation");
        h.assertTrue(t.unlock(l,a,Talent.SOFT_LANDING)==Result.PREREQUISITE,"Requires parent");
        h.assertTrue(t.unlock(l,a,Talent.STREET_LEGS)==Result.OK&&t.unlock(l,a,Talent.STREET_LEGS)==Result.OWNED,"Idempotent purchase");
        h.assertTrue(t.unlock(l,a,Talent.SOFT_LANDING)==Result.NO_POINTS,"No overspend");
        h.assertTrue(t.unlock(l,a,Talent.TOUGH_SKIN)==Result.OK&&t.available(l,a)==0,"Independent path");
        var reg=h.getLevel().registryAccess();t=DistrictTalents.load(t.save(new CompoundTag(),reg),reg);
        h.assertTrue(t.active(l,a).equals(EnumSet.of(Talent.STREET_LEGS,Talent.TOUGH_SKIN))&&t.active(l,b).isEmpty(),"Persistent private talents");
        h.assertTrue(t.active(new WorkshopLedger(),a).isEmpty(),"Fail closed without ledger");
        h.assertTrue(DistrictTalents.earned(21)==6&&DistrictTalents.next(21)==-1,"Stage cap");
        var npc=Cyberspace.WORKER.get().create(h.getLevel());h.assertTrue(npc!=null,"Attribute probe");
        double speed=npc.getAttributeValue(Attributes.MOVEMENT_SPEED);
        DistrictTalentRuntime.apply(npc,EnumSet.of(Talent.STREET_LEGS));
        DistrictTalentRuntime.apply(npc,EnumSet.of(Talent.STREET_LEGS));
        h.assertTrue(Math.abs(npc.getAttributeValue(Attributes.MOVEMENT_SPEED)-speed*1.04)<.0001,"Modifier applied exactly once");
        DistrictTalentRuntime.apply(npc,EnumSet.noneOf(Talent.class));
        h.assertTrue(Math.abs(npc.getAttributeValue(Attributes.MOVEMENT_SPEED)-speed)<.0001,"Modifier removed");
        npc.discard();
        LogUtils.getLogger().info("CV_GT_PASS district_talents");h.succeed();
    }
}
