package dev.cyberspace.workshop;
import com.mojang.logging.LogUtils;
import dev.cyberspace.Cyberspace;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Cyberspace.ID)
@PrefixGameTestTemplate(false)
public final class LinkReputationGameTests {
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtLinkReputation(GameTestHelper h){
        var a=UUID.randomUUID();var b=UUID.randomUUID();
        var l=new WorkshopLedger();var p=new LinkPersonalData();
        l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        l.publishCleanup(CleanupJob.Kind.MARKET,0);
        h.assertTrue(DistrictInboxService.reachableNotices(l,p,a).isEmpty(),"Fresh player receives no cold spam");
        p.discover(b,LinkPersonalData.Contact.NELA,true);
        h.assertTrue(DistrictInboxService.reachableNotices(l,p,b).stream().anyMatch(n->n.channel()==LinkInboxData.Channel.MARKET_OFFER),"Meeting unlocks relevant offers");
        var cancelled=UUID.randomUUID();
        h.assertTrue(l.reserveDelivery(cancelled,a,1)&&l.cancelDeliveryReservation(cancelled,a),"Cancelled job");
        h.assertTrue(l.completedDistrictJobs(a)==0,"Cancel does not grant renown");
        for(int i=0;i<3;i++){
            var id=UUID.randomUUID();
            h.assertTrue(l.reserveDelivery(id,a,1),"Reserve cargo");
            h.assertTrue(DistrictInboxService.reachableNotices(l,p,a).stream().anyMatch(n->n.channel()==LinkInboxData.Channel.DELIVERY_ACTIVE),"Assigned partner may introduce themselves");
            h.assertTrue(l.pickUpDelivery(id,a,"merchant")&&l.completeDelivery(id,a,"workshop"),"Settle cargo");
            h.assertTrue(!l.completeDelivery(id,a,"workshop"),"Cannot repeat settlement");
        }
        h.assertTrue(l.completedDistrictJobs(a)==3&&l.completedDistrictJobs(b)==0,"Actual private completed count");
        h.assertTrue(l.deliveryOffer(a)==0&&l.deliveryOffer(b)>0,"Daily ordinary quota blocks only the worker who used it");
        h.assertTrue(l.produceOne()&&l.produceOne()&&l.electronics()==0&&l.publishOffer()&&!l.supplyPriority(),"Real industrial shortage first generates an ordinary offer");
        for(int tick=0;tick<=WorkshopLedger.PHASE;tick++)l.advance(true,false);
        h.assertTrue(l.prioritySupplyReady()&&l.publishOffer()&&l.supplyPriority()&&l.canAcceptJob(a,true),"Independent emergency remains possible after the full grace period");
        var invitation=DistrictInboxService.reachableNotices(l,p,a).stream().filter(n->n.sender().equals("Mara")&&n.channel()==LinkInboxData.Channel.FIXER_OFFER).findFirst().orElseThrow();
        h.assertTrue(invitation.body().startsWith("He oído"),"Unknown Fixer introduces herself based on work");
        p.record(a,invitation,l.activeTicks());
        h.assertTrue(p.known(a,LinkPersonalData.Contact.MARA)&&!p.contacts(a).get(LinkPersonalData.Contact.MARA).met(),"Referral unlocks without fake meeting");
        h.assertTrue(!p.known(a,LinkPersonalData.Contact.NELA),"Unrelated merchant remains locked");
        var reg=h.getLevel().registryAccess();
        l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);
        p=LinkPersonalData.load(p.save(new CompoundTag(),reg),reg);
        h.assertTrue(l.completedDistrictJobs(a)==3&&p.known(a,LinkPersonalData.Contact.MARA),"Renown and introduction persist");
        LogUtils.getLogger().info("CV_GT_PASS district_link_reputation");h.succeed();
    }
}
