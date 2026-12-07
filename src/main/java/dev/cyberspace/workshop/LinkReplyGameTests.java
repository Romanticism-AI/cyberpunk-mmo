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
    public static void districtLinkEconomyJournal(GameTestHelper h){
        var l=new WorkshopLedger();var a=UUID.randomUUID();var b=UUID.randomUUID();
        l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        var inv=new net.minecraft.world.SimpleContainer(8);
        inv.setItem(0,new net.minecraft.world.item.ItemStack(WorkshopContent.REPAIR_KIT.get(),3));
        h.assertTrue(l.buyMaterial(a,inv,8,WorkshopContent.SCRAP.get())==WorkshopLedger.Trade.NO_FUNDS&&l.linkReceipts(a).isEmpty(),"Rejected trade creates no receipt");
        var moneyReg=h.getLevel().registryAccess();var money=l.save(new net.minecraft.nbt.CompoundTag(),moneyReg);money.getCompound("Balances").putInt(a.toString(),600);l=WorkshopLedger.load(money,moneyReg);
        for(int i=0;i<3;i++)h.assertTrue(l.sell(a,inv,8,WorkshopContent.REPAIR_KIT.get())==WorkshopLedger.Trade.SOLD,"Actual sale");
        h.assertTrue(l.buyMaterial(a,inv,8,WorkshopContent.SCRAP.get())==WorkshopLedger.Trade.BOUGHT&&l.buyRation(a,inv,8)==WorkshopLedger.Trade.BOUGHT&&l.sellRation(a,inv,8)==WorkshopLedger.Trade.SOLD,"Actual retail and food");
        h.assertTrue(l.rent(a,5)==WorkshopLedger.Housing.RENTED&&l.rent(a,6)==WorkshopLedger.Housing.ALREADY_HOUSED,"Only one housing debit");
        var rows=l.linkReceipts(a);
        h.assertTrue(rows.size()==7&&rows.getLast().kind()==LinkReceipts.Kind.HOUSING_RENT&&rows.getLast().detail().equals("Unidad H01-05"),"Housing detail");
        int net=rows.stream().mapToInt(row->row.kind().debit()?-row.credits():row.credits()).sum();
        h.assertTrue(600+net==l.credits(a)&&l.linkReceipts(b).isEmpty(),"Journal balances and private ownership");
        h.assertTrue(DistrictInboxService.notices(l,a).stream().noneMatch(n->n.channel()==LinkInboxData.Channel.RECEIPT),"No spam from routine purchases");
        var reg=h.getLevel().registryAccess();l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);
        h.assertTrue(l.linkReceipts(a).equals(rows),"Journal persists with same receipt identifiers");
        var view=DistrictInboxService.phoneView(l,new LinkPersonalData(),new LinkInboxData(),new LinkReplies(),a,0,0);
        h.assertTrue(view.receipts().size()==7&&view.receipts().getFirst().subtitle().startsWith("−600")&&view.contacts().isEmpty(),"Private debits visible without fabricated contacts");
        LogUtils.getLogger().info("CV_GT_PASS district_link_economy_journal");h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtLinkReplies(GameTestHelper h){
        var a=UUID.randomUUID();var b=UUID.randomUUID();
        var l=new WorkshopLedger();var p=new LinkPersonalData();var replies=new LinkReplies();
        l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        p.discover(a,LinkPersonalData.Contact.TARO,true);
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
        h.assertTrue(l.linkReceipts(a).size()==1&&l.linkReceipts(a).getFirst().credits()==25&&l.linkReceipts(b).isEmpty(),"Exact private settlement receipt");
        h.assertTrue(DistrictInboxService.reachableNotices(l,p,a).stream().anyMatch(n->n.channel()==LinkInboxData.Channel.RECEIPT),"Recipient receives acknowledgement");
        l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);
        h.assertTrue(l.linkReceipts(a).size()==1&&l.linkReceipts(a).getFirst().credits()==25,"Receipt survives restart");
        var journal=new LinkReceipts();
        for(int i=0;i<LinkReceipts.LIMIT+4;i++)journal.add(a,LinkReceipts.Kind.DELIVERY,i,i);
        h.assertTrue(journal.forPlayer(a).size()==LinkReceipts.LIMIT&&journal.forPlayer(a).getFirst().credits()==4,"Bounded receipt journal");
        LogUtils.getLogger().info("CV_GT_PASS district_link_replies");h.succeed();
    }
}
