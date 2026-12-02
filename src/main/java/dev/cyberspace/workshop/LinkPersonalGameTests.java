package dev.cyberspace.workshop;

import com.mojang.logging.LogUtils;
import dev.cyberspace.Cyberspace;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.SimpleContainer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Cyberspace.ID)
@PrefixGameTestTemplate(false)
public final class LinkPersonalGameTests {
    @GameTest(template = "lab_flat", timeoutTicks = 100)
    public static void districtLinkPersonal(GameTestHelper h) {
        var a = UUID.randomUUID(); var b = UUID.randomUUID();
        var data = new LinkPersonalData();
        var contact = LinkPersonalData.Contact.NELA;
        var n = new LinkInboxData.Notice(LinkInboxData.Channel.MARKET_OFFER, "0", "Nela", "Limpieza");
        h.assertTrue(data.record(a, n, 5) && !data.record(a, n, 6), "Archive deduplicates message identity");
        h.assertTrue(!data.contacts(a).get(contact).met() && data.contacts(b).isEmpty(), "Incoming contact is private and not a meeting");
        h.assertTrue(data.discover(a, contact, true) && !data.discover(a, contact, true), "Meeting is a one-time upgrade");
        h.assertTrue(data.mute(a, contact, true) && data.muted(a, contact) && !data.muted(b, contact), "Mute remains private");
        h.assertTrue(!data.mute(b, contact, true), "Unknown contact cannot be muted");
        for (int i = 1; i <= 40; i++) data.record(a, new LinkInboxData.Notice(n.channel(), "" + i, n.sender(), "Limpieza " + i), i + 5);
        h.assertTrue(data.history(a).size() == 32 && data.history(a).getFirst().notice().key().equals("9"), "Bounded chronological archive");
        var registry = h.getLevel().registryAccess();
        data = LinkPersonalData.load(data.save(new CompoundTag(), registry), registry);
        h.assertTrue(data.contacts(a).get(contact).met() && data.muted(a, contact) && data.history(a).size() == 32, "Contacts, mute and archive survive restart");
        h.assertTrue(data.history(b).isEmpty(), "No archive leakage");
        h.assertTrue(data.record(a, new LinkInboxData.Notice(n.channel(), "new", "Nela", "Nueva oferta"), 50), "Mute does not hide archived messages");
        var ledger = new WorkshopLedger();
        h.assertTrue(LinkMissionGuide.objectives(ledger, a).isEmpty(), "Legacy world is excluded");
        ledger.bindMap();
        for (int i = 0; i < WorkshopLedger.PHASE; i++) ledger.advance(true, false);
        var id = UUID.randomUUID();
        h.assertTrue(ledger.reserveDelivery(id, a, 1), "Reserve one physical delivery");
        var first = LinkMissionGuide.objectives(ledger, a).stream().filter(o -> o.id().equals("transport")).findFirst().orElseThrow();
        h.assertTrue(first.target().equals(WorkerCycle.Layout.district().merchant()), "Pickup target is merchant");
        h.assertTrue(LinkMissionGuide.objectives(ledger, b).isEmpty(), "Other player cannot inspect private objective");
        h.assertTrue(ledger.pickUpDelivery(id, a, "merchant"), "Pick up reserved lot");
        var next = LinkMissionGuide.objectives(ledger, a).stream().filter(o -> o.id().equals("transport")).findFirst().orElseThrow();
        h.assertTrue(next.target().equals(WorkerCycle.Layout.district().mechanic()) && next.seconds() == ledger.deliveryRemaining(id)/20 && next.seconds() > 0, "Destination and custody deadline follow cargo state");
        h.assertTrue(ledger.completeDelivery(id, a, "workshop"), "Settle cargo");
        h.assertTrue(LinkMissionGuide.objectives(ledger, a).stream().noneMatch(o -> o.id().equals("transport")), "Settled objective disappears");
        h.assertTrue(ledger.publishCleanup(CleanupJob.Kind.MARKET, 0), "Create cleanup");
        h.assertTrue(ledger.acceptCleanup(CleanupJob.Kind.MARKET, a) == WorkshopLedger.CleanupResult.OK, "Accept cleanup");
        var cleanup = LinkMissionGuide.objectives(ledger, a).stream().filter(o -> o.id().equals("market")).findFirst().orElseThrow();
        h.assertTrue(cleanup.target().equals(CleanupService.MARKET_BIN), "Waste site before completion");
        var inv = new SimpleContainer(36);
        for (int i = 0; i < 3; i++) h.assertTrue(ledger.collectWaste(CleanupJob.Kind.MARKET, a, inv, 36) == WorkshopLedger.CleanupResult.OK, "Collect reserved waste");
        cleanup = LinkMissionGuide.objectives(ledger, a).stream().filter(o -> o.id().equals("market")).findFirst().orElseThrow();
        h.assertTrue(cleanup.target().equals(WorkerCycle.Layout.district().merchant()), "Return to issuer when clean");
        h.assertTrue(LinkMissionGuide.direction(10, 0).equals("E") && LinkMissionGuide.direction(0, -10).equals("N"), "Compass directions");
        LogUtils.getLogger().info("CV_GT_PASS district_link_personal");
        h.succeed();
    }
}
