package dev.cyberspace.workshop;

import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

final class MetroSocialService {
    static final String DESK="SOCIAL_RUN";
    static boolean action(String id){return "sr_info".equals(id)||"sr_rules".equals(id)||"sr_join".equals(id)||"sr_cancel".equals(id);}
    static boolean pedestrian(ServerPlayer p,WorkshopLedger l){
        return p!=null&&DistrictTalentRuntime.eligible(p)&&p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&l.welcomeEnabled(p.getUUID())&&
            !p.isPassenger()&&!p.getAbilities().flying&&!p.isFallFlying()&&!MetroDistrict.outside(p.position());
    }
    static boolean accessible(ServerPlayer p){
        var l=WorkshopLedger.get(p.serverLevel());return pedestrian(p,l)&&MetroLife.socialStaffed(p);
    }
    static List<FixerNet.Row> rows(WorkshopLedger l,UUID id,boolean near){
        var m=l.metroSocialRun;var rows=new ArrayList<FixerNet.Row>();
        rows.add(FixerDesk.row("sr_info","info","Frecuencia Cero · circuito cooperativo",m.status(l.activeTicks()),"Consultar",false));
        rows.add(FixerDesk.row("sr_rules","rules","Dos jugadores · dos caminos","Oeste: Bajo Puente y Calderas. Este: Patios de Turno. Ambos deben encontrarse en el Pasaje del Humo y volver juntos al local. Máximo cinco minutos activos; a pie. No es un encargo laboral.","Consultar",false));
        if(m.active(id)||m.waiting(id))rows.add(FixerDesk.row("sr_cancel","cancel","Abandonar circuito","Cancela tu inscripción o el circuito de ambos. Sin pérdida de créditos.","Salir",true));
        else rows.add(FixerDesk.row("sr_join","join:"+l.activeTicks()/WorkshopLedger.DAY,"Buscar pareja de recorrido","Acepta voluntariamente una pareja presente. Espera junto al mostrador; la salida se confirma cuando se inscribe otra persona.","Inscribirme",near&&!l.metroPulseGame.participating(id)&&m.canJoin(id,l.activeTicks())));
        return List.copyOf(rows);
    }
    static List<FixerNet.Row> rows(ServerPlayer p){return rows(WorkshopLedger.get(p.serverLevel()),p.getUUID(),MetroSocialRun.near(p.position(),MetroSocialRun.START));}
    private static Map<UUID,Vec3> positions(ServerLevel level,WorkshopLedger l,UUID extra){
        var ids=l.metroSocialRun.participants();if(extra!=null)ids.add(extra);
        var result=new HashMap<UUID,Vec3>();
        for(var id:ids){var p=level.getServer().getPlayerList().getPlayer(id);if(p!=null&&p.serverLevel()==level&&pedestrian(p,l))result.put(id,p.position());}
        return result;
    }
    private static void messages(ServerLevel level,List<MetroSocialRun.Message> events){
        for(var e:events){var p=level.getServer().getPlayerList().getPlayer(e.player());if(p!=null)p.sendSystemMessage(Component.literal(e.text()));}
    }
    static void execute(ServerPlayer p,String id){
        if(!accessible(p))return;
        var l=WorkshopLedger.get(p.serverLevel());var m=l.metroSocialRun;
        if("sr_cancel".equals(id)){messages(p.serverLevel(),m.cancel(p.getUUID(),"Frecuencia Cero · circuito abandonado voluntariamente."));return;}
        if(!"sr_join".equals(id))return;
        if(l.metroPulseGame.participating(p.getUUID())||!m.join(p.getUUID(),l.activeTicks(),positions(p.serverLevel(),l,p.getUUID()))){p.sendSystemMessage(Component.literal("Inscripción no disponible: comprueba horario y posición junto a la salida."));return;}
        var partner=m.partner(p.getUUID());
        if(partner==null){p.sendSystemMessage(Component.literal("Frecuencia Cero · espera una pareja junto a la salida durante un minuto activo."));return;}
        p.sendSystemMessage(Component.literal("Pareja confirmada · sigue la marca este en District Link."));
        var other=p.serverLevel().getServer().getPlayerList().getPlayer(partner);
        if(other!=null)other.sendSystemMessage(Component.literal("Pareja confirmada · sigue la marca oeste en District Link."));
    }
    static int command(ServerPlayer p,String action){
        var l=WorkshopLedger.get(p.serverLevel());if(!l.metroEnabled()||!l.welcomeEnabled(p.getUUID()))return 0;
        if("cancel".equals(action)){var events=l.metroSocialRun.cancel(p.getUUID(),"Frecuencia Cero · circuito abandonado voluntariamente.");messages(p.serverLevel(),events);return events.isEmpty()?0:1;}
        if("join".equals(action))return FixerNet.openSocial(p)?1:0;
        p.sendSystemMessage(Component.literal(l.metroSocialRun.status(l.activeTicks())+" /district metro social join|cancel"));return 1;
    }
    static void tick(ServerLevel level,WorkshopLedger l){
        if(!l.metroEnabled())return;var m=l.metroSocialRun;
        if(m.beginDay(l.activeTicks()/WorkshopLedger.DAY))l.setDirty();
        if(!m.hasSessions())return;
        int before=m.completed(),best=m.best();messages(level,m.sample(l.activeTicks(),positions(level,l,null)));
        if(before!=m.completed()||best!=m.best())l.setDirty();
    }
    static void pause(ServerLevel level,WorkshopLedger l){if(l.metroSocialRun.hasSessions())messages(level,l.metroSocialRun.pause());}
}
