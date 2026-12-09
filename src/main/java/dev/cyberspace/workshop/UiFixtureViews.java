package dev.cyberspace.workshop;

import dev.cyberspace.core.CombatRules.Weapon;
import dev.cyberspace.core.WeaponProgression;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;

/** Render fixtures only: detached ledger, never world SavedData or player inventory. */
public final class UiFixtureViews {
    private UiFixtureViews(){}
    private static void gate(){
        if(!Boolean.getBoolean("cyberspace.tacz.clientSmoke"))throw new IllegalStateException("UI fixture outside disposable smoke");
    }
    private static WorkshopLedger ledger(){
        var l=new WorkshopLedger();l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);return l;
    }
    private static SimpleContainer bag(){
        var inv=new SimpleContainer(12);inv.setItem(0,new ItemStack(WorkshopContent.SCRAP.get(),12));inv.setItem(1,new ItemStack(WorkshopContent.ELECTRONICS.get(),8));return inv;
    }
    public static FixerNet.View desk(String role){gate();return deskFixture(role);}
    static FixerNet.View deskFixture(String role){
        var l=ledger();var id=UUID.randomUUID();var inv=bag();
        l.sell(id,inv,12,WorkshopContent.ELECTRONICS.get());
        l.sell(id,inv,12,WorkshopContent.SCRAP.get());
        if(role.equals("Q01")){l.prepareChemical();l.prepareChemical();l.chemicalSupply(id,inv,12,true);l.chemicalSupply(id,inv,12,false);return new FixerNet.View(true,l.credits(id),ChemicalService.rows(l,id,inv,12),role);}
        if(role.equals("S02")){
            for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
            l.salvageTrade(id,inv,12,false,3);l.salvageTrade(id,inv,12,false,3);l.processSalvage();l.processSalvage();
            return new FixerNet.View(true,l.credits(id),SalvageService.rows(l,id,inv,12),role);
        }
        if(role.equals("IVO")){l.enableSewer();l.enableBioFood();l.enableAgriculture();for(int i=0;i<4;i++)l.serveNeighborhood();inv.setItem(3,new ItemStack(WorkshopContent.BIOPROTEIN.get(),4));l.awardProfession(id,WorkshopLedger.Profession.COOK,30);l.professionalTalents.unlock(l,id,ProfessionalTalents.Node.COOK_SUPPLY);}
        var worker=WorkerNpc.Role.valueOf(role);
        if(worker==WorkerNpc.Role.MARA){
            l.publishOffer();
            return new FixerNet.View(true,l.credits(id),FixerDesk.rows(l,id,true,true),role);
        }
        if(worker==WorkerNpc.Role.IVO||worker==WorkerNpc.Role.VERA){
            inv.setItem(2,new ItemStack(WorkshopContent.RATION.get(),2));
            return new FixerNet.View(true,l.credits(id),LocalServiceRows.rows(l,id,worker,inv,12,true,false,unit->unit==5),role);
        }
        if(l.reserveDelivery(UUID.randomUUID(),id,1)&&worker==WorkerNpc.Role.TARO){
            var lot=l.activeDelivery(id);l.pickUpDelivery(lot.id(),id,"merchant");
        }
        return new FixerNet.View(true,l.credits(id),LocalServiceRows.rows(l,id,worker,inv,12,true,false),role);
    }
    public static FixerNet.View playerMarket(boolean deposit,net.minecraft.core.HolderLookup.Provider reg){
        gate();var l=new WorkshopLedger();l.bindMap();l.enableInventory();l.enableSewer();l.enableBioFood();l.enableAgriculture();
        var tag=l.save(new net.minecraft.nbt.CompoundTag(),reg);tag.putBoolean("AlphaInstalled",true);tag.putBoolean("UrbanEnabled",true);tag.putBoolean("MetroEnabled",true);
        l=WorkshopLedger.load(tag,reg);var seller=UUID.randomUUID();var buyer=UUID.randomUUID();
        for(var id:new UUID[]{seller,buyer}){l.alphaArrival(id);l.welcome.start(id);l.welcome.complete(id,WelcomeContract.Path.LOGISTICS);l.welcome.claim(id);l.welcome.chooseFocus(id,id.equals(seller)?WorkshopLedger.Profession.TRADER:WorkshopLedger.Profession.LOGISTICS);}
        l.advance(true,false);tag=l.save(new net.minecraft.nbt.CompoundTag(),reg);tag.getCompound("Balances").putInt(buyer.toString(),300);l=WorkshopLedger.load(tag,reg);
        var goods=new SimpleContainer(9);goods.setItem(0,ResourceQuality.harvested(WorkshopContent.ELECTRONICS.get(),3,2,2));
        if(!l.postPlayerOrder(buyer,1,2,2,1,43))throw new IllegalStateException("Order fixture failed");
        if(!deposit&&!l.listPlayerMarket(seller,goods,9,0,2,80))throw new IllegalStateException("Listing fixture failed");
        var who=deposit?seller:buyer;return new FixerNet.View(true,l.credits(who),MetroMarketRows.rows(l,who,goods,9,0,deposit),deposit?"LONJA_DEPOSIT":"LONJA_PICKUP");
    }
    public static EquipmentNet.View equipment(){gate();return equipmentFixture();}
    static EquipmentNet.View equipmentFixture(){
        var l=ledger();var inv=bag();var id=UUID.randomUUID();
        var supplies=new ArrayList<EquipmentNet.Supply>();
        for(var b:EquipmentSupply.Batch.values())supplies.add(new EquipmentNet.Supply(b.id,b.label,b.count(),b.scrap(),b.electronics(),0,EquipmentSupply.reason(inv,12,b)));
        var offers=new ArrayList<EquipmentNet.Offer>();
        for(var w:Weapon.values()){
            var t=WeaponProgression.base(w);boolean asset=WeaponProgression.stockAsset(w)!=null;
            offers.add(new EquipmentNet.Offer(w.id,w.label,w.technology().name(),t.number,t.level,Math.max(w.mechanicRank,t.rank),(t.number-1)*3,
                WeaponProgression.commissionFee(w),WeaponProgression.fabricationScrap(w),WeaponProgression.fabricationElectronics(w),WeaponProgression.commissionTicks(w)/20,asset,asset?"Créditos insuficientes":"Recurso externo pendiente"));
        }
        return new EquipmentNet.View(true,l.credits(id),1,0,12,8,"",0,false,List.copyOf(offers),"",List.of(),"",List.copyOf(supplies));
    }
    public static RpgView rpg(){gate();return rpgFixture();}
    static RpgView rpgFixture(){var l=ledger();var id=UUID.randomUUID();var t=new DistrictTalents();l.awardProfession(id,WorkshopLedger.Profession.RECOVERY,45);t.raise(l,id,DistrictTalents.Attribute.BODY);t.unlock(l,id,DistrictTalents.Talent.BRUTE_FORCE);return RpgView.decode(RpgView.of(l,t,id).encode());}
    public static LinkPhoneView cookTree(){gate();return cookTreeFixture();}
    static LinkPhoneView cookTreeFixture(){var l=ledger();var id=UUID.randomUUID();l.awardProfession(id,WorkshopLedger.Profession.COOK,60);l.professionalTalents.unlock(l,id,ProfessionalTalents.Node.COOK_SPEED);for(int i=0;i<WorkshopLedger.DAY;i++)l.advance(true,false);l.awardProfession(id,WorkshopLedger.Profession.COOK,60);return DistrictInboxService.phoneView(l,new LinkPersonalData(),new LinkInboxData(),new LinkReplies(),id,48,96);}
    public static LinkPhoneView careers(){gate();return careersFixture();}
    static LinkPhoneView careersFixture(){var l=ledger();var id=UUID.randomUUID();l.awardProfession(id,WorkshopLedger.Profession.RECOVERY,45);return DistrictInboxService.phoneView(l,new LinkPersonalData(),new LinkInboxData(),new LinkReplies(),id,48,96);}
    /** Disposable integrated-server transport fixture, not a map installation test. */
    public static void prepareLiveLink(net.minecraft.server.level.ServerPlayer player){
        gate();
        var level=player.serverLevel();
        if(level.getServer().isDedicatedServer()||level!=level.getServer().overworld())throw new IllegalStateException("Live Link fixture requires integrated Overworld");
        var ledger=WorkshopLedger.get(level);
        if(!ledger.mapBound())ledger.bindMap();
        level.getChunk(DistrictMap.TERMINAL);
        level.setBlockAndUpdate(DistrictMap.TERMINAL,WorkshopContent.TERMINAL.get().defaultBlockState());
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.teleportTo(48.5,65,96.5);
    }
    public record LiveSale(UUID npc,int credits,int treasury,int stock,int receipts,int price){}
    public static LiveSale prepareLiveSale(net.minecraft.server.level.ServerPlayer player){
        gate();var level=player.serverLevel();
        if(level.getServer().isDedicatedServer()||level!=level.getServer().overworld())throw new IllegalStateException("Disposable integrated server required");
        var l=WorkshopLedger.get(level);if(!l.mapBound())throw new IllegalStateException("Link fixture not bound");
        while(!l.workHours())l.advance(true,false);
        var station=WorkerCycle.Layout.district().merchant();
        level.getChunk(station);level.getChunk(station.north());
        if(!DistrictMap.walkable(level,station)||!DistrictMap.walkable(level,station.south()))throw new IllegalStateException("Native market geometry missing");
        level.setBlockAndUpdate(station.north(),WorkshopContent.MARKET.get().defaultBlockState());
        var npc=WorkerCycle.unique(WorkerCycle.inhabitants(level,l)).get(WorkerNpc.Role.NELA);
        if(npc==null){
            npc=dev.cyberspace.Cyberspace.WORKER.get().create(level);
            if(npc==null)throw new IllegalStateException("Cannot create market operator");
            npc.assign(WorkerNpc.Role.NELA);npc.moveTo(station.getX()+.5,station.getY(),station.getZ()+.5,0,0);
            if(!level.addFreshEntity(npc))throw new IllegalStateException("Cannot spawn market operator");
        }
        player.teleportTo(station.getX()+.5,station.getY(),station.getZ()+1.5);
        player.getInventory().clearContent();player.getInventory().setItem(0,new ItemStack(WorkshopContent.SCRAP.get(),2));
        var id=player.getUUID();int price=WorkshopLedger.sellPrice(WorkshopContent.SCRAP.get());
        if(l.tradeCheck(id,player.getInventory(),36,WorkshopContent.SCRAP.get(),false,1)!=WorkshopLedger.Trade.SOLD)
            throw new IllegalStateException("Fixture sale is not executable");
        return new LiveSale(npc.getUUID(),l.credits(id),l.merchantBudget(),l.tradeStock(WorkshopContent.SCRAP.get()),l.linkReceipts(id).size(),price);
    }
    public static void verifyLiveSale(net.minecraft.server.level.ServerPlayer player,LiveSale before){
        gate();if(player.serverLevel().getServer().isDedicatedServer())throw new IllegalStateException("Disposable integrated server required");
        var l=WorkshopLedger.get(player.serverLevel());var id=player.getUUID();var receipts=l.linkReceipts(id);
        if(l.credits(id)!=before.credits()+before.price()||l.merchantBudget()!=before.treasury()-before.price()
            ||l.tradeStock(WorkshopContent.SCRAP.get())!=before.stock()+1||InventoryOps.count(player.getInventory(),36,WorkshopContent.SCRAP.get())!=1
            ||receipts.size()!=before.receipts()+1||receipts.getLast().kind()!=LinkReceipts.Kind.RETAIL_SELL||receipts.getLast().credits()!=before.price())
            throw new IllegalStateException("Live sale/replay violated stock, treasury, inventory or receipt conservation");
    }
    public static LinkPhoneView phone(){gate();return phoneFixture();}
    static LinkPhoneView phoneFixture(){
        var l=ledger();var id=UUID.randomUUID();
        return DistrictInboxService.phoneView(l,new LinkPersonalData(),new LinkInboxData(),new LinkReplies(),id,48,96)
            .withDistrict(LinkDistrictBulletin.current(new DistrictFactions.State(),l.activeTicks()).row())
            .withDirectory(LinkPublicDirectory.rows(l,48,96,"",java.util.Map.of()));
    }
}
