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
    public static void districtFixerDesk(GameTestHelper h){
        var a=UUID.randomUUID();var b=UUID.randomUUID();var l=new WorkshopLedger();
        h.assertTrue(FixerDesk.rows(l,a,true,true).isEmpty(),"Unbound desk unavailable");
        l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        var rows=FixerDesk.rows(l,a,true,true);
        h.assertTrue(l.owner()==null&&l.activeDelivery(a)==null&&l.combat.contract(a,l.activeTicks())==null,"Opening does not reserve anything");
        h.assertTrue(rows.stream().anyMatch(r->r.id().equals("intervention_a")&&r.enabled()),"Voluntary option visible");
        h.assertTrue(FixerDesk.resolve(rows,"intervention_a","wrong")==null&&!new FixerNet.Request("arbitrary","","").valid(),"Stale and arbitrary action rejected");
        h.assertTrue(l.combat.accept(a,dev.cyberspace.core.Rules.Role.A,l.activeTicks()),"Accept real contract");
        h.assertTrue(FixerDesk.resolve(FixerDesk.rows(l,a,true,true),"intervention_a","intervention_a")==null,"Old offer cannot repeat");
        h.assertTrue(FixerDesk.rows(l,a,true,true).stream().anyMatch(r->r.id().equals("intervention_cancel"))&&FixerDesk.rows(l,b,true,true).stream().noneMatch(r->r.id().equals("intervention_cancel")),"Owner-only cancellation");
        var view=new FixerNet.View(true,l.credits(a),FixerDesk.rows(l,a,true,true));
        h.assertTrue(FixerNet.View.decode(new com.google.gson.Gson().toJson(view)).equals(view),"Bounded snapshot round trip");
        LogUtils.getLogger().info("CV_GT_PASS district_fixer_desk");h.succeed();
    }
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
        long now=l.activeTicks();
        h.assertTrue(l.combat.accept(a,dev.cyberspace.core.Rules.Role.A,now),"Real intervention");
        view=DistrictInboxService.phoneView(l,personal,inbox,replies,a,0,0);
        h.assertTrue(view.jobs().stream().anyMatch(row->row.id().equals("intervention")&&row.key().equals("status"))&&view.messages().stream().anyMatch(row->row.id().equals("INTERVENTION_ACTIVE")),"Private intervention shown");
        h.assertTrue(LinkTracking.resolve(l,a,"intervention")==null,"No tracking people");
        other=DistrictInboxService.phoneView(l,personal,inbox,replies,b,0,0);
        h.assertTrue(other.jobs().stream().noneMatch(row->row.id().equals("intervention"))&&other.messages().stream().noneMatch(row->row.id().startsWith("INTERVENTION_")),"No foreign intervention");
        h.assertTrue(l.combat.claim(a,"B03",now)&&l.combat.win(a,dev.cyberspace.core.Rules.Role.B,"B03",dev.cyberspace.core.CombatRules.Family.BLUNT,now),"Settle genuine intervention");
        var reg=h.getLevel().registryAccess();l=WorkshopLedger.load(l.save(new net.minecraft.nbt.CompoundTag(),reg),reg);
        view=DistrictInboxService.phoneView(l,personal,inbox,replies,a,0,0);
        h.assertTrue(view.jobs().stream().noneMatch(row->row.id().equals("intervention"))&&view.messages().stream().anyMatch(row->row.id().equals("INTERVENTION_RESULT")&&row.body().contains("concluida")),"Result persists without active contract");
        h.assertTrue(l.combat.xp(a)==30&&l.combat.xp(b)==0,"Phone does not grant XP");
        var c=UUID.randomUUID();long start=l.activeTicks();
        h.assertTrue(l.combat.accept(c,dev.cyberspace.core.Rules.Role.B,start)&&l.combat.claim(c,"A03",start),"Reserve before expiry");
        var deadline=l.combat.contract(c,start).expires();
        var paused=l.activeTicks();l.advance(false,false);
        h.assertTrue(l.activeTicks()==paused&&l.combat.contract(c,paused)!=null,"Inactive district freezes deadline");
        l=WorkshopLedger.load(l.save(new net.minecraft.nbt.CompoundTag(),reg),reg);
        for(long t=l.activeTicks();t<deadline;t++)l.advance(true,false);
        h.assertTrue(l.combat.contract(c,deadline)==null&&l.combat.claimant("A03",deadline)==null,"Deadline survives save and releases target");
        h.assertTrue(l.combat.outcome(c).result()==CombatRecords.Resolution.EXPIRED&&!l.combat.accept(c,dev.cyberspace.core.Rules.Role.B,deadline)&&l.combat.xp(c)==0,"No instant expiry farm or XP");
        var expired=DistrictInboxService.phoneView(l,personal,inbox,replies,c,0,0);
        h.assertTrue(expired.messages().stream().anyMatch(row->row.id().equals("INTERVENTION_RESULT")&&row.body().contains("Venció"))&&expired.jobs().stream().noneMatch(row->row.id().equals("intervention")),"Confirmed expiry notification");
        h.assertTrue(l.combat.accept(c,dev.cyberspace.core.Rules.Role.B,deadline+dev.cyberspace.core.CombatRules.REST_TICKS),"Rest boundary");
        LogUtils.getLogger().info("CV_GT_PASS district_link_phone");h.succeed();
    }
}
