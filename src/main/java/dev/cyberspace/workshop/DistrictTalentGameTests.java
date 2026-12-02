package dev.cyberspace.workshop;

import com.mojang.logging.LogUtils;
import dev.cyberspace.Cyberspace;
import dev.cyberspace.cyberware.Cyberware;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static dev.cyberspace.workshop.DistrictTalents.Talent;
import static dev.cyberspace.workshop.DistrictTalents.Result;
import static dev.cyberspace.workshop.DistrictTalents.Attribute;

@GameTestHolder(Cyberspace.ID)
@PrefixGameTestTemplate(false)
public final class DistrictTalentGameTests {
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void districtTalents(GameTestHelper h){
        var a=UUID.randomUUID();var b=UUID.randomUUID();var l=new WorkshopLedger();var t=new DistrictTalents();
        h.assertTrue(t.raise(l,a,Attribute.BODY)==Result.OFFLINE,"District gate");
        l.bindMap();for(int i=0;i<WorkshopLedger.PHASE;i++)l.advance(true,false);
        h.assertTrue(DistrictTalents.level(l,a)==1&&t.attributePoints(l,a)==7&&t.perkPoints(l,a)==1,"Independent starter pools");
        h.assertTrue(t.unlock(l,a,Talent.BRUTE_FORCE)==Result.ATTRIBUTE,"Attribute threshold");
        h.assertTrue(t.raise(l,a,Attribute.BODY)==Result.OK&&t.unlock(l,a,Talent.BRUTE_FORCE)==Result.OK,"Root purchase");
        h.assertTrue(t.unlock(l,a,Talent.BRUTE_FORCE)==Result.OWNED,"No duplicate");
        h.assertTrue(t.raise(l,a,Attribute.TECHNICAL)==Result.OK&&t.unlock(l,a,Talent.SALVAGE_PRO)==Result.NO_POINTS,"Attribute is not perk currency");
        var cancelled=UUID.randomUUID();h.assertTrue(l.reserveDelivery(cancelled,a,1)&&l.cancelDeliveryReservation(cancelled,a),"Cancelled delivery");
        h.assertTrue(DistrictTalents.xp(l,a)==0,"No XP for cancellation");
        var lot=UUID.randomUUID();h.assertTrue(l.reserveDelivery(lot,a,1)&&l.pickUpDelivery(lot,a,"merchant")&&l.completeDelivery(lot,a,"workshop"),"Real settlement");
        h.assertTrue(DistrictTalents.xp(l,a)==60,"Real character XP from delivery");
        l.awardProfession(a,WorkshopLedger.Profession.RECOVERY,30);
        h.assertTrue(DistrictTalents.level(l,a)==1&&DistrictTalents.xp(l,a)==60,"Professional XP is independent");
        l.practiceXP(a,20,1);
        h.assertTrue(DistrictTalents.level(l,a)==2&&t.perkPoints(l,a)==1&&DistrictTalents.xp(l,b)==0,"Level and isolated points");
        h.assertTrue(t.unlock(l,a,Talent.SALVAGE_PRO)==Result.OK&&t.perkPoints(l,a)==0,"Second earned perk");
        h.assertTrue(t.unlock(l,a,Talent.FIELD_TECH)==Result.ATTRIBUTE,"Rank 9 gate");
        var reg=h.getLevel().registryAccess();t=DistrictTalents.load(t.save(new CompoundTag(),reg),reg);
        h.assertTrue(t.active(l,a).equals(EnumSet.of(Talent.BRUTE_FORCE,Talent.SALVAGE_PRO))&&t.active(l,b).isEmpty(),"Persistence and privacy");
        h.assertTrue(t.active(new WorkshopLedger(),a).isEmpty(),"Fail closed");
        h.assertTrue(DistrictTalentRuntime.recoveryTicks(22,EnumSet.of(Talent.SALVAGE_PRO))==20,"Recovery floor");
        h.assertTrue(DistrictTalentRuntime.repairAmount(100,EnumSet.of(Talent.FIELD_TECH))==30,"Repair efficiency");
        h.assertTrue(DistrictTalentRuntime.scanRange(16,9,EnumSet.of(Talent.NETWORK_MAPPING))==21.5,"Data range");
        h.assertTrue(DistrictTalentRuntime.cooldown(100,Cyberware.Ability.DIAGNOSTIC,EnumSet.of(Talent.ICE_OPTIMIZATION))==85,"Data cooldown");
        h.assertTrue(DistrictTalentRuntime.cooldown(100,Cyberware.Ability.RUSH,EnumSet.of(Talent.CHROME_TUNING))==90,"Chrome cooldown");
        var npc=Cyberspace.WORKER.get().create(h.getLevel());h.assertTrue(npc!=null,"Attribute probe");
        double speed=npc.getAttributeValue(Attributes.MOVEMENT_SPEED);
        var attrs=new EnumMap<Attribute,Integer>(Attribute.class);attrs.put(Attribute.REFLEXES,7);
        DistrictTalentRuntime.apply(npc,EnumSet.noneOf(Talent.class),attrs);DistrictTalentRuntime.apply(npc,EnumSet.noneOf(Talent.class),attrs);
        h.assertTrue(Math.abs(npc.getAttributeValue(Attributes.MOVEMENT_SPEED)-speed*1.02)<.0001,"Attribute applied exactly once");
        DistrictTalentRuntime.apply(npc,EnumSet.noneOf(Talent.class),new EnumMap<>(Attribute.class));
        h.assertTrue(Math.abs(npc.getAttributeValue(Attributes.MOVEMENT_SPEED)-speed)<.0001,"Modifier removed");npc.discard();
        var old=new CompoundTag();old.put("Players",new CompoundTag());
        h.assertTrue(DistrictTalents.load(old,reg).attributePoints(l,a)==8,"Old build reset without losing earned levels");
        h.assertTrue(Talent.values().length==66,"Sixty-six graph nodes");
        var view=RpgView.of(l,t,a);h.assertTrue(view.nodes().size()==66&&RpgView.decode(view.encode()).equals(view),"Private graph codec");
        h.assertTrue(!RpgView.of(new WorkshopLedger(),t,a).available(),"No graph outside district");
        h.assertTrue(view.nextLevelXp()==DistrictBalance.nextXp(2)&&view.levelProgress()==0,"XP to next level from real earned total");
        var invalidNodes=new java.util.ArrayList<>(view.nodes());invalidNodes.add(invalidNodes.getFirst());
        boolean rejected=false;
        try{new RpgView(true,view.level(),view.xp(),view.attributePoints(),view.perkPoints(),view.attributes(),invalidNodes,view.bindings());}catch(IllegalArgumentException expected){rejected=true;}
        h.assertTrue(rejected,"Reject duplicate node coordinates and identity");
        h.assertTrue(Talent.BULWARK.secondary==Talent.FIELD_MEDIC&&!Talent.BULWARK.requirements(EnumSet.of(Talent.ADRENALINE)),"Cross branch capstone gate");
        h.assertTrue(t.refund(l,a,Talent.SALVAGE_PRO)==Result.OK&&t.perkPoints(l,a)==1,"Leaf refund returns one point");
        h.assertTrue(DistrictRpgActions.rationHealing(EnumSet.of(Talent.FIELD_MEDIC,Talent.EMERGENCY_PROTOCOL),true)==6,"Critical ration");
        h.assertTrue(DistrictRpgActions.dashCooldown(EnumSet.of(Talent.EXPRESS),true)==40,"Cargo dash cooldown");
        h.assertTrue(DistrictTalentRuntime.fabricationTicks(80,EnumSet.of(Talent.INDUSTRIAL_FOCUS))==52,"Industrial fabrication");
        h.assertTrue(t.raise(l,a,Attribute.INTELLIGENCE)==Result.OK&&t.unlock(l,a,Talent.SIGNAL_READER)==Result.OK,"Unlock active skill");
        h.assertTrue(t.bind(l,a,0,"SCAN")&&t.bind(l,a,1,"SCAN")&&t.binding(a,0).isEmpty()&&t.binding(a,1).equals("SCAN"),"Move ability between slots");
        h.assertTrue(!t.bind(l,b,0,"SCAN")&&!t.bind(l,a,3,"SCAN")&&!t.bind(l,a,2,"DASH"),"Binding authority and range");
        h.assertTrue(t.begin(l,a,Talent.SIGNAL_READER,600)&&!t.begin(l,a,Talent.SIGNAL_READER,600),"Single activation per cooldown");
        t=DistrictTalents.load(t.save(new CompoundTag(),reg),reg);
        h.assertTrue(t.remaining(l,a,Talent.SIGNAL_READER)==600&&!t.ready(l,a,Talent.SIGNAL_READER)&&t.binding(a,1).equals("SCAN"),"Cooldown and binding survive reload");
        h.assertTrue(t.refund(l,a,Talent.SIGNAL_READER)==Result.OK&&t.unlock(l,a,Talent.SIGNAL_READER)==Result.OK&&!t.ready(l,a,Talent.SIGNAL_READER)&&t.binding(a,1).isEmpty(),"Refund cannot reset cooldown or retain binding");
        h.assertTrue(Talent.MEASURED_CUT.exclusive(Talent.PATIENT_OPERATOR)&&Talent.PATIENT_OPERATOR.exclusive(Talent.MEASURED_CUT),"Mutually exclusive specialization");
        h.assertTrue(Talent.PERFECT_TIMING.cost()==2&&Talent.PRECISE_HANDS.cost()==1,"Capstone budget");
        h.assertTrue(RecoveryWork.precisionWindow(30,40,EnumSet.of(Talent.PRECISE_HANDS))&&!RecoveryWork.precisionWindow(10,40,EnumSet.of(Talent.PRECISE_HANDS)),"Timing window");
        h.assertTrue(RecoveryWork.precisionDuration(40,27,EnumSet.of(Talent.MEASURED_CUT))==34&&RecoveryWork.precisionXp(EnumSet.of(Talent.MASTER_OPERATOR))==8,"Timing alternatives");
        h.assertTrue(RpgComposure.required(EnumSet.of(Talent.CONTROLLED_BREATH))==20&&RpgComposure.mitigation(EnumSet.of(Talent.UNFLINCHING),true)==.25f,"Composure");
        var inv=new net.minecraft.world.SimpleContainer(3);var scrap=WorkshopContent.SCRAP.get();var el=WorkshopContent.ELECTRONICS.get();
        inv.setItem(0,new net.minecraft.world.item.ItemStack(scrap,3));inv.setItem(1,new net.minecraft.world.item.ItemStack(el));
        h.assertTrue(RpgFieldEngineering.craft(inv,3)&&InventoryOps.count(inv,3,scrap)==0&&InventoryOps.count(inv,3,el)==0&&InventoryOps.count(inv,3,WorkshopContent.REPAIR_KIT.get())==1,"Physical kit recipe");
        h.assertTrue(!RpgFieldEngineering.craft(inv,3),"Cannot fabricate from nothing");
        var armor=new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_CHESTPLATE);armor.setDamageValue(100);
        h.assertTrue(!RpgFieldEngineering.repair(inv,3,armor,EnumSet.of(Talent.TOOL_PATCH))&&armor.getDamageValue()==100,"No free repair");
        inv.setItem(1,new net.minecraft.world.item.ItemStack(scrap,2));
        h.assertTrue(RpgFieldEngineering.repair(inv,3,armor,EnumSet.of(Talent.TOOL_PATCH))&&armor.getDamageValue()<100&&InventoryOps.count(inv,3,scrap)==0,"Repair consumes material");
        h.assertTrue(RpgNeuralInterface.installed(Cyberware.Profile.empty().install("os_deck").profile())&&!RpgNeuralInterface.installed(Cyberware.Profile.empty()),"Hardware gate");
        int ram=t.ram(l,a);h.assertTrue(t.spendRam(l,a,ram)&&!t.spendRam(l,a,1),"Finite RAM");
        t=DistrictTalents.load(t.save(new CompoundTag(),reg),reg);
        h.assertTrue(t.ram(l,a)==0,"RAM persists");
        for(int i=0;i<200;i++)l.advance(true,false);
        h.assertTrue(t.ram(l,a)==1&&RpgNeuralInterface.rebootRemaining(100,true)==60,"Regeneration and firmware effect");
        h.assertTrue(t.restoreRam(l,a,3)&&t.ram(l,a)==4&&!t.restoreRam(l,a,3),"Bounded firmware recharge");
        for(int seed=0;seed<64;seed++){
            var q=new RpgCircuit(seed);boolean solved=false;
            for(int first=0;first<4;first++)for(int second=4;second<16;second++)for(int third=4;third<16;third++){
                var p=new RpgCircuit(seed);
                if(p.pick(first)==RpgCircuit.Result.NEXT&&p.pick(second)==RpgCircuit.Result.NEXT&&p.pick(third)==RpgCircuit.Result.COMPLETE)solved=true;
            }
            h.assertTrue(solved,"Guaranteed valid circuit "+seed);
            h.assertTrue(q.pick(16)==RpgCircuit.Result.INVALID&&q.progress==0,"Invalid selection cannot mutate puzzle");
        }
        for(int i=0;i<6;i++)h.assertTrue(t.raise(l,b,Attribute.COOL)==Result.OK,"Cool requirement");
        l.practiceXP(b,DistrictBalance.threshold(2),1);
        h.assertTrue(t.unlock(l,b,Talent.PRECISE_HANDS)==Result.OK&&t.unlock(l,b,Talent.MEASURED_CUT)==Result.OK,"Precision path");
        h.assertTrue(t.check(l,b,Talent.PATIENT_OPERATOR)==Result.EXCLUSIVE,"Exclusive path rejected by authority");
        h.assertTrue(t.refund(l,b,Talent.PRECISE_HANDS)==Result.PREREQUISITE,"Cannot sever live dependency");
        h.assertTrue(t.refund(l,b,Talent.MEASURED_CUT)==Result.OK&&t.unlock(l,b,Talent.PATIENT_OPERATOR)==Result.OK,"Change specialization safely");
        var world=h.getLevel();var pos=h.absolutePos(new net.minecraft.core.BlockPos(2,2,3));
        var block=WorkshopContent.ELECTRONICS_NODE.get();world.setBlockAndUpdate(pos,block.defaultBlockState());
        h.assertTrue(RecoveryWork.reserveBreach(a,world,pos)&&!RecoveryWork.reserveBreach(b,world,pos),"Exclusive firmware claim");
        h.assertTrue(!RecoveryWork.reserve(b,world,pos,block,world.getGameTime(),40),"Ordinary recovery cannot steal circuit");
        h.assertTrue(!RecoveryWork.reserveNpc(b,world,pos,world.getGameTime()),"NPC cannot steal circuit");
        RecoveryWork.releaseBreach(b,world,pos);
        h.assertTrue(RecoveryWork.ownsBreach(a,world,pos),"Foreign release denied");
        RecoveryWork.releaseBreach(a,world,pos);
        var bag=new net.minecraft.world.SimpleContainer(1);
        bag.setItem(0,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE,64));
        h.assertTrue(block.extractFirmware(world,pos,bag,1)==RecoveryNodeBlock.Result.FULL&&!world.getBlockState(pos).getValue(RecoveryNodeBlock.DEPLETED),"Full inventory keeps node");
        bag.setItem(0,net.minecraft.world.item.ItemStack.EMPTY);
        h.assertTrue(block.extractFirmware(world,pos,bag,1)==RecoveryNodeBlock.Result.EXTRACTED&&InventoryOps.count(bag,1,WorkshopContent.FIRMWARE.get())==1,"Actual firmware extraction");
        h.assertTrue(block.extract(world,pos,bag,1)==RecoveryNodeBlock.Result.DEPLETED&&InventoryOps.count(bag,1,WorkshopContent.ELECTRONICS.get())==0,"Cannot extract both outputs");
        var packed=new net.minecraft.world.SimpleContainer(3);
        packed.setItem(0,new net.minecraft.world.item.ItemStack(scrap,4));packed.setItem(1,new net.minecraft.world.item.ItemStack(el,2));packed.setItem(2,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE,64));
        h.assertTrue(!RpgFieldEngineering.craft(packed,3)&&InventoryOps.count(packed,3,scrap)==4&&InventoryOps.count(packed,3,el)==2,"No materials lost if output will not fit");
        LogUtils.getLogger().info("CV_GT_PASS district_talents");h.succeed();
    }
}
