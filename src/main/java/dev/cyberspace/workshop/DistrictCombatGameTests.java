package dev.cyberspace.workshop;
import com.mojang.logging.LogUtils;
import dev.cyberspace.Cyberspace;
import dev.cyberspace.core.CombatRules;
import dev.cyberspace.core.CombatRules.Weapon;
import dev.cyberspace.core.Rules;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
@GameTestHolder(Cyberspace.ID)
@PrefixGameTestTemplate(false)
public final class DistrictCombatGameTests{
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtCombatLedger(GameTestHelper h){
        var l=new WorkshopLedger();l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        var a=UUID.randomUUID();var b=UUID.randomUUID();long now=l.activeTicks();
        h.assertTrue(!l.combat.accept(a,Rules.Role.C,now)&&l.combat.accept(a,Rules.Role.A,now)&&!l.combat.accept(a,Rules.Role.B,now),"Voluntary single contract");
        h.assertTrue(l.combat.claim(a,"B03",now)&&!l.combat.claim(a,"B04",now),"One reserved target");
        h.assertTrue(l.combat.accept(b,Rules.Role.A,now)&&!l.combat.claim(b,"B03",now),"No stolen target");
        h.assertTrue(!l.combat.win(a,Rules.Role.A,"B03",CombatRules.Family.BLUNT,now)&&!l.combat.win(b,Rules.Role.B,"B03",CombatRules.Family.BLUNT,now),"No allied or foreign settlement");
        var legacy=l.combat.save();legacy.remove("OrganizationSchema");var migrated=new CombatRecords();migrated.load(legacy,now);h.assertTrue(migrated.contract(a,now)==null&&migrated.reputation(a,Rules.Role.A)==0,"No inherited legacy affiliation or contract");
        var registry=h.getLevel().registryAccess();l=WorkshopLedger.load(l.save(new CompoundTag(),registry),registry);
        h.assertTrue(l.combat.claimant("B03",now).equals(a)&&!l.combat.canClaim(b,"B03",now),"Claim survives restart");
        h.assertTrue(l.combat.spend(a,now,25,20)&&!l.combat.spend(a,now,25,20)&&l.combat.stamina(a,now)==75,"Shared action delay");
        h.assertTrue(l.settleIntervention(a,Rules.Role.B,"B03",CombatRules.Family.BLUNT)&&!l.settleIntervention(a,Rules.Role.B,"B03",CombatRules.Family.BLUNT),"One real settlement");
        h.assertTrue(l.combat.xp(a)==30&&l.combat.reputation(a,Rules.Role.A)==2&&l.combat.reputation(a,Rules.Role.B)==-3&&l.combat.mastery(a,CombatRules.Family.BLUNT)==1,"Standing, XP and familiarity");
        h.assertTrue(!l.combat.accept(a,Rules.Role.A,now)&&l.credits(a)==0&&l.completedDistrictJobs(a)==1&&l.daily(a).priority()==1,"No instant farm or invented money");
        h.assertTrue(l.combat.claimant("B03",now)==null&&l.combat.blueprint(a,Weapon.INDUSTRIAL_RAM)&&!l.combat.blueprint(a,Weapon.ION_DRIVER)&&!l.combat.blueprint(b,Weapon.INDUSTRIAL_RAM),"Claim released and faction blueprint earned");
        h.assertTrue(l.combat.claim(b,"B03",now)&&l.combat.cancel(b,now)&&l.combat.claimant("B03",now)==null,"Cancellation releases reservation");
        var reg=h.getLevel().registryAccess();l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);
        h.assertTrue(l.combat.xp(a)==30&&l.combat.stamina(a,now)==75&&!l.combat.ready(a,now)&&l.combat.xp(b)==0,"Persistence and isolation");
        h.assertTrue(DistrictTalents.xp(l,a)==160&&l.maraJobs(a)==1,"Combat feeds RPG");
        var inv=new SimpleContainer(4);var scrap=WorkshopContent.SCRAP.get();var el=WorkshopContent.ELECTRONICS.get();
        inv.setItem(0,new ItemStack(scrap,5));inv.setItem(1,new ItemStack(el,2));
        h.assertTrue(CombatArsenal.craft(inv,4,CombatArsenal.item(Weapon.SIDEARM),1,5,2),"Physical weapon construction");
        h.assertTrue(InventoryOps.count(inv,4,scrap)==0&&InventoryOps.count(inv,4,el)==0,"Material conservation");
        var gun=inv.getItem(0);h.assertTrue(gun.is(CombatArsenal.item(Weapon.SIDEARM))&&CombatArsenal.magazine(gun,Weapon.SIDEARM)==0,"New weapon empty");
        inv.setItem(1,new ItemStack(CombatArsenal.KINETIC.get(),7));
        h.assertTrue(CombatArsenal.reload(inv,4,gun,Weapon.SIDEARM)==5&&InventoryOps.count(inv,4,CombatArsenal.KINETIC.get())==2,"Real reload");
        h.assertTrue(CombatArsenal.reload(inv,4,gun,Weapon.SIDEARM)==0&&CombatArsenal.magazine(gun.copy(),Weapon.SIDEARM)==5,"No duplicated ammo; magazine travels with item");
        CombatArsenal.magazine(gun,Weapon.SIDEARM,4);
        h.assertTrue(CombatArsenal.reload(inv,4,gun,Weapon.SIDEARM)==1&&InventoryOps.count(inv,4,CombatArsenal.KINETIC.get())==1,"Partial refill exact");
        var packed=new SimpleContainer(3);packed.setItem(0,new ItemStack(scrap,6));packed.setItem(1,new ItemStack(el,3));packed.setItem(2,new ItemStack(Items.STONE,64));
        h.assertTrue(!CombatArsenal.craft(packed,3,CombatArsenal.item(Weapon.SIDEARM),1,5,2)&&InventoryOps.count(packed,3,scrap)==6,"Full inventory fails atomically");
        var view=new CombatNet.View(true,"Vector",2,5,75,"Chatarreros","B03",300,"",true);
        h.assertTrue(view.valid()&&CombatNet.View.decode(new com.google.gson.Gson().toJson(view)).equals(view),"Private HUD codec");
        h.assertTrue(l.combat.defend(a,now,100)&&!l.combat.defend(a,now,60),"Defensive cooldown is shared across devices");
        l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);
        h.assertTrue(!l.combat.defenseReady(a,now+99)&&l.combat.defenseReady(a,now+100),"Defensive cooldown survives restart");
        h.assertTrue(CombatDefense.factor(java.util.EnumSet.of(DistrictTalents.Talent.BARRIER_TUNING))==.40f&&CombatDefense.delay(java.util.EnumSet.of(DistrictTalents.Talent.BARRIER_CAPACITOR))==60,"Defensive talent changes actual effect");
        var npc=Cyberspace.NPC.get().create(h.getLevel());h.assertTrue(npc!=null,"NPC equipment probe");
        var model=CombatRules.npcWeapon("B04");npc.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,CombatArsenal.npcStack(model,model.capacity));
        h.assertTrue(npc.getMainHandItem().is(CombatArsenal.item(Weapon.TECH))&&CombatArsenal.magazine(npc.getMainHandItem(),model)==model.capacity,"NPC carries same physical catalogue item");
        npc.discard();
        var modBag=new SimpleContainer(4);var modGun=new ItemStack(CombatArsenal.item(Weapon.SIDEARM));
        modBag.setItem(0,modGun);modBag.setItem(1,new ItemStack(scrap,3));modBag.setItem(2,new ItemStack(el,3));
        var recovery=WeaponFirmware.Module.RECOVERY;
        h.assertTrue(!WeaponFirmware.install(modBag,4,modGun,recovery,1)&&!WeaponFirmware.install(modBag,4,modGun,WeaponFirmware.Module.CAPACITOR,3),"Rank and technology gate");
        h.assertTrue(!WeaponFirmware.install(modBag,4,modGun,recovery,2),"Street quality has no module slot");
        WeaponQuality.write(modGun,Weapon.SIDEARM,2);
        h.assertTrue(WeaponFirmware.install(modBag,4,modGun,recovery,2)&&!WeaponFirmware.install(modBag,4,modGun,recovery,3),"One permanent slot");
        h.assertTrue(InventoryOps.count(modBag,4,scrap)==0&&InventoryOps.count(modBag,4,el)==0&&WeaponFirmware.installed(modGun.copy(),Weapon.SIDEARM)==recovery,"Material cost and persisted state");
        h.assertTrue(WeaponFirmware.stamina(recovery,10)==7&&WeaponFirmware.interval(recovery,16)==20,"Power tradeoff");
        h.assertTrue(WeaponFirmware.charge(WeaponFirmware.Module.CAPACITOR,24)==20&&WeaponFirmware.stamina(WeaponFirmware.Module.CAPACITOR,20)==23,"Tech tradeoff");
        h.assertTrue(WeaponFirmware.ram(WeaponFirmware.Module.COPROCESSOR)==2&&WeaponFirmware.interval(WeaponFirmware.Module.COPROCESSOR,22)==18,"Smart tradeoff");
        var upgradeBag=new SimpleContainer(4);var upgradeGun=new ItemStack(CombatArsenal.item(Weapon.SIDEARM));upgradeBag.setItem(0,upgradeGun);
        int upScrap=dev.cyberspace.core.WeaponProgression.upgradeScrap(Weapon.SIDEARM),upEl=dev.cyberspace.core.WeaponProgression.upgradeElectronics(Weapon.SIDEARM);
        upgradeBag.setItem(1,new ItemStack(scrap,upScrap));upgradeBag.setItem(2,new ItemStack(el,upEl));
        h.assertTrue(!WeaponQuality.upgrade(upgradeBag,4,upgradeGun,5,2,true,2)&&!WeaponQuality.upgrade(upgradeBag,4,upgradeGun,6,2,true,1),"No early upgrade");
        h.assertTrue(WeaponQuality.upgrade(upgradeBag,4,upgradeGun,6,2,true,2)&&WeaponQuality.tier(upgradeGun,Weapon.SIDEARM)==2&&!WeaponQuality.upgrade(upgradeBag,4,upgradeGun,30,5,true,100),"One certified upgrade");
        h.assertTrue(InventoryOps.count(upgradeBag,4,scrap)==0&&InventoryOps.count(upgradeBag,4,el)==0,"Upgrade pays materials once");
        h.assertTrue(!WeaponFirmware.install(upgradeBag,4,upgradeGun,WeaponFirmware.Module.REGULATOR,5),"Higher module tier cannot fit a T2 socket");
        h.assertTrue(WeaponFirmware.interval(WeaponFirmware.Module.REGULATOR,20)==16&&WeaponFirmware.stamina(WeaponFirmware.Module.REGULATOR,10)==13,"Power alternative tradeoff");
        h.assertTrue(WeaponFirmware.charge(WeaponFirmware.Module.BUFFER,24)==30&&WeaponFirmware.stamina(WeaponFirmware.Module.BUFFER,20)==17,"Tech alternative tradeoff");
        h.assertTrue(WeaponFirmware.ram(WeaponFirmware.Module.INTERFACE)==1&&WeaponFirmware.interval(WeaponFirmware.Module.INTERFACE,22)==26,"Smart alternative tradeoff");
        LogUtils.getLogger().info("CV_GT_PASS district_combat_ledger");h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtCombatGeometry(GameTestHelper h){
        var level=h.getLevel();var from=h.absolutePos(new net.minecraft.core.BlockPos(1,2,3));var middle=h.absolutePos(new net.minecraft.core.BlockPos(3,2,3));var end=h.absolutePos(new net.minecraft.core.BlockPos(5,2,3));
        var source=Cyberspace.NPC.get().create(level);var blocker=Cyberspace.WORKER.get().create(level);var target=Cyberspace.NPC.get().create(level);
        h.assertTrue(source!=null&&blocker!=null&&target!=null,"Three entities");
        for(var pos:java.util.List.of(from,middle,end)){level.setBlockAndUpdate(pos,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());level.setBlockAndUpdate(pos.above(),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());}
        source.moveTo(from.getX()+.5,from.getY(),from.getZ()+.5,0,0);
        blocker.moveTo(middle.getX()+.5,middle.getY(),middle.getZ()+.5,0,0);
        target.moveTo(end.getX()+.5,end.getY(),end.getZ()+.5,0,0);
        level.addFreshEntity(source);level.addFreshEntity(blocker);level.addFreshEntity(target);
        try{
            var a=source.getBoundingBox().getCenter();var b=target.getBoundingBox().getCenter();
            h.assertTrue(DistrictCombat.first(level,source,a,b)==blocker,"Intervening civilian blocks ray");
            blocker.discard();h.assertTrue(DistrictCombat.first(level,source,a,b)==target,"Target is first after obstruction leaves");
            level.setBlockAndUpdate(middle,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            h.assertTrue(!DistrictCombat.clear(level,source,a,b),"Wall blocks attack");
            level.setBlockAndUpdate(middle,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            h.assertTrue(DistrictCombat.clear(level,source,a,b),"Clear ray when wall removed");
        }finally{source.discard();blocker.discard();target.discard();}
        h.assertTrue(DistrictTechnology.panelMode(net.minecraft.world.level.block.Blocks.AMETHYST_BLOCK.defaultBlockState())==dev.cyberspace.core.TechnologyRules.Route.REFLECTOR,"Fictional reflector");
        h.assertTrue(DistrictTechnology.panelMode(net.minecraft.world.level.block.Blocks.CYAN_STAINED_GLASS.defaultBlockState())==dev.cyberspace.core.TechnologyRules.Route.PHASE_SCREEN,"Fictional phase screen");
        h.assertTrue(DistrictTechnology.panelMode(net.minecraft.world.level.block.Blocks.STONE.defaultBlockState())==dev.cyberspace.core.TechnologyRules.Route.DIRECT,"Ordinary wall never phaseable");
        h.assertTrue(!DistrictTechnology.publicPath(new net.minecraft.world.phys.Vec3(48,65,96),new net.minecraft.world.phys.Vec3(48,65,75)),"Protected commerce blocks special routes");
        h.assertTrue(DistrictTechnology.publicPath(new net.minecraft.world.phys.Vec3(46,65,96),new net.minecraft.world.phys.Vec3(50,65,96)),"Public street permits game route");
        h.assertTrue(DistrictTechnology.huntPath(new net.minecraft.world.phys.Vec3(86,59,114),new net.minecraft.world.phys.Vec3(88,59,115))&&!DistrictTechnology.huntPath(new net.minecraft.world.phys.Vec3(86,59,114),new net.minecraft.world.phys.Vec3(86,65,114)),"Hunting routes stay in U01");
        LogUtils.getLogger().info("CV_GT_PASS district_combat_geometry");h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtEquipmentCommission(GameTestHelper h){
        var l=new WorkshopLedger();var id=UUID.randomUUID();var other=UUID.randomUUID();
        var w=Weapon.SIDEARM;var gun=new ItemStack(CombatArsenal.item(w));var scrap=WorkshopContent.SCRAP.get();var el=WorkshopContent.ELECTRONICS.get();
        var inv=new SimpleContainer(4);inv.setItem(0,new ItemStack(scrap,6));inv.setItem(1,new ItemStack(el,3));inv.setItem(2,new ItemStack(Items.STONE,64));inv.setItem(3,new ItemStack(WorkshopContent.REPAIR_KIT.get(),1));
        h.assertTrue(l.commission(id,inv,4,w,gun)==WorkshopLedger.CommissionResult.CLOSED,"No service before district installation");
        l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(l.commission(id,inv,4,w,gun)==WorkshopLedger.CommissionResult.NO_FUNDS,"No unpaid fabrication");
        h.assertTrue(l.sell(id,inv,4,WorkshopContent.REPAIR_KIT.get())==WorkshopLedger.Trade.SOLD,"Earn legitimate service funds");
        inv.setItem(3,new ItemStack(Items.DIRT,64));int balance=l.credits(id),funds=l.workshopFunds(),stock=l.scrap(),electronics=l.electronics(),budget=l.budget();
        h.assertTrue(l.commission(id,inv,4,w,gun)==WorkshopLedger.CommissionResult.MATERIALS_OR_SPACE&&l.credits(id)==balance&&l.workshopFunds()==funds,"Full inventory preserves money");
        h.assertTrue(InventoryOps.count(inv,4,scrap)==6&&InventoryOps.count(inv,4,el)==3,"Full inventory preserves materials");
        inv.setItem(3,ItemStack.EMPTY);
        h.assertTrue(l.commission(id,inv,4,Weapon.PRECISION,new ItemStack(CombatArsenal.item(Weapon.PRECISION)))==WorkshopLedger.CommissionResult.LOCKED,"Elite cannot be bought from civilian workshop");
        var forged=gun.copy();WeaponQuality.write(forged,w,2);
        h.assertTrue(l.commission(id,inv,4,w,forged)==WorkshopLedger.CommissionResult.NO_ASSET,"No upgraded delivery at starter price");
        CombatArsenal.magazine(forged,w,3);WeaponQuality.write(forged,w,1);
        h.assertTrue(l.commission(id,inv,4,w,forged)==WorkshopLedger.CommissionResult.NO_ASSET,"No preloaded delivery");
        h.assertTrue(l.commission(id,inv,4,w,ItemStack.EMPTY)==WorkshopLedger.CommissionResult.NO_ASSET,"Unavailable model does not consume resources");
        h.assertTrue(l.commission(id,inv,4,w,gun)==WorkshopLedger.CommissionResult.OK,"Starter service settles");
        int fee=dev.cyberspace.core.WeaponProgression.commissionFee(w);
        h.assertTrue(l.credits(id)==balance-fee&&l.workshopFunds()==funds+fee&&l.scrap()==stock&&l.electronics()==electronics&&l.budget()==budget,"Conserved credits; no public material or procurement fund consumed");
        h.assertTrue(InventoryOps.count(inv,4,scrap)==1&&InventoryOps.count(inv,4,el)==1&&CombatArsenal.weapon(inv.getItem(3))==w&&CombatArsenal.magazine(inv.getItem(3),w)==0,"One empty equipment output, exact physical materials");
        h.assertTrue(l.profession(id,WorkshopLedger.Profession.MECHANIC).xp()==0&&l.completedDistrictJobs(id)==0&&l.credits(other)==0,"No farmed XP, job credit or foreign funds");
        h.assertTrue(l.commission(id,inv,4,w,gun)==WorkshopLedger.CommissionResult.MATERIALS_OR_SPACE&&l.credits(id)==balance-fee,"Repeat with missing materials never pays again");
        var reg=h.getLevel().registryAccess();l=WorkshopLedger.load(l.save(new CompoundTag(),reg),reg);
        h.assertTrue(l.credits(id)==balance-fee&&l.workshopFunds()==funds+fee,"Settlement survives save");
        var receipts=l.linkReceipts(id);h.assertTrue(receipts.size()==2&&receipts.getFirst().kind()==LinkReceipts.Kind.RETAIL_SELL&&receipts.getLast().kind()==LinkReceipts.Kind.EQUIPMENT_SERVICE&&receipts.getLast().kind().debit()&&receipts.getLast().credits()==fee&&l.linkReceipts(other).isEmpty(),"Private sale and persisted equipment debit receipts");
        LogUtils.getLogger().info("CV_GT_PASS district_equipment_commission");h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtEquipmentProtocol(GameTestHelper h){
        h.assertTrue(new EquipmentNet.Request("start","sidearm").valid()&&new EquipmentNet.Request("refresh","").valid()&&new EquipmentNet.Request("cancel","").valid(),"Only catalogue intentions");
        h.assertTrue(!new EquipmentNet.Request("start","unknown").valid()&&!new EquipmentNet.Request("price","sidearm").valid()&&!new EquipmentNet.Request("cancel","other").valid(),"Reject arbitrary state and foreign cancel IDs");
        var o=new EquipmentNet.Offer("sidearm","Vector","POWER",1,1,1,0,12,5,2,5,true,"");
        var v=new EquipmentNet.View(true,20,1,0,5,2,"",0,false,java.util.List.of(o));
        var gson=new com.google.gson.Gson();
        h.assertTrue(EquipmentNet.View.decode(gson.toJson(v)).equals(v),"Catalogue snapshot round trip");
        h.assertTrue(!new EquipmentNet.View(true,20,1,0,5,2,"",0,false,java.util.List.of(o,o)).valid(),"No duplicate catalogue IDs");
        h.assertTrue(!new EquipmentNet.Offer("sidearm","Vector","SMART",1,1,1,0,12,5,2,5,true,"").valid(),"No mismatched technology");
        var item=new ItemStack(CombatArsenal.item(Weapon.SIDEARM));var session=EquipmentNet.Session.open(100,item);
        h.assertTrue(session.live(220)&&!session.live(221)&&!session.live(99),"Bounded session time");
        h.assertTrue(session.matches(session.token())&&!session.matches("")&&!session.sameItem(item.copy()),"Opaque token and exact held item identity");
        var refresh=session.touch(105,item,false);
        h.assertTrue(refresh.matches(session.token()),"Polling unchanged equipment keeps quote valid");
        var replay=session.touch(106,item,true);
        h.assertTrue(!replay.matches(session.token()),"Explicit action invalidates duplicate packet");
        CombatArsenal.magazine(item,Weapon.SIDEARM,1);
        h.assertTrue(!refresh.sameItem(item)&&!refresh.touch(107,item,false).matches(refresh.token()),"Changed equipment requires new quote");
        h.assertTrue(!EquipmentNet.Session.open(108,item).matches(replay.token()),"New visit cannot be changed by stale screen");
        LogUtils.getLogger().info("CV_GT_PASS district_equipment_protocol");h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtEquipmentSupply(GameTestHelper h){
        var b=EquipmentSupply.Batch.KINETIC_3;
        var inv=new SimpleContainer(4);var scrap=WorkshopContent.SCRAP.get();var el=WorkshopContent.ELECTRONICS.get();
        inv.setItem(0,new ItemStack(scrap,7));inv.setItem(1,new ItemStack(el,4));
        h.assertTrue(b.count()==18&&b.scrap()==6&&b.electronics()==3&&EquipmentSupply.reason(inv,4,b).isEmpty(),"Exact batch costs");
        h.assertTrue(EquipmentSupply.produce(inv,4,b)&&InventoryOps.count(inv,4,CombatArsenal.KINETIC.get())==18&&InventoryOps.count(inv,4,scrap)==1&&InventoryOps.count(inv,4,el)==1,"One atomic supply batch");
        h.assertTrue(!EquipmentSupply.produce(inv,4,b)&&InventoryOps.count(inv,4,CombatArsenal.KINETIC.get())==18,"No repeat without materials");
        var full=new SimpleContainer(3);full.setItem(0,new ItemStack(scrap,8));full.setItem(1,new ItemStack(el,4));full.setItem(2,new ItemStack(Items.STONE,64));
        h.assertTrue(!EquipmentSupply.produce(full,3,b)&&InventoryOps.count(full,3,scrap)==8&&InventoryOps.count(full,3,el)==4,"Full inventory no consumption");
        var cell=EquipmentSupply.Batch.CELL_5;var cells=new SimpleContainer(2);cells.setItem(0,new ItemStack(scrap,5));cells.setItem(1,new ItemStack(el,10));
        h.assertTrue(EquipmentSupply.produce(cells,2,cell)&&InventoryOps.count(cells,2,CombatArsenal.CELL.get())==20,"Consumed slots can receive output");
        h.assertTrue(new EquipmentNet.Request("supply","kinetic_5").valid()&&!new EquipmentNet.Request("supply","kinetic_999").valid(),"Server whitelist");
        h.assertTrue(new EquipmentNet.Supply(b.id,b.label,b.count(),b.scrap(),b.electronics(),18,"").valid()&&!new EquipmentNet.Supply(b.id,b.label,999,b.scrap(),b.electronics(),18,"").valid(),"No fabricated quote");
        LogUtils.getLogger().info("CV_GT_PASS district_equipment_supply");h.succeed();
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtEquipmentRefit(GameTestHelper h){
        var l=new WorkshopLedger();l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        var id=UUID.randomUUID();var other=UUID.randomUUID();var reg=h.getLevel().registryAccess();
        // Explicit save fixture for a character who has already earned the level and trust.
        var saved=l.save(new CompoundTag(),reg);var completed=saved.getCompound("CompletedDistrictJobs");completed.putInt(id.toString(),10);
        var balances=saved.getCompound("Balances");balances.putInt(id.toString(),100);saved.getCompound("CharacterXP").putInt(id.toString(),DistrictBalance.threshold(10));
        var account=new CompoundTag();account.putInt("XP",300);account.putInt("Stamina",100);
        var mastery=new CompoundTag();mastery.putInt("SIDEARM",2);account.put("Mastery",mastery);saved.getCompound("Combat").put(id.toString(),account);
        l=WorkshopLedger.load(saved,reg);
        var gun=new ItemStack(CombatArsenal.item(Weapon.SIDEARM));CombatArsenal.magazine(gun,Weapon.SIDEARM,3);
        var inv=new SimpleContainer(4);inv.setItem(0,gun);var scrap=WorkshopContent.SCRAP.get();var el=WorkshopContent.ELECTRONICS.get();
        inv.setItem(1,new ItemStack(scrap,32));inv.setItem(2,new ItemStack(el,20));
        int funds=l.workshopFunds(),balance=l.credits(id);
        h.assertTrue(!l.refit(id,inv,4,gun,"recovery"),"No module before slot unlock");
        h.assertTrue(!l.refit(other,inv,4,gun,"upgrade")&&!l.refit(id,inv,4,gun.copy(),"upgrade"),"No detached item or unqualified client");
        h.assertTrue(l.refit(id,inv,4,gun,"upgrade")&&WeaponQuality.tier(gun,Weapon.SIDEARM)==2,"Paid calibration without mechanic profession");
        h.assertTrue(l.refit(id,inv,4,gun,"recovery")&&WeaponFirmware.installed(gun,Weapon.SIDEARM)==WeaponFirmware.Module.RECOVERY,"Paid compatible module");
        h.assertTrue(!l.refit(id,inv,4,gun,"recovery")&&!l.refit(id,inv,4,gun,"upgrade")&&!l.refit(id,inv,4,gun,"regulator"),"No repeated upgrade or module");
        h.assertTrue(l.credits(id)==balance-48&&l.workshopFunds()==funds+48&&l.linkReceipts(id).size()==2,"Two actual settlements");
        h.assertTrue(inv.getItem(0)==gun&&CombatArsenal.magazine(gun,Weapon.SIDEARM)==3&&InventoryOps.count(inv,4,scrap)==13&&InventoryOps.count(inv,4,el)==9,"Original item, exact material cost, retained magazine");
        h.assertTrue(l.profession(id,WorkshopLedger.Profession.MECHANIC).xp()==0&&l.completedDistrictJobs(id)==10,"No progression farm");
        h.assertTrue(new EquipmentNet.Request("refit","recovery").valid()&&!new EquipmentNet.Request("refit","unknown").valid(),"Refit protocol whitelist");
        var description=EquipmentInspection.describe(gun);
        h.assertTrue(description.stream().anyMatch(line->line.contains("T2"))&&description.stream().anyMatch(line->line.contains("Recuperador cinético"))&&description.stream().anyMatch(line->line.contains("3/5")),"Inspection reflects retained RPG state and not external model stats");
        h.assertTrue(EquipmentInspection.describe(ItemStack.EMPTY).isEmpty(),"No fabricated inspection of empty item");
        LogUtils.getLogger().info("CV_GT_PASS district_equipment_refit");h.succeed();
    }
}
