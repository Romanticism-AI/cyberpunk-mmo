package dev.cyberspace.workshop;

import java.util.EnumSet;
import dev.cyberspace.cyberware.Cyberware;
import dev.cyberspace.cyberware.CyberwareRuntime;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import static dev.cyberspace.workshop.DistrictTalents.Talent;

/** Programs run on real implanted hardware. No authority over NPC combat or private accounts. */
final class RpgNeuralInterface {
    private RpgNeuralInterface(){}
    static boolean installed(Cyberware.Profile p){return "os_deck".equals(p.installed().get(Cyberware.Slot.OS));}
    static int scanCost(EnumSet<Talent> perks){return perks.contains(Talent.PACKET_FILTER)?1:2;}
    static int rebootCost(EnumSet<Talent> perks){return perks.contains(Talent.FIRMWARE_CACHE)?2:3;}
    static long rebootRemaining(long remaining,boolean overclock){return Math.max(1,(long)Math.ceil(remaining*(overclock?.6:.75)));}
    static boolean scan(ServerPlayer p,WorkshopLedger l,DistrictTalents t,EnumSet<Talent> perks){
        var profile=CyberwareRuntime.profile(p);
        if(!installed(profile)||!t.spendRam(l,p.getUUID(),scanCost(perks)))return false;
        RecoveryWork.scan(p,DistrictTalentRuntime.scanRange(p,12),perks.contains(Talent.DEEP_SCAN)&&profile.has(Cyberware.Ability.SALVAGE_SCAN));
        p.sendSystemMessage(Component.literal("Cyberdeck · RAM "+t.ram(l,p.getUUID())+"/"+t.ramMax(l,p.getUUID())));return true;
    }
    static boolean load(ServerPlayer p,WorkshopLedger l,DistrictTalents t){
        var id=p.getUUID();if(!installed(CyberwareRuntime.profile(p))||InventoryOps.count(p.getInventory(),36,WorkshopContent.FIRMWARE.get())<1)return false;
        if(!t.restoreRam(l,id,3))return false;
        InventoryOps.take(p.getInventory(),36,WorkshopContent.FIRMWARE.get(),1);p.getInventory().setChanged();return true;
    }
    static boolean reboot(ServerPlayer p,WorkshopLedger l,DistrictTalents t,EnumSet<Talent> perks){
        var profile=CyberwareRuntime.profile(p);long now=p.serverLevel().getGameTime();
        long remaining=profile.readyAt()-now;boolean overclock=perks.contains(Talent.OVERCLOCK);
        if(!installed(profile)||remaining<40||overclock&&p.getHealth()<=4)return false;
        if(!t.spendRam(l,p.getUUID(),rebootCost(perks)))return false;
        if(overclock)p.setHealth(p.getHealth()-2);
        var next=new Cyberware.Profile(profile.installed(),now+rebootRemaining(remaining,overclock),Math.incrementExact(profile.revision()));
        ClinicService.put(p.serverLevel(),p.getUUID(),next);CyberwareRuntime.refresh(p);
        p.sendSystemMessage(Component.literal("Firmware reiniciado · RAM "+t.ram(l,p.getUUID())+"/"+t.ramMax(l,p.getUUID())));return true;
    }
}
