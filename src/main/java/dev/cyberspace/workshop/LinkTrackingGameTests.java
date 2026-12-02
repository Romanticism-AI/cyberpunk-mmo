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
public final class LinkTrackingGameTests{
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtLinkTracking(GameTestHelper h){
        var a=UUID.randomUUID();var b=UUID.randomUUID();var l=new WorkshopLedger();
        l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(LinkTracking.resolve(l,a,"transport")==null,"No imaginary objective");
        var id=UUID.randomUUID();h.assertTrue(l.reserveDelivery(id,a,1),"Reserve cargo");
        var first=LinkTracking.resolve(l,a,"transport");
        h.assertTrue(first!=null&&first.target().equals(WorkerCycle.Layout.district().merchant()),"Track real merchant");
        h.assertTrue(LinkTracking.resolve(l,b,"transport")==null,"Foreign objective denied");
        h.assertTrue(LinkTracking.detail(first,first.target().getX()+.5,first.target().getZ()+.5).contains("junto"),"Arrival description");
        var view=DistrictInboxService.phoneView(l,new LinkPersonalData(),new LinkInboxData(),new LinkReplies(),a,0,0,"transport");
        h.assertTrue(view.jobs().stream().anyMatch(row->row.id().equals("transport")&&row.choice().equals("TRACKED")),"Tracked selection rendered");
        h.assertTrue(l.pickUpDelivery(id,a,"merchant"),"Collect cargo");
        h.assertTrue(LinkTracking.resolve(l,a,"transport").target().equals(WorkerCycle.Layout.district().mechanic()),"Live target changes");
        h.assertTrue(l.completeDelivery(id,a,"workshop"),"Settle delivery");
        h.assertTrue(LinkTracking.resolve(l,a,"transport")==null,"Completed target removed");
        h.assertTrue(LinkTracking.detail3d(first,first.target().getX()+.5,first.target().getY()+6,first.target().getZ()+.5).contains("abajo"),"Vertical direction");
        LogUtils.getLogger().info("CV_GT_PASS district_link_tracking");h.succeed();
    }
}
