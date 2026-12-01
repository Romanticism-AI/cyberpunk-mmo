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
        h.assertTrue(DistrictTalents.xp(l,a)==29,"Real job plus practice");
        l.awardProfession(a,WorkshopLedger.Profession.RECOVERY,30);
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
        h.assertTrue(Talent.values().length==40,"Forty functional nodes");
        var view=RpgView.of(l,t,a);h.assertTrue(view.nodes().size()==40&&RpgView.decode(view.encode()).equals(view),"Private graph codec");
        h.assertTrue(!RpgView.of(new WorkshopLedger(),t,a).available(),"No graph outside district");
        for(var attr:Attribute.values())for(int branch=0;branch<2;branch++){final int lane=branch;h.assertTrue(java.util.Arrays.stream(Talent.values()).filter(n->n.attribute==attr&&n.branch==lane).count()==4,"Four connected nodes in each lane");}
        h.assertTrue(Talent.BULWARK.secondary==Talent.FIELD_MEDIC&&!Talent.BULWARK.requirements(EnumSet.of(Talent.ADRENALINE)),"Cross branch capstone gate");
        h.assertTrue(t.refund(l,a,Talent.SALVAGE_PRO)==Result.OK&&t.perkPoints(l,a)==1,"Leaf refund returns one point");
        h.assertTrue(DistrictRpgActions.rationHealing(EnumSet.of(Talent.FIELD_MEDIC,Talent.EMERGENCY_PROTOCOL),true)==6,"Critical ration");
        h.assertTrue(DistrictRpgActions.dashCooldown(EnumSet.of(Talent.EXPRESS),true)==40,"Cargo dash cooldown");
        h.assertTrue(DistrictTalentRuntime.fabricationTicks(80,EnumSet.of(Talent.INDUSTRIAL_FOCUS))==52,"Industrial fabrication");
        h.assertTrue(DistrictRpgEconomy.buy(55,true,EnumSet.of(Talent.MARKET_MASTER))==47&&DistrictRpgEconomy.sale(32,true,EnumSet.of(Talent.BROKER))==34,"Bounded prices");
        h.assertTrue(DistrictRpgEconomy.ration(EnumSet.of(Talent.LOCAL_MEAL))==4&&DistrictRpgEconomy.deliveryDeadline(EnumSet.of(Talent.DEADLINE))==30000,"Civil benefits");
        h.assertTrue(t.raise(l,a,Attribute.INTELLIGENCE)==Result.OK&&t.unlock(l,a,Talent.SIGNAL_READER)==Result.OK,"Unlock active skill");
        h.assertTrue(t.bind(l,a,0,"SCAN")&&t.bind(l,a,1,"SCAN")&&t.binding(a,0).isEmpty()&&t.binding(a,1).equals("SCAN"),"Move ability between slots");
        h.assertTrue(!t.bind(l,b,0,"SCAN")&&!t.bind(l,a,3,"SCAN")&&!t.bind(l,a,2,"DASH"),"Binding authority and range");
        h.assertTrue(t.begin(l,a,Talent.SIGNAL_READER,600)&&!t.begin(l,a,Talent.SIGNAL_READER,600),"Single activation per cooldown");
        t=DistrictTalents.load(t.save(new CompoundTag(),reg),reg);
        h.assertTrue(t.remaining(l,a,Talent.SIGNAL_READER)==600&&!t.ready(l,a,Talent.SIGNAL_READER)&&t.binding(a,1).equals("SCAN"),"Cooldown and binding survive reload");
        h.assertTrue(t.refund(l,a,Talent.SIGNAL_READER)==Result.OK&&t.unlock(l,a,Talent.SIGNAL_READER)==Result.OK&&!t.ready(l,a,Talent.SIGNAL_READER)&&t.binding(a,1).isEmpty(),"Refund cannot reset cooldown or retain binding");
        var trade=new WorkshopLedger();var inv=new net.minecraft.world.SimpleContainer(36);var actor=UUID.randomUUID();
        inv.setItem(0,new net.minecraft.world.item.ItemStack(WorkshopContent.REPAIR_KIT.get(),2));
        var perks=EnumSet.of(Talent.STREET_DEAL,Talent.BROKER,Talent.LOCAL_MEAL,Talent.MARKET_MASTER);
        int funds=trade.merchantBudget(),food=trade.foodBudget();
        h.assertTrue(trade.sell(actor,inv,36,WorkshopContent.REPAIR_KIT.get(),perks)==WorkshopLedger.Trade.SOLD&&trade.credits(actor)==34,"Actual premium transfer");
        h.assertTrue(trade.sell(actor,inv,36,WorkshopContent.REPAIR_KIT.get(),perks)==WorkshopLedger.Trade.SOLD&&trade.credits(actor)==68,"Actual funds");
        h.assertTrue(trade.buyMaterial(actor,inv,36,WorkshopContent.REPAIR_KIT.get(),perks)==WorkshopLedger.Trade.BOUGHT&&trade.credits(actor)==21,"Actual discount transfer");
        h.assertTrue(trade.merchantBudget()+trade.credits(actor)==funds,"Trade preserves credits");
        h.assertTrue(trade.buyRation(actor,inv,36,perks)==WorkshopLedger.Trade.BOUGHT&&trade.credits(actor)==17&&trade.foodBudget()==food+4,"Actual ration discount");
        LogUtils.getLogger().info("CV_GT_PASS district_talents");h.succeed();
    }
}
