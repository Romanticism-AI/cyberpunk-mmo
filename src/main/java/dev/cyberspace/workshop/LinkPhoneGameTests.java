package dev.cyberspace.workshop;
import com.mojang.logging.LogUtils;
import dev.cyberspace.Cyberspace;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Cyberspace.ID)
@PrefixGameTestTemplate(false)
public final class LinkPhoneGameTests {
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtLinkPhone(GameTestHelper h){
        var a=UUID.randomUUID();var b=UUID.randomUUID();var l=new WorkshopLedger();
        var personal=new LinkPersonalData();var inbox=new LinkInboxData();var replies=new LinkReplies();
        h.assertTrue(!DistrictInboxService.phoneView(l,personal,inbox,replies,a,0,0).signal(),"Legacy offline");
        l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        personal.discover(a,LinkPersonalData.Contact.MARA,true);
        var view=DistrictInboxService.phoneView(l,personal,inbox,replies,a,0,0);
        h.assertTrue(view.signal()&&!view.messages().isEmpty()&&view.contacts().size()==1,"Personal view");
        h.assertTrue(view.messages().stream().allMatch(LinkPhoneView.Row::unread),"Opening is not reading");
        h.assertTrue(LinkPhoneView.decode(view.encode()).equals(view),"Snapshot codec round trip");
        var n=view.messages().getFirst();
        h.assertTrue(!DistrictInboxService.markPhoneRead(l,personal,inbox,b,n.id(),n.key()),"Foreign contact cannot read");
        h.assertTrue(!DistrictInboxService.markPhoneRead(l,personal,inbox,a,n.id(),"wrong"),"Stale identity denied");
        h.assertTrue(DistrictInboxService.markPhoneRead(l,personal,inbox,a,n.id(),n.key()),"Explicit read");
        view=DistrictInboxService.phoneView(l,personal,inbox,replies,a,0,0);
        h.assertTrue(view.messages().stream().filter(v->v.id().equals(n.id())).noneMatch(LinkPhoneView.Row::unread),"Read reflected");
        var other=DistrictInboxService.phoneView(l,personal,inbox,replies,b,0,0);
        h.assertTrue(other.contacts().isEmpty()&&other.messages().isEmpty()&&other.history().isEmpty(),"No cross player data");
        h.assertTrue(!new LinkPhoneNet.Request("reply","X","x".repeat(97),"later").valid(),"Oversized request rejected");
        LogUtils.getLogger().info("CV_GT_PASS district_link_phone");h.succeed();
    }
}
