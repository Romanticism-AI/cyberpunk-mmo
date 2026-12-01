package dev.cyberspace.workshop;

import com.mojang.logging.LogUtils;
import dev.cyberspace.Cyberspace;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static dev.cyberspace.workshop.LinkPersonalData.Contact;

@GameTestHolder(Cyberspace.ID)
@PrefixGameTestTemplate(false)
public final class LinkContactGuideGameTests {
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtLinkContactGuide(GameTestHelper h){
        var a=UUID.randomUUID();var b=UUID.randomUUID();var l=new WorkshopLedger();var p=new LinkPersonalData();
        p.discover(a,Contact.NELA,true);
        h.assertTrue(LinkContactGuide.resolve(l,p,a,"contact:NELA")==null,"No legacy station navigation");
        l.bindMap();
        var target=LinkContactGuide.resolve(l,p,a,"contact:NELA");
        h.assertTrue(target!=null&&target.target().equals(WorkerCycle.Layout.district().merchant()),"Public merchant station");
        h.assertTrue(target.action().contains("Fuera del horario"),"Closed service warning");
        h.assertTrue(LinkContactGuide.resolve(l,p,b,"contact:NELA")==null,"Unknown recipient denied");
        h.assertTrue(LinkContactGuide.resolve(l,p,a,"contact:VERA")==null,"No undiscovered station");
        p.discover(a,Contact.SIMA,true);
        h.assertTrue(LinkContactGuide.resolve(l,p,a,"contact:SIMA")==null,"No private home tracking");
        h.assertTrue(LinkContactGuide.resolve(l,p,a,"contact:garbage")==null,"Invalid contact rejected");
        for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(LinkContactGuide.resolve(l,p,a,"contact:NELA").action().contains("confirma"),"No false promise of service");
        var view=DistrictInboxService.phoneView(l,p,new LinkInboxData(),new LinkReplies(),a,0,0,"contact:NELA");
        h.assertTrue(view.contacts().stream().anyMatch(row->row.id().equals("NELA")&&row.key().equals("tracked")),"Selected station displayed");
        h.assertTrue(view.contacts().stream().anyMatch(row->row.id().equals("SIMA")&&row.key().isEmpty()),"No tracking for itinerant role");
        h.assertTrue(!p.mute(b,Contact.NELA,true),"Unknown contact mute denied");
        h.assertTrue(LinkPublicDirectory.resolve(l,"directory:MARA").target().equals(WorkerCycle.Layout.district().fixer()),"Public starter address without contact");
        h.assertTrue(LinkPublicDirectory.resolve(l,"directory:SIMA")==null&&LinkPublicDirectory.resolve(l,"directory:unknown")==null,"No worker/home location leak");
        var directory=LinkPublicDirectory.rows(l,0,0,"directory:MARA",java.util.Map.of());
        h.assertTrue(directory.size()==5&&directory.stream().anyMatch(row->row.id().equals("directory:MARA")&&row.choice().equals("TRACKED")),"Public directory bounded and trackable");
        h.assertTrue(!p.known(b,Contact.MARA)&&!p.known(b,Contact.NELA),"Directory never discovers contacts");
        var publicView=view.withDirectory(directory);
        h.assertTrue(LinkPhoneView.decode(publicView.encode()).equals(publicView),"Public directory codec");
        LogUtils.getLogger().info("CV_GT_PASS district_link_contact_guide");h.succeed();
    }
}
