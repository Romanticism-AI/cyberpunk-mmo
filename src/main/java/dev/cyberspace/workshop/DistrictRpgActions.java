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

/** Six real activated skills; validation, resource use and cooldown are server-owned. */
final class DistrictRpgActions {
    enum Ability {
        RATION(Talent.FIELD_RATION,"Ración de emergencia"), BASTION(Talent.BULWARK,"Bastión"),
        DASH(Talent.DASH,"Impulso"), PATCH(Talent.TOOL_PATCH,"Kit de campo"),
        SCAN(Talent.SIGNAL_READER,"Lector de señales"), REPORT(Talent.MARKET_FEED,"Informe de red");
        final Talent required;final String label;Ability(Talent required,String label){this.required=required;this.label=label;}
    }
    private static final WeakHashMap<ServerPlayer,Boolean> airborne=new WeakHashMap<>();
    static void tick(ServerPlayer p){if(p.onGround()||!DistrictTalentRuntime.eligible(p))airborne.remove(p);}
    static int rationHealing(EnumSet<Talent> perks,boolean critical){return (perks.contains(Talent.FIELD_MEDIC)?4:2)+(critical&&perks.contains(Talent.EMERGENCY_PROTOCOL)?2:0);}
    static int dashCooldown(EnumSet<Talent> perks,boolean cargo){return cargo&&perks.contains(Talent.EXPRESS)?40:80;}
    static boolean cast(ServerPlayer p,String id){
        if(!DistrictTalentRuntime.eligible(p))return false;
        Ability ability;try{ability=Ability.valueOf(id.toUpperCase(Locale.ROOT));}catch(RuntimeException e){return false;}
        var l=WorkshopLedger.get(p.serverLevel());var t=DistrictTalents.get(p.serverLevel());var uuid=p.getUUID();var perks=t.active(l,uuid);
        if(!t.ready(l,uuid,ability.required))return fail(p,"Ventaja no aprendida o en recarga.");
        int cd=switch(ability){
            case RATION->perks.contains(Talent.SURVIVOR)?400:600;
            case BASTION->800;case DASH->dashCooldown(perks,DistrictTalentRuntime.carrying(l,uuid));
            case PATCH->400;case SCAN->600;case REPORT->perks.contains(Talent.DISTRICT_ANALYST)?200:600;
        };
        boolean success=switch(ability){
            case RATION->ration(p,perks);
            case BASTION->p.getFoodData().getFoodLevel()>6&&p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,100,0,false,true));
            case DASH->dash(p,perks);
            case PATCH->dev.cyberspace.cyberware.CyberwareRuntime.fieldPatch(p);
            case SCAN->{RecoveryWork.scan(p,DistrictTalentRuntime.scanRange(p,12),perks.contains(Talent.DEEP_SCAN));yield true;}
            case REPORT->{report(p,l,perks);yield true;}
        };
        if(!success)return fail(p,"Condiciones de la habilidad no satisfechas.");
        if(ability==Ability.BASTION||ability==Ability.DASH)p.causeFoodExhaustion(3);
        if(!t.begin(l,uuid,ability.required,cd))throw new IllegalStateException("RPG activation changed during server tick");
        p.displayClientMessage(Component.literal(ability.label+" · recarga "+cd/20+" s"),true);return true;
    }
    private static boolean ration(ServerPlayer p,EnumSet<Talent> perks){
        if(p.getHealth()>=p.getMaxHealth())return false;
        var inv=p.getInventory();
        for(int i=0;i<36;i++)if(inv.getItem(i).is(WorkshopContent.RATION.get())){
            inv.getItem(i).shrink(1);inv.setChanged();
            p.heal(rationHealing(perks,p.getHealth()<p.getMaxHealth()*.3));
            if(perks.contains(Talent.SURVIVOR))p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,300,0,false,true));
            return true;
        }return false;
    }
    private static boolean dash(ServerPlayer p,EnumSet<Talent> perks){
        if(p.isPassenger()||p.isInWater()||p.isInLava()||p.getFoodData().getFoodLevel()<=6)return false;
        boolean ground=p.onGround();
        if(!ground&&(!perks.contains(Talent.AIR_DASH)||airborne.containsKey(p)))return false;
        var look=p.getLookAngle();var flat=new Vec3(look.x,0,look.z);
        if(flat.lengthSqr()<.01)return false;
        var impulse=flat.normalize().scale(1.0);p.setDeltaMovement(impulse.x,p.getDeltaMovement().y,impulse.z);p.hurtMarked=true;
        if(!ground)airborne.put(p,true);return true;
    }
    private static void report(ServerPlayer p,WorkshopLedger l,EnumSet<Talent> perks){
        msg(p,"RED · Mercado: "+Math.max(0,l.merchantScrap()-l.reservedMerchantScrap())+" CH libres / "+l.merchantElectronics()+" EL / "+l.merchantKits()+" kits · Comedor "+l.rations()+" raciones.");
        if(perks.contains(Talent.CONTRACT_FEED)){
            var personal=LinkPersonalData.get(p.serverLevel());var offers=DistrictInboxService.reachableNotices(l,personal,p.getUUID());
            for(var n:offers)if(LinkReplies.offer(n.channel()))msg(p,n.sender()+" · "+n.body());
            for(var o:LinkMissionGuide.objectives(l,p.getUUID()))msg(p,"ACTIVO · "+o.action()+" · "+o.target().toShortString());
            if(offers.stream().noneMatch(n->LinkReplies.offer(n.channel())))msg(p,"Sin ofertas accesibles registradas.");
        }
        if(perks.contains(Talent.SERVICE_FEED))for(var role:java.util.List.of(WorkerNpc.Role.MARA,WorkerNpc.Role.NELA,WorkerNpc.Role.IVO,WorkerNpc.Role.VERA))
            msg(p,role.name()+" · "+(WorkerCycle.serviceOpen(p.serverLevel(),l,role)?"Atendiendo":"Sin atención actual"));
        if(perks.contains(Talent.DISTRICT_ANALYST))msg(p,LinkDistrictBulletin.current(DistrictFactions.State.get(p.serverLevel()),l.activeTicks()).body());
    }
    private static void msg(ServerPlayer p,String s){p.sendSystemMessage(Component.literal(s));}
    private static boolean fail(ServerPlayer p,String s){p.displayClientMessage(Component.literal(s),true);return false;}
}
