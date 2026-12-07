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
        var gson=new com.google.gson.Gson();
        for(String desk:new String[]{"MARA","NELA","TARO","IVO","VERA","S02","Q01"}){
            var fixture=UiFixtureViews.deskFixture(desk);
            h.assertTrue(FixerNet.View.decode(fixture.encode()).equals(fixture),"Complete fixture menu round trip "+desk);
        }
        for(String action:new String[]{"water_buy","water_relief","farm_kit","farm_refill","bat_meal_buy","buy_pizza","lotbuy_35"})
            h.assertTrue(DeskMenu.accepts("buy",action)&&!DeskMenu.accepts("sell",action),"Commercial purchase classification "+action);
        for(String action:new String[]{"fertilizer_sell_2","protein_sell_4","rat_carcass_sell_3","sewer_meat_sell_3","flour_sell_3","substrate_sell","fresh_produce_sell","bat_meat_sell"})
            h.assertTrue(DeskMenu.accepts("sell",action)&&!DeskMenu.accepts("buy",action),"Commercial sale classification "+action);
        for(String action:new String[]{"knife_make","rat_butcher","bat_cook","rat_skewer","cook_pizza"})
            h.assertTrue(DeskMenu.accepts("cook",action),"Cooking category "+action);
        h.assertTrue(DeskMenu.accepts("jobs","community_emergency")&&DeskMenu.accepts("jobs","hunt_accept")
            &&DeskMenu.accepts("mechanic","tool_cutter")&&DeskMenu.accepts("mechanic","repair_tool_drill")
            &&DeskMenu.accepts("factions","faction_leave")&&!DeskMenu.accepts("invalid","cook_pizza"),"Professional and faction categories");
        var longProfile=FixerDesk.profile(WorkerNpc.Role.NELA);
        h.assertTrue(longProfile.detail().length()>300&&longProfile.valid(),"Regression reproduces original client rejection");
        boolean duplicateRejected=false,oversizeRejected=false;
        try{new FixerNet.View(true,0,java.util.List.of(longProfile,longProfile),"NELA").encode();}catch(IllegalArgumentException expected){duplicateRejected=true;}
        try{new FixerNet.View(true,0,java.util.List.of(FixerDesk.row("npc_profile","NELA","Perfil","x".repeat(641),"Perfil",false)),"NELA").encode();}catch(IllegalArgumentException expected){oversizeRejected=true;}
        h.assertTrue(duplicateRejected&&oversizeRejected,"Invalid server-generated rows cannot cross the wire");
        var equipmentFixture=UiFixtureViews.equipmentFixture();
        h.assertTrue(EquipmentNet.View.decode(gson.toJson(equipmentFixture)).equals(equipmentFixture),"Complete equipment fixture round trip");
        for(var phoneFixture:java.util.List.of(UiFixtureViews.phoneFixture(),UiFixtureViews.careersFixture(),UiFixtureViews.cookTreeFixture()))
            h.assertTrue(LinkPhoneView.decode(phoneFixture.encode()).equals(phoneFixture),"Complete phone fixture round trip");
        h.assertTrue(FixerNet.View.decode(gson.toJson(new FixerNet.View(true,0,java.util.List.of(FixerDesk.profile(WorkerNpc.Role.NELA)),"NELA"))).rows().size()==1,"Long legitimate biography does not close market screen");

        var bag=new net.minecraft.world.SimpleContainer(4);
        bag.setItem(0,new net.minecraft.world.item.ItemStack(WorkshopContent.SCRAP.get(),2));
        var market=LocalServiceRows.rows(l,a,WorkerNpc.Role.NELA,bag,4,true,false);
        h.assertTrue(market.stream().anyMatch(row->row.id().equals("sell_scrap")&&row.enabled())&&market.stream().noneMatch(row->row.id().startsWith("intervention")),"Local commerce and no cross-station action");
        var delivery=UUID.randomUUID();
        h.assertTrue(l.reserveDelivery(delivery,a,1),"Reserve actual cargo");
        market=LocalServiceRows.rows(l,a,WorkerNpc.Role.NELA,bag,4,true,false);
        h.assertTrue(market.stream().anyMatch(row->row.id().equals("transport_pickup")&&row.enabled())&&LocalServiceRows.rows(l,b,WorkerNpc.Role.NELA,bag,4,true,false).stream().noneMatch(row->row.id().equals("transport_pickup")),"Only owner can collect");
        h.assertTrue(l.pickUpDelivery(delivery,a,"merchant"),"Collect at existing ledger");
        var workshop=LocalServiceRows.rows(l,a,WorkerNpc.Role.TARO,bag,4,true,false);
        h.assertTrue(workshop.stream().anyMatch(row->row.id().equals("transport_deliver")&&row.enabled())&&workshop.stream().anyMatch(row->row.id().equals("open_equipment")),"Workshop completion and equipment route");
        h.assertTrue(LocalServiceRows.rows(l,b,WorkerNpc.Role.TARO,bag,4,true,false).stream().noneMatch(row->row.id().equals("transport_deliver")),"No foreign delivery");
        h.assertTrue(l.completeDelivery(delivery,a,"workshop")&&LocalServiceRows.rows(l,a,WorkerNpc.Role.TARO,bag,4,true,false).stream().noneMatch(row->row.id().equals("transport_deliver")),"Settled cargo removed from desk");
        h.assertTrue(WorkshopLedger.buyPrice(WorkshopContent.SCRAP.get())==10&&WorkshopLedger.sellPrice(WorkshopContent.SCRAP.get())==6,"Same prices in quote and ledger");
        var dining=LocalServiceRows.rows(l,a,WorkerNpc.Role.IVO,bag,4,true,false);
        h.assertTrue(dining.stream().filter(row->TradeBatch.parse(row.id())!=null).count()==6&&dining.stream().filter(row->TradeBatch.parse(row.id())!=null).allMatch(row->TradeBatch.parse(row.id()).product()==TradeBatch.Product.RATION),"Explicit food only");
        bag.setItem(1,new net.minecraft.world.item.ItemStack(WorkshopContent.RATION.get()));
        h.assertTrue(LocalServiceRows.rows(l,a,WorkerNpc.Role.IVO,bag,4,true,false).stream().anyMatch(row->row.id().equals("sell_ration")&&row.enabled()),"Food quote checks physical stock");
        var housing=LocalServiceRows.rows(l,a,WorkerNpc.Role.VERA,bag,4,true,false,n->n==5);
        h.assertTrue(housing.stream().filter(row->row.id().startsWith("rent_")).count()==4&&housing.stream().anyMatch(row->row.id().equals("rent_5")&&row.enabled())&&housing.stream().filter(row->row.id().startsWith("rent_")&&!row.id().equals("rent_5")).noneMatch(FixerNet.Row::enabled),"Unavailable units never offered");
        h.assertTrue(LocalServiceRows.rows(l,b,WorkerNpc.Role.VERA,bag,4,true,false,n->true).stream().anyMatch(row->row.id().startsWith("rent_")&&row.enabled()),"New residents may use the initial housing subsidy");
        // Native supply UI must not promise an impossible settlement.
        var supplyLedger=new WorkshopLedger();supplyLedger.bindMap();
        for(int i=0;i<WorkshopLedger.PHASE;i++)supplyLedger.advance(true,false);
        var supplier=UUID.randomUUID();var supplyBag=new net.minecraft.world.SimpleContainer(4);
        h.assertTrue(supplyLedger.publishOffer()&&supplyLedger.supplyAcceptCheck(supplier)==WorkshopLedger.Result.ACCEPTED
            &&supplyLedger.accept(supplier)==WorkshopLedger.Result.ACCEPTED,"Authoritative ordinary offer and acceptance agree");
        supplyBag.setItem(0,new net.minecraft.world.item.ItemStack(WorkshopContent.SCRAP.get(),3));
        var supplyRoute=LinkMissionGuide.objectives(supplyLedger,supplier,supplyBag,4).stream().filter(o->o.id().equals("supply")).findFirst().orElseThrow();
        h.assertTrue(supplyRoute.target().equals(WorkerCycle.Layout.district().mechanic())&&supplyRoute.action().contains("llave T1")&&supplyRoute.action().contains("EL 0/1"),"Missing component and tool routes to actual fabrication");
        supplyBag.setItem(2,new net.minecraft.world.item.ItemStack(RecoveryTiers.Tool.WRENCH.item()));
        supplyRoute=LinkMissionGuide.objectives(supplyLedger,supplier,supplyBag,4).stream().filter(o->o.id().equals("supply")).findFirst().orElseThrow();
        h.assertTrue(supplyRoute.target().equals(WorkerCycle.Layout.district().collect())&&supplyRoute.action().contains("componente T1"),"Compatible tool routes to actual electronic node");
        supplyBag.setItem(2,net.minecraft.world.item.ItemStack.EMPTY);
        supplyBag.setItem(0,net.minecraft.world.item.ItemStack.EMPTY);
        supplyRoute=LinkMissionGuide.objectives(supplyLedger,supplier,supplyBag,4).stream().filter(o->o.id().equals("supply")).findFirst().orElseThrow();
        h.assertTrue(supplyRoute.target().equals(LinkMissionGuide.starterScrap(WorkerCycle.Layout.district()))&&supplyRoute.action().contains("mano vacía"),"No materials and no funds routes to actual free scrap node");
        supplyBag.setItem(0,new net.minecraft.world.item.ItemStack(WorkshopContent.SCRAP.get(),3));
        var incomplete=LocalServiceRows.rows(supplyLedger,supplier,WorkerNpc.Role.TARO,supplyBag,4,true,false);
        h.assertTrue(incomplete.stream().anyMatch(row->row.id().equals("supply_deliver")&&!row.enabled()&&row.detail().contains("Faltan"))
            &&supplyLedger.supplyDeliveryCheck(supplier,supplyBag,4)==WorkshopLedger.Result.INSUFFICIENT
            &&supplyLedger.deliver(supplier,supplyBag,4)==WorkshopLedger.Result.INSUFFICIENT
            &&supplyBag.getItem(0).getCount()==3,"Incomplete physical lot remains intact");
        supplyBag.setItem(1,new net.minecraft.world.item.ItemStack(WorkshopContent.ELECTRONICS.get()));
        supplyRoute=LinkMissionGuide.objectives(supplyLedger,supplier,supplyBag,4).stream().filter(o->o.id().equals("supply")).findFirst().orElseThrow();
        h.assertTrue(supplyRoute.target().equals(WorkerCycle.Layout.district().mechanic())&&supplyRoute.action().contains("Entregar"),"Complete industrial lot routes to Taro");

        h.assertTrue(LocalServiceRows.rows(supplyLedger,supplier,WorkerNpc.Role.TARO,supplyBag,4,true,false).stream().anyMatch(row->row.id().equals("supply_deliver")&&row.enabled())
            &&LocalServiceRows.rows(supplyLedger,b,WorkerNpc.Role.TARO,supplyBag,4,true,false).stream().noneMatch(row->row.id().equals("supply_deliver"))
            &&supplyLedger.deliver(supplier,supplyBag,4)==WorkshopLedger.Result.DELIVERED&&supplyBag.isEmpty(),
            "Complete owner-only supply quote settles exactly once");
        var novice=UUID.randomUUID();
        var starterGuide=CareerGuide.treeRows(l,novice);
        h.assertTrue(starterGuide.stream().anyMatch(row->row.id().equals("COOK")&&row.body().contains("R1:")&&row.body().contains("no cultivo público"))
            &&starterGuide.stream().anyMatch(row->row.id().equals("RIPPERDOC")&&row.body().contains("desde R1"))
            &&starterGuide.stream().anyMatch(row->row.id().equals("RECOVERY")&&row.body().contains("N15/R3"))
            &&starterGuide.stream().anyMatch(row->row.id().equals("COOK_SUPPLY")&&row.body().contains("Habilita encargos de pizza")&&!row.body().contains("XP por bioproteína")),
            "First-visit guidance matches actual resource, clinical and cooking gates");
        var onboarding=LinkPhoneView.offline().withCareers(starterGuide);
        h.assertTrue(LinkPhoneView.decode(onboarding.encode()).careers().equals(starterGuide),"All profession guidance and talents survive the snapshot codec");
        h.assertTrue(CareerGuide.rows(l,novice).size()==7&&CareerGuide.rows(l,novice).stream().anyMatch(row->row.id().equals("TRADER"))&&CareerGuide.rows(l,novice).stream().noneMatch(row->row.choice().equals("CLAIMABLE")),"Only implemented careers, no novice reward");
        var rankReg=h.getLevel().registryAccess();var rankTag=l.save(new net.minecraft.nbt.CompoundTag(),rankReg);var rank=new net.minecraft.nbt.CompoundTag();rank.putInt("XP",600);rank.putLong("Day",DistrictBalance.day());rankTag.getCompound("RecoveryProgress").put(novice.toString(),rank);l=WorkshopLedger.load(rankTag,rankReg);
        h.assertTrue(CareerGuide.rows(l,novice).stream().anyMatch(row->row.id().equals("RECOVERY")&&row.choice().equals("CLAIMABLE")),"Rank reward available");
        h.assertTrue(FixerDesk.rows(l,novice,true,true).stream().anyMatch(row->row.id().equals("uniform_RECOVERY"))&&FixerDesk.rows(l,b,true,true).stream().noneMatch(row->row.id().equals("uniform_RECOVERY")),"Owner rank gate");
        var reward=new net.minecraft.world.SimpleContainer(4);
        h.assertTrue(l.claimUniform(novice,WorkshopLedger.Profession.RECOVERY,reward,4)==WorkshopLedger.UniformResult.OK&&l.claimUniform(novice,WorkshopLedger.Profession.RECOVERY,reward,4)==WorkshopLedger.UniformResult.CLAIMED,"One actual reward");
        h.assertTrue(FixerDesk.rows(l,novice,true,true).stream().noneMatch(row->row.id().equals("uniform_RECOVERY"))&&CareerGuide.rows(l,novice).stream().noneMatch(row->row.choice().equals("CLAIMABLE")),"Claim reflected everywhere");
        // Separate fixture keeps the actual daily quota and the physical desk in agreement.
        var quota=new WorkshopLedger();quota.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)quota.advance(true,false);
        var qOwner=UUID.randomUUID();var qOther=UUID.randomUUID();var qBag=new net.minecraft.world.SimpleContainer(4);
        for(int i=0;i<4;i++)quota.serveNeighborhood();
        h.assertTrue(quota.mechanicOffer(qOwner)>0&&quota.kitchenOffer(qOwner)>0&&quota.publishCleanup(CleanupJob.Kind.MARKET,0),"Independent offers exist");
        var lotQ=UUID.randomUUID();
        h.assertTrue(quota.reserveDelivery(lotQ,qOwner,1)&&quota.mechanicOffer(qOwner)==0&&quota.kitchenOffer(qOwner)==0
            &&quota.cleanupOffer(CleanupJob.Kind.MARKET,qOwner)==WorkshopLedger.CleanupResult.LOCKED,
            "Existing ordinary assignment blocks competing ordinary offers");
        h.assertTrue(quota.jobBlockReason(qOwner,false).contains("activo")&&quota.canAcceptJob(qOwner,true)
            &&quota.mechanicOffer(qOther)>0&&quota.kitchenOffer(qOther)>0,"Other players and emergency category remain independent");
        h.assertTrue(DistrictInboxService.notices(quota,qOwner).stream().noneMatch(n->n.channel()==LinkInboxData.Channel.MECHANIC_OFFER||n.channel()==LinkInboxData.Channel.COOK_OFFER||n.channel()==LinkInboxData.Channel.MARKET_OFFER)
            &&DistrictInboxService.notices(quota,qOther).stream().anyMatch(n->n.channel()==LinkInboxData.Channel.MECHANIC_OFFER),"Phone offers match personal eligibility");
        h.assertTrue(quota.cancelDeliveryReservation(lotQ,qOwner)&&quota.mechanicOffer(qOwner)>0&&quota.kitchenOffer(qOwner)>0,"Cancelling releases the ordinary category");
        for(int i=0;i<3;i++)quota.settleJob(qOwner,false,0,1);
        h.assertTrue(quota.jobBlockReason(qOwner,false).contains("agotado")&&quota.mechanicOffer(qOwner)==0&&quota.kitchenOffer(qOwner)==0
            &&quota.canAcceptJob(qOwner,true),"Completed daily quota is authoritative");
        var qReg=h.getLevel().registryAccess();var qTag=quota.save(new net.minecraft.nbt.CompoundTag(),qReg);
        qTag.putInt("MerchantBudget",0);quota=WorkshopLedger.load(qTag,qReg);
        h.assertTrue(quota.cleanupOffer(CleanupJob.Kind.MARKET,qOther)==WorkshopLedger.CleanupResult.NO_FUNDS
            &&quota.acceptCleanup(CleanupJob.Kind.MARKET,qOther)==WorkshopLedger.CleanupResult.NO_FUNDS
            &&LocalServiceRows.rows(quota,qOther,WorkerNpc.Role.NELA,qBag,4,true,false).stream().anyMatch(row->row.id().equals("market_accept")&&!row.enabled()&&row.detail().contains("presupuesto")),
            "Quote, menu and settlement all reject an unfunded cleaning offer");
        LogUtils.getLogger().info("CV_GT_PASS district_fixer_desk");h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtLinkPhone(GameTestHelper h){
        var a=UUID.randomUUID();var b=UUID.randomUUID();var l=new WorkshopLedger();
        var personal=new LinkPersonalData();var inbox=new LinkInboxData();var replies=new LinkReplies();
        h.assertTrue(!DistrictInboxService.phoneView(l,personal,inbox,replies,a,0,0).signal(),"Legacy offline");
        l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        personal.discover(a,LinkPersonalData.Contact.TARO,true);
        var view=DistrictInboxService.phoneView(l,personal,inbox,replies,a,0,0);
        h.assertTrue(view.signal()&&!view.messages().isEmpty()&&view.contacts().size()==1,"Personal view");
        h.assertTrue(view.messages().stream().allMatch(LinkPhoneView.Row::unread),"Opening is not reading");
        h.assertTrue(LinkPhoneView.decode(view.encode()).equals(view),"Snapshot codec round trip");
        // Exercise the actual transport beyond the former 30k JSON ceiling.
        var rich=new LinkPhoneView.Row("active","contract:one","Encargo vigente","Destino","á".repeat(560),true,true,"TRACKED");
        var large=new LinkPhoneView(true,10,1,java.util.Collections.nCopies(20,rich),java.util.Collections.nCopies(9,rich),java.util.Collections.nCopies(10,rich),java.util.Collections.nCopies(32,rich),java.util.Collections.nCopies(32,rich),java.util.Collections.nCopies(13,rich),java.util.Collections.nCopies(24,rich),java.util.Collections.nCopies(40,rich));
        String largeWire=large.encode();var restored=LinkPhoneView.decode(largeWire);
        h.assertTrue(largeWire.length()>30000&&largeWire.getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=LinkPhoneView.WIRE_LIMIT
            &&restored.messages().equals(large.messages())&&restored.jobs().equals(large.jobs())
            &&restored.careers().equals(large.careers())&&restored.contacts().equals(large.contacts())
            &&restored.district().equals(large.district()),"Large realistic Unicode snapshots retain all actionable content");
        var buffer=io.netty.buffer.Unpooled.buffer();
        try{
            var payload=new LinkPhoneNet.Snapshot(largeWire,true);
            LinkPhoneNet.Snapshot.CODEC.encode(buffer,payload);
            h.assertTrue(LinkPhoneNet.Snapshot.CODEC.decode(buffer).equals(payload)&&!buffer.isReadable(),"Actual wire codec round trip beyond old string limit");
        }finally{buffer.release();}
        var address=new LinkPhoneView.Row("directory:works","place","Patio de obras","Dirección","Materiales, turnos y acceso por portones.",false,false,"");
        var metro=new LinkPhoneView(true,10,1,java.util.List.of(),java.util.List.of(),java.util.List.of(),java.util.List.of(),java.util.List.of(),java.util.Collections.nCopies(64,address),java.util.List.of(),java.util.List.of());
        h.assertTrue(LinkPhoneView.decode(metro.encode()).district().size()==64,"Metropolitan directory round-trip");
        var hostile=new LinkPhoneView.Row("active","contract:one","Título","Destino","\u0001".repeat(640),true,true,"TRACKED");
        var extreme=new LinkPhoneView(true,10,1,java.util.Collections.nCopies(20,hostile),java.util.Collections.nCopies(9,hostile),java.util.Collections.nCopies(10,hostile),java.util.List.of(),java.util.List.of(),java.util.Collections.nCopies(64,hostile),java.util.List.of(),java.util.Collections.nCopies(40,hostile));
        var compacted=LinkPhoneView.decode(extreme.encode());
        h.assertTrue(compacted.jobs().size()==10&&compacted.careers().size()==40&&compacted.messages().stream().allMatch(row->row.unread()&&row.reply()&&row.key().equals("contract:one")&&row.choice().equals("TRACKED")),"Compaction never loses action keys or unread flags");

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
