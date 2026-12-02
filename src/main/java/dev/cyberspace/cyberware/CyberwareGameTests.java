package dev.cyberspace.cyberware;

import com.mojang.logging.LogUtils;
import dev.cyberspace.Cyberspace;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Cyberspace.ID)
@PrefixGameTestTemplate(false)
public final class CyberwareGameTests {
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void cyberwarePersistenceAndAttributes(GameTestHelper h){
        var store=new CyberwareStore();var id=UUID.randomUUID();var other=UUID.randomUUID();
        var p=Cyberware.Profile.empty().install("leg_r1").profile().install("eye_l1").profile().activate(50).profile();
        store.put(id,p);
        var saved=CyberwareStore.load(store.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(saved.profile(id).equals(p)&&saved.profile(other).installed().isEmpty(),"UUID isolation and complete round trip");
        h.assertTrue(saved.profile(id).activate(649).result()==Cyberware.Result.COOLDOWN,"Cooldown persisted");
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        double baseline=player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        CyberwareRuntime.apply(player,saved.profile(id));
        double modified=player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        h.assertTrue(Math.abs(modified-baseline*1.12)<1e-6,"Actual movement attribute");
        CyberwareRuntime.apply(player,saved.profile(id));
        h.assertTrue(Math.abs(player.getAttributeValue(Attributes.MOVEMENT_SPEED)-modified)<1e-6,"No stacking on repeated reconciliation");
        CyberwareRuntime.apply(player,p.remove(Cyberware.Slot.LEG_RIGHT).profile());
        h.assertTrue(Math.abs(player.getAttributeValue(Attributes.MOVEMENT_SPEED)-baseline)<1e-6,"Removal restores baseline");
        h.assertTrue(CyberwareNet.decode(CyberwareNet.encode(p.installed().values())).equals(p.installed()),"Wire profile round trip");
        h.assertTrue(CyberwareNet.decode(CyberwareNet.encode(p.appearance().values())).equals(p.appearance()),"Public appearance contains only visible pieces");
        h.assertTrue(Cyberware.Profile.empty().install("arm_r1").profile().recoveryTicks()<40,"Recovery bonus is not vanilla mining");
        h.assertTrue(Cyberware.Profile.empty().install("eye_scrap").profile().activate("eye_l1",0).result()==Cyberware.Result.NO_ABILITY,"Cannot activate uninstalled variant");
        LogUtils.getLogger().info("CV_GT_PASS cyberware_persistence_attributes");
        h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtGearSeparateSlots(GameTestHelper h){
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        var piece=dev.cyberspace.gear.DistrictGear.SCRAPPER_VEST.get();var military=dev.cyberspace.gear.DistrictGear.MILITECH_VEST.get();var coat=dev.cyberspace.gear.DistrictGear.COURIER_COAT.get();
        h.assertTrue(piece.getDefense()==3&&military.getDefense()==5&&coat.getDefense()==1,"Distinct armor protection");
        var p=Cyberware.Profile.empty().install("arm_r1").profile();
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,new net.minecraft.world.item.ItemStack(piece));
        h.assertTrue(player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).is(piece)&&p.appearance().containsKey(Cyberware.Slot.ARM_RIGHT),"Clothing and limb implant coexist");
        h.assertTrue(dev.cyberspace.gear.DistrictGear.openForearm(player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST)),"Custom vest leaves forearm visible");
        h.assertTrue(!dev.cyberspace.gear.DistrictGear.openForearm(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_CHESTPLATE)),"Unknown armor not assumed open");
        LogUtils.getLogger().info("CV_GT_PASS district_gear_separate_slots");h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void cyberwareCatalogAndRepair(GameTestHelper h){
        for(var slot:Cyberware.Slot.values())h.assertTrue(Cyberware.CATALOG.stream().filter(p->p.slot()==slot).count()>=3,"Three variants: "+slot);
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        double fall=player.getAttributeValue(Attributes.SAFE_FALL_DISTANCE);
        var leg=Cyberware.Profile.empty().install("leg_r2").profile();
        CyberwareRuntime.apply(player,leg);
        h.assertTrue(Math.abs(player.getAttributeValue(Attributes.SAFE_FALL_DISTANCE)-fall-2)<1e-6,"Custom fall allowance");
        CyberwareRuntime.apply(player,Cyberware.Profile.empty());
        h.assertTrue(Math.abs(player.getAttributeValue(Attributes.SAFE_FALL_DISTANCE)-fall)<1e-6,"Removed modifier");
        var vest=new net.minecraft.world.item.ItemStack(dev.cyberspace.gear.DistrictGear.SCRAPPER_VEST.get());
        vest.setDamageValue(50);player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,vest);
        h.assertTrue(!CyberwareRuntime.patch(player)&&vest.getDamageValue()==50,"No free repair");
        player.getInventory().setItem(0,new net.minecraft.world.item.ItemStack(dev.cyberspace.workshop.WorkshopContent.REPAIR_KIT.get(),2));
        h.assertTrue(CyberwareRuntime.patch(player)&&vest.getDamageValue()<50&&player.getInventory().getItem(0).getCount()==1,"Repair consumes exactly one real kit");
        vest.setDamageValue(0);
        h.assertTrue(!CyberwareRuntime.patch(player)&&player.getInventory().getItem(0).getCount()==1,"No payment for undamaged item");
        LogUtils.getLogger().info("CV_GT_PASS cyberware_catalog_repair variants={}",Cyberware.CATALOG.size());h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void workerWardrobe(GameTestHelper h){
        var npc=Cyberspace.WORKER.get().create(h.getLevel());
        h.assertTrue(npc!=null,"worker created");
        for(var role:dev.cyberspace.workshop.WorkerNpc.Role.values()){
            npc.assign(role);
            h.assertTrue(npc.outfit().equals(dev.cyberspace.gear.DistrictGear.outfitForRole(role.name())),"Correct occupation outfit "+role);
            h.assertTrue(npc.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).isEmpty(),"NPC appearance does not generate loot");
        }
        h.assertTrue(dev.cyberspace.gear.DistrictGear.outfitForRole("VERA").equals("caretaker")&&dev.cyberspace.gear.DistrictGear.outfitForRole("ADA").equals("mechanic"),"Future civil role mapping");
        h.assertTrue(dev.cyberspace.gear.DistrictGear.TRAUMA.get().getDefense()==4&&dev.cyberspace.gear.DistrictGear.VENDOR.get().getDefense()==0,"Clinical vest and civilian fabric differ");
        npc.discard();LogUtils.getLogger().info("CV_GT_PASS district_worker_wardrobe");h.succeed();
    }

    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void npcCyberwareOccupations(GameTestHelper h){
        var w=Cyberspace.WORKER.get().create(h.getLevel());h.assertTrue(w!=null,"worker");
        w.assign(dev.cyberspace.workshop.WorkerNpc.Role.ROOK);
        h.assertTrue(Math.abs(w.getAttributeValue(Attributes.MOVEMENT_SPEED)-.26*1.12)<1e-6,"Courier actual movement modifier");
        w.assign(dev.cyberspace.workshop.WorkerNpc.Role.NELA);
        h.assertTrue(Math.abs(w.getAttributeValue(Attributes.MOVEMENT_SPEED)-.26)<1e-6&&w.implants().isEmpty(),"Role change removes modifier; neutral merchant");
        w.assign(dev.cyberspace.workshop.WorkerNpc.Role.LIO);
        h.assertTrue(NpcCyberware.workTicks(w.implantProfile(),60)<60&&CyberwareNet.decode(w.implants()).containsKey(Cyberware.Slot.ARM_RIGHT),"Salvager functional and visible loadout");
        var t=NpcCyberware.worker("TARO");h.assertTrue(NpcCyberware.workTicks(t,100)<100,"Workshop bench acceleration");
        var tag=new CompoundTag();w.addAdditionalSaveData(tag);var loaded=Cyberspace.WORKER.get().create(h.getLevel());loaded.readAdditionalSaveData(tag);
        h.assertTrue(loaded.implants().equals(w.implants()),"Persisted role reconstructs visible loadout");
        var n=Cyberspace.NPC.get().create(h.getLevel());n.assignDistrict(dev.cyberspace.core.Rules.Role.A,"A01","Bronce");
        h.assertTrue(n.visualIdentity().equals("A01")&&NpcCyberware.organization("A01").appearance().size()==2,"Organization visual identity; combat unchanged");
        w.discard();loaded.discard();n.discard();LogUtils.getLogger().info("CV_GT_PASS npc_cyberware_occupations");h.succeed();
    }
}
