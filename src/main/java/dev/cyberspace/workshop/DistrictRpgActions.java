package dev.cyberspace.workshop;

import java.util.EnumSet;
import java.util.Locale;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;
import static dev.cyberspace.workshop.DistrictTalents.Talent;

/** Resource- and hardware-backed activated skills; validation, resource use and cooldown are server-owned. */
final class DistrictRpgActions {
    enum Ability {
        RATION(Talent.FIELD_RATION,"Ración de emergencia"), BASTION(Talent.BULWARK,"Bastión"),
        DASH(Talent.DASH,"Impulso"), PATCH(Talent.TOOL_PATCH,"Reparación improvisada"), KIT(Talent.KIT_FABRICATION,"Fabricar kit"),
        SCAN(Talent.SIGNAL_READER,"Sondeo neural"), REBOOT(Talent.REBOOT,"Reinicio de firmware"), BREACH(Talent.DATA_BREACH,"Extraer firmware"), LOAD(Talent.BUFFER_DUMP,"Cargar memoria");
        final Talent required;final String label;Ability(Talent required,String label){this.required=required;this.label=label;}
    }
    private static final WeakHashMap<ServerPlayer,Boolean> airborne=new WeakHashMap<>();
    static void tick(ServerPlayer p){if(p.onGround()||!DistrictTalentRuntime.eligible(p))airborne.remove(p);}
    static int rationHealing(EnumSet<Talent> perks,boolean critical){return (perks.contains(Talent.FIELD_MEDIC)?4:2)+(critical&&perks.contains(Talent.EMERGENCY_PROTOCOL)?2:0);}
    static int dashCooldown(EnumSet<Talent> perks,boolean cargo){return cargo&&perks.contains(Talent.EXPRESS)?40:80;}
    static String requirement(ServerPlayer p,WorkshopLedger l,DistrictTalents t,Ability ability,EnumSet<Talent> perks){
        var uuid=p.getUUID();var profile=dev.cyberspace.cyberware.CyberwareRuntime.profile(p);
        boolean deck=RpgNeuralInterface.installed(profile);
        return switch(ability){
            case SCAN->!deck?"Falta cyberdeck":t.ram(l,uuid)<RpgNeuralInterface.scanCost(perks)?"Falta RAM":"";
            case REBOOT->!deck?"Falta cyberdeck":t.ram(l,uuid)<RpgNeuralInterface.rebootCost(perks)?"Falta RAM":profile.readyAt()-p.serverLevel().getGameTime()<40?"Sin recarga vigente":perks.contains(Talent.OVERCLOCK)&&p.getHealth()<=4?"Salud insuficiente":"";
            case BREACH->!deck?"Falta cyberdeck":t.ram(l,uuid)<2?"Falta RAM":"";
            case LOAD->!deck?"Falta cyberdeck":InventoryOps.count(p.getInventory(),36,WorkshopContent.FIRMWARE.get())<1?"Falta firmware":t.ram(l,uuid)>=t.ramMax(l,uuid)?"RAM completa":"";
            case PATCH->InventoryOps.count(p.getInventory(),36,WorkshopContent.SCRAP.get())<RpgFieldEngineering.repairCost(perks)?"Falta chatarra":"";
            case KIT->InventoryOps.count(p.getInventory(),36,WorkshopContent.SCRAP.get())<3||InventoryOps.count(p.getInventory(),36,WorkshopContent.ELECTRONICS.get())<1?"Faltan materiales":"";
            case RATION->InventoryOps.count(p.getInventory(),36,WorkshopContent.RATION.get())<1?"Falta ración":p.getHealth()>=p.getMaxHealth()?"Salud completa":"";
            case BASTION->!profile.has(dev.cyberspace.cyberware.Cyberware.Ability.BRACE)?"Falta implante":profile.readyAt()>p.serverLevel().getGameTime()?"Recarga de implante":"";
            case DASH->p.getFoodData().getFoodLevel()<=6?"Sin energía":"";
        };
    }
    static boolean cast(ServerPlayer p,String id){
        if(!DistrictTalentRuntime.eligible(p))return false;
        Ability ability;try{ability=Ability.valueOf(id.toUpperCase(Locale.ROOT));}catch(RuntimeException e){return false;}
        var l=WorkshopLedger.get(p.serverLevel());var t=DistrictTalents.get(p.serverLevel());var uuid=p.getUUID();var perks=t.active(l,uuid);
        if(!t.ready(l,uuid,ability.required))return fail(p,"Ventaja no aprendida o en recarga.");
        String requirement=requirement(p,l,t,ability,perks);if(!requirement.isEmpty())return fail(p,requirement);
        int cd=switch(ability){
            case RATION->perks.contains(Talent.SURVIVOR)?400:600;
            case BASTION->800;case DASH->dashCooldown(perks,DistrictTalentRuntime.carrying(l,uuid));
            case PATCH->400;case KIT->100;case SCAN->100;case REBOOT->600;case BREACH->200;case LOAD->100;
        };
        boolean success=switch(ability){
            case RATION->ration(p,perks);
            case BASTION->dev.cyberspace.cyberware.CyberwareRuntime.activateInstalledAbility(p,dev.cyberspace.cyberware.Cyberware.Ability.BRACE);
            case DASH->dash(p,perks);
            case PATCH->RpgFieldEngineering.repair(p,perks);
            case KIT->RpgFieldEngineering.craft(p,l,perks);
            case SCAN->RpgNeuralInterface.scan(p,l,t,perks);
            case REBOOT->RpgNeuralInterface.reboot(p,l,t,perks);
            case BREACH->RpgBreach.start(p,l,t,perks);
            case LOAD->RpgNeuralInterface.load(p,l,t);
        };
        if(!success)return fail(p,"Condiciones de la habilidad no satisfechas.");
        if(ability==Ability.DASH)p.causeFoodExhaustion(3);
        if(!t.begin(l,uuid,ability.required,cd))throw new IllegalStateException("RPG activation changed during server tick");
        p.displayClientMessage(Component.literal(ability.label+" · recarga "+cd/20+" s"),true);return true;
    }
    private static boolean ration(ServerPlayer p,EnumSet<Talent> perks){
        if(p.getHealth()>=p.getMaxHealth())return false;
        var inv=p.getInventory();
        for(int i=0;i<DistrictInventory.capacity(inv);i++)if(inv.getItem(i).is(WorkshopContent.RATION.get())){
            inv.getItem(i).shrink(1);inv.setChanged();
            p.heal(rationHealing(perks,p.getHealth()<p.getMaxHealth()*.3));
            if(perks.contains(Talent.SURVIVOR))p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,300,0,false,true));
            return true;
        }return false;
    }
    private static boolean dash(ServerPlayer p,EnumSet<Talent> perks){
        if(p.isPassenger()||p.isInWater()||p.isInLava()||p.getFoodData().getFoodLevel()<=6)return false;
        boolean ground=p.onGround();
        if(!ground&&(!perks.contains(Talent.AIR_DASH)||airborne.containsKey(p)||!dev.cyberspace.cyberware.CyberwareRuntime.profile(p).has(dev.cyberspace.cyberware.Cyberware.Ability.KICKSTART)))return false;
        var look=p.getLookAngle();var flat=new Vec3(look.x,0,look.z);
        if(flat.lengthSqr()<.01)return false;
        var impulse=flat.normalize().scale(1.0);p.setDeltaMovement(impulse.x,p.getDeltaMovement().y,impulse.z);p.hurtMarked=true;
        if(!ground)airborne.put(p,true);return true;
    }
    private static boolean fail(ServerPlayer p,String s){p.displayClientMessage(Component.literal(s),true);return false;}
}
