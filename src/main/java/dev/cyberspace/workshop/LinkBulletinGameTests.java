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
public final class LinkBulletinGameTests{
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtLinkBulletin(GameTestHelper h){
        var state=new DistrictFactions.State();var inbox=new LinkInboxData();var a=UUID.randomUUID();var b=UUID.randomUUID();
        h.assertTrue(!LinkDistrictBulletin.current(state,50).alert(),"Disabled simulation does not broadcast");
        state.enabled=true;
        h.assertTrue(!LinkDistrictBulletin.current(state,50).alert(),"No fabricated incident");
        state.incidentId=7;state.unfinished=50;
        var open=LinkDistrictBulletin.current(state,60);
        h.assertTrue(open.alert()&&open.key().equals("incident:7:open"),"Actual open incident");
        h.assertTrue(inbox.observe(a,open.notice())&&!inbox.observe(a,open.notice())&&inbox.observe(b,open.notice()),"Dedup private by recipient");
        var reg=h.getLevel().registryAccess();inbox=LinkInboxData.load(inbox.save(new CompoundTag(),reg),reg);
        h.assertTrue(!inbox.observe(a,open.notice()),"No duplicate after restart");
        state.report(new DistrictFactions.Report(7,"A03","B03",50,90,0,0,"test"));state.closeOpen();
        var end=LinkDistrictBulletin.current(state,91);
        h.assertTrue(end.alert()&&inbox.observe(a,end.notice()),"Distinct closure event");
        h.assertTrue(!LinkDistrictBulletin.current(state,1291).alert(),"Old warning expires");
        state.enabled=false;
        h.assertTrue(!LinkDistrictBulletin.current(state,91).alert(),"Disabled state wins over old incident");
        var view=new LinkPhoneView(true,0,0,java.util.List.of(),java.util.List.of(),java.util.List.of(),java.util.List.of(),java.util.List.of()).withDistrict(end.row());
        h.assertTrue(LinkPhoneView.decode(view.encode()).equals(view),"Public bulletin survives wire codec");
        h.assertTrue(!LinkReplies.offer(LinkInboxData.Channel.DISTRICT_BULLETIN),"Public warning is not a contract");
        LogUtils.getLogger().info("CV_GT_PASS district_link_bulletin");h.succeed();
    }
}
