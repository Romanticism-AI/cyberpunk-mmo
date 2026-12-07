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
public final class LinkConversationGameTests{
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtLinkConversations(GameTestHelper h){
        var a=UUID.randomUUID();var b=UUID.randomUUID();var l=new WorkshopLedger();var p=new LinkPersonalData();var c=new LinkConversations();
        l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        var nela=LinkPersonalData.Contact.NELA;
        h.assertTrue(c.ask(l,p,a,nela,LinkConversations.Topic.SERVICES,true)==null,"Unknown contact rejected");
        p.discover(a,nela,true);
        int funds=l.credits(a),stock=l.merchantScrap();
        var e=c.ask(l,p,a,nela,LinkConversations.Topic.SERVICES,true);
        h.assertTrue(e!=null&&e.answer().contains(stock+" CH"),"Actual stock reflected");
        h.assertTrue(c.ask(l,p,a,nela,LinkConversations.Topic.WORK,true)==null,"Conversation cooldown");
        h.assertTrue(c.thread(b,nela).isEmpty()&&l.credits(a)==funds&&l.merchantScrap()==stock,"Private read-only query");
        for(int i=0;i<200;i++)l.advance(true,false);
        h.assertTrue(c.ask(l,p,a,nela,LinkConversations.Topic.WORK,false).answer().startsWith("No estoy atendiendo"),"Availability reflected");
        var reg=h.getLevel().registryAccess();c=LinkConversations.load(c.save(new CompoundTag(),reg),reg);
        h.assertTrue(c.thread(a,nela).size()==2&&c.thread(b,nela).isEmpty(),"Persistent conversation");
        h.assertTrue(DistrictInboxService.conversationRows(c,p,a).size()==2&&DistrictInboxService.conversationRows(c,p,b).isEmpty(),"Private UI projection");
        h.assertTrue(l.publishOffer()&&!l.supplyPriority(),"Ordinary supply fixture");
        String mara=LinkConversations.answer(l,a,LinkPersonalData.Contact.MARA,LinkConversations.Topic.WORK,true);
        String taro=LinkConversations.answer(l,a,LinkPersonalData.Contact.TARO,LinkConversations.Topic.WORK,true);
        h.assertTrue(mara.contains("pedidos ordinarios")&&!mara.contains("emergencia industrial")&&taro.contains("suministros del taller"),"Correct issuer for ordinary supply");
        h.assertTrue(l.accept(a)==WorkshopLedger.Result.ACCEPTED,"Accept ordinary supply");
        h.assertTrue(LinkConversations.answer(l,a,LinkPersonalData.Contact.TARO,LinkConversations.Topic.WORK,true).contains("No tengo un pedido ordinario"),"Active quota hides further ordinary work");
        l.publishCleanup(CleanupJob.Kind.MARKET,0);
        h.assertTrue(LinkConversations.answer(l,a,nela,LinkConversations.Topic.WORK,true).contains("No hay limpieza")&&LinkConversations.answer(l,b,nela,LinkConversations.Topic.WORK,true).contains("residuos pendientes"),"Cleanup dialogue checks per-player eligibility");
        var offer=new LinkInboxData.Notice(LinkInboxData.Channel.MARKET_OFFER,"1","Nela","Limpieza");
        for(int i=0;i<20;i++)c.reply(a,offer,LinkReplies.Choice.INTERESTED,l.activeTicks());
        h.assertTrue(c.thread(a,nela).size()==LinkConversations.LIMIT,"Bounded contact archive");
        LogUtils.getLogger().info("CV_GT_PASS district_link_conversations");h.succeed();
    }
}
