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
public final class LinkReplyGameTests {
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtLinkReplies(GameTestHelper h){
        var a=UUID.randomUUID();var b=UUID.randomUUID();
        var l=new WorkshopLedger();var p=new LinkPersonalData();var replies=new LinkReplies();
        l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        p.discover(a,LinkPersonalData.Contact.MARA,true);
        var offer=DistrictInboxService.reachableNotices(l,p,a).stream().filter(n->n.channel()==LinkInboxData.Channel.DELIVERY_OFFER).findFirst().orElseThrow();
        int funds=l.credits(a),budget=l.budget(),stock=l.scrap();
        h.assertTrue(replies.choose(l,p,a,offer.channel(),offer.key(),LinkReplies.Choice.INTERESTED)==LinkReplies.Result.OK,"Interest stored");
        h.assertTrue(replies.choose(l,p,a,offer.channel(),offer.key(),LinkReplies.Choice.INTERESTED)==LinkReplies.Result.UNCHANGED,"Repeated click idempotent");
        h.assertTrue(replies.choose(l,p,b,offer.channel(),offer.key(),LinkReplies.Choice.INTERESTED)==LinkReplies.Result.STALE,"Unknown recipient denied");
        h.assertTrue(replies.choose(l,p,a,offer.channel(),"wrong",LinkReplies.Choice.INTERESTED)==LinkReplies.Result.STALE,"Stale message denied");
        h.assertTrue(replies.choose(l,p,a,LinkInboxData.Channel.RECEIPT,"wrong",LinkReplies.Choice.INTERESTED)==LinkReplies.Result.INVALID,"Receipt is not offer");
        h.assertTrue(l.activeDelivery(a)==null&&l.credits(a)==funds&&l.budget()==budget&&l.scrap()==stock,"Interest grants no reservation or reward");
        var reg=h.getLevel().registryAccess();
        replies=LinkReplies.load(replies.save(new CompoundTag(),reg),reg);
        h.assertTrue(replies.reply(a,offer).choice()==LinkReplies.Choice.INTERESTED&&replies.reply(b,offer)==null,"Private persistent reply");
        h.assertTrue(replies.choose(l,p,a,offer.channel(),offer.key(),LinkReplies.Choice.LATER)==LinkReplies.Result.OK,"Player may change mind");
        var lot=UUID.randomUUID();
        h.assertTrue(l.reserveDelivery(lot,a,1),"Real reservation");
        h.assertTrue(replies.choose(l,p,a,offer.channel(),offer.key(),LinkReplies.Choice.INTERESTED)==LinkReplies.Result.STALE,"Unavailable offer cannot be answered");
        h.assertTrue(l.linkReceipts(a).isEmpty(),"Reservation produces no receipt");
        h.assertTrue(l.pickUpDelivery(lot,a,"merchant")&&l.completeDelivery(lot,a,"workshop"),"Real settlement");
        h.assertTrue(!l.completeDelivery(lot,a,"workshop"),"No repeated settlement");
        h.assertTrue(l.linkReceipts(a).size()==1&&l.linkReceipts(a).getFirst().credits()==2&&l.linkReceipts(b).isEmpty(),"Exact private settlement receipt");
        h.assertTrue(DistrictInboxService.reachableNotices(l,p,a).stream().anyMatch(n->n.channel()==LinkInboxData.Channel.RECEIPT),"Recipient receives acknowledgement");
        l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);
        h.assertTrue(l.linkReceipts(a).size()==1&&l.linkReceipts(a).getFirst().credits()==2,"Receipt survives restart");
        var journal=new LinkReceipts();
        for(int i=0;i<20;i++)journal.add(a,LinkReceipts.Kind.DELIVERY,i,i);
        h.assertTrue(journal.forPlayer(a).size()==16&&journal.forPlayer(a).getFirst().credits()==4,"Bounded receipt journal");
        LogUtils.getLogger().info("CV_GT_PASS district_link_replies");h.succeed();
    }
}
