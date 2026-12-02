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
public final class DistrictInboxGameTests {
    @GameTest(template = "lab_flat", timeoutTicks = 100)
    public static void districtLinkInbox(GameTestHelper h) {
        var a = UUID.randomUUID();
        var b = UUID.randomUUID();
        var channel = LinkInboxData.Channel.DELIVERY_ACTIVE;
        var reserved = new LinkInboxData.Notice(channel, "lot:RESERVED", "Nela", "Retira");
        var picked = new LinkInboxData.Notice(channel, "lot:PICKED_UP", "Taro", "Entrega");
        var box = new LinkInboxData();
        h.assertTrue(box.observe(a, reserved), "First notification");
        h.assertTrue(!box.observe(a, reserved) && box.unread(a, reserved), "No spam but remains unread");
        box.read(a, reserved);
        h.assertTrue(!box.unread(a, reserved) && box.unread(b, reserved), "Private read state");
        var registry = h.getLevel().registryAccess();
        box = LinkInboxData.load(box.save(new CompoundTag(), registry), registry);
        h.assertTrue(!box.observe(a, reserved) && !box.unread(a, reserved), "Restart preserves cursor");
        h.assertTrue(box.observe(a, picked) && box.unread(a, picked), "New stage announces once");
        h.assertTrue(!box.observe(a, picked) && box.observe(b, picked), "Dedup per player");
        var ledger = new WorkshopLedger();
        h.assertTrue(DistrictInboxService.notices(ledger, a).isEmpty(), "No legacy-world messages");
        ledger.bindMap();
        for (int i = 0; i < WorkshopLedger.PHASE; i++) ledger.advance(true, false);
        ledger.publishCleanup(CleanupJob.Kind.MARKET, 0);
        ledger.publishCleanup(CleanupJob.Kind.INCIDENT, 1);
        var offers = DistrictInboxService.notices(ledger, a);
        h.assertTrue(offers.stream().anyMatch(n -> n.channel() == LinkInboxData.Channel.MARKET_OFFER), "Actual cleanup offer visible");
        h.assertTrue(offers.stream().noneMatch(n -> n.channel() == LinkInboxData.Channel.INCIDENT_OFFER), "Profession rank enforced");
        h.assertTrue(ledger.acceptCleanup(CleanupJob.Kind.MARKET, a) == WorkshopLedger.CleanupResult.OK, "Accept at ledger");
        h.assertTrue(DistrictInboxService.notices(ledger, a).stream().anyMatch(n -> n.channel() == LinkInboxData.Channel.MARKET_ACTIVE), "Owner sees active job");
        h.assertTrue(DistrictInboxService.notices(ledger, b).stream().noneMatch(n -> n.channel() == LinkInboxData.Channel.MARKET_ACTIVE || n.channel() == LinkInboxData.Channel.MARKET_OFFER), "Others do not see owned job");
        int funds = ledger.credits(a);
        DistrictInboxService.notices(ledger, a).forEach(n -> { /* read-only projection */ });
        h.assertTrue(ledger.credits(a) == funds && ledger.cleanup(CleanupJob.Kind.MARKET).owner().equals(a), "No economy mutation");
        LogUtils.getLogger().info("CV_GT_PASS district_link_inbox");
        h.succeed();
    }
}
