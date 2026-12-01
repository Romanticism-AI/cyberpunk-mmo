package dev.cyberspace.workshop;
import com.mojang.logging.LogUtils;
import dev.cyberspace.Cyberspace;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static dev.cyberspace.workshop.LinkPersonalData.Contact;

@GameTestHolder(Cyberspace.ID)
@PrefixGameTestTemplate(false)
public final class LinkReferralGameTests{
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtLinkReferral(GameTestHelper h){
        var a=UUID.randomUUID();var b=UUID.randomUUID();var l=new WorkshopLedger();var p=new LinkPersonalData();var c=new LinkConversations();
        l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        p.discover(a,Contact.MARA,true);
        var first=c.ask(l,p,a,Contact.MARA,LinkConversations.Topic.REFERRAL,true);
        h.assertTrue(first!=null&&first.answer().contains("Primero")&&LinkReferrals.eligible(l,p,a).isEmpty(),"No referrals without work");
        h.assertTrue(c.ask(l,p,b,Contact.MARA,LinkConversations.Topic.REFERRAL,true)==null,"Unknown Fixer denied");
        var lot=UUID.randomUUID();
        h.assertTrue(l.reserveDelivery(lot,a,1)&&l.pickUpDelivery(lot,a,"merchant")&&l.completeDelivery(lot,a,"workshop"),"Complete real contract");
        for(int i=0;i<200;i++)l.advance(true,false);
        h.assertTrue(LinkReferrals.eligible(l,p,a).equals(java.util.List.of(Contact.IVO,Contact.VERA)),"Civil referrals independent of specialization");
        int balance=l.credits(a),count=l.completedDistrictJobs(a);
        var introduced=c.ask(l,p,a,Contact.MARA,LinkConversations.Topic.REFERRAL,true);
        h.assertTrue(introduced!=null&&p.known(a,Contact.IVO)&&!p.contacts(a).get(Contact.IVO).met(),"Legitimate introduction not a meeting");
        h.assertTrue(c.thread(a,Contact.IVO).size()==1&&c.thread(b,Contact.IVO).isEmpty(),"Private welcome message");
        h.assertTrue(l.credits(a)==balance&&l.completedDistrictJobs(a)==count,"No extra economic reward");
        h.assertTrue(c.ask(l,p,a,Contact.MARA,LinkConversations.Topic.REFERRAL,true)==null,"Referral cooldown");
        for(int i=0;i<200;i++)l.advance(true,false);
        h.assertTrue(c.ask(l,p,a,Contact.MARA,LinkConversations.Topic.REFERRAL,false)!=null&&!p.known(a,Contact.VERA),"Closed Fixer cannot introduce");
        for(int i=0;i<200;i++)l.advance(true,false);
        h.assertTrue(c.ask(l,p,a,Contact.MARA,LinkConversations.Topic.REFERRAL,true)!=null&&p.known(a,Contact.VERA),"Second unique civil contact");
        h.assertTrue(LinkReferrals.eligible(l,p,a).isEmpty()&&!p.known(b,Contact.IVO),"No duplicate or cross-player referrals");
        var reg=h.getLevel().registryAccess();
        p=LinkPersonalData.load(p.save(new CompoundTag(),reg),reg);c=LinkConversations.load(c.save(new CompoundTag(),reg),reg);
        h.assertTrue(p.known(a,Contact.IVO)&&c.thread(a,Contact.IVO).getFirst().topic()==LinkConversations.Topic.INTRODUCTION,"Persistent introduction");
        LogUtils.getLogger().info("CV_GT_PASS district_link_referral");h.succeed();
    }
}
