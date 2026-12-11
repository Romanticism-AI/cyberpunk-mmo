package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

final class MetroPulseService {
    static boolean action(String id){return id!=null&&switch(id){case "pg_info","pg_clue","pg_decoder","pg_join","pg_cancel","pg_cyan","pg_magenta","pg_amber"->true;default->false;};}
    static boolean accessible(ServerPlayer p,String desk){
        var side=MetroPulseGame.Side.parse(desk);var l=WorkshopLedger.get(p.serverLevel());
        return side!=null&&MetroSocialRun.hours(l.activeTicks())&&MetroSocialService.pedestrian(p,l)&&MetroLife.at(p,side.terminal);
    }
    static List<FixerNet.Row> rows(WorkshopLedger l,UUID id,MetroPulseGame.Side side,boolean near){
        var g=l.metroPulseGame;var rows=new ArrayList<FixerNet.Row>();
        rows.add(FixerDesk.row("pg_info","info","Sincronía · consola "+(side==MetroPulseGame.Side.WEST?"oeste":"este"),g.status(id,l.activeTicks())+" Seis rondas alternas, tres errores terminan la sesión. Desde la tercera ronda, traduce la señal con el decodificador.","Consultar",false));
        if(g.participating(id)){
            var clue=g.clue(id);
            if(clue!=null&&g.side(id)==side)rows.add(FixerDesk.row("pg_clue","clue","TU SEÑAL: "+clue.label,"Comunica esta señal por chat o voz a tu pareja. No pulses por ella.","Transmitir",false));
            if(g.receiver(id)&&g.side(id)==side){rows.add(FixerDesk.row("pg_decoder","decoder:"+g.quote(),"Decodificador de fase",g.mapping(id),"Consultar",false));for(var symbol:MetroPulseGame.Signal.values())rows.add(FixerDesk.row("pg_"+symbol.name().toLowerCase(java.util.Locale.ROOT),g.quote(),symbol.label,"Reproduce el resultado de traducir la señal que te comunica tu pareja.","Reproducir",near));}
            rows.add(FixerDesk.row("pg_cancel","cancel","Abandonar mesa","Finaliza el juego para ambos sin coste.","Salir",true));
        }else rows.add(FixerDesk.row("pg_join","join:"+side.name()+":"+l.activeTicks()/WorkshopLedger.DAY,"Ocupar consola","Esperad en consolas distintas. Se alternan emisor y receptor. Sin apuestas ni recompensa económica.","Participar",near&&!l.metroSocialRun.active(id)&&!l.metroSocialRun.waiting(id)&&g.canJoin(id,side,l.activeTicks())));
        return List.copyOf(rows);
    }
    static List<FixerNet.Row> rows(ServerPlayer p,String desk){var side=MetroPulseGame.Side.parse(desk);return rows(WorkshopLedger.get(p.serverLevel()),p.getUUID(),side,MetroSocialRun.near(p.position(),side.terminal.south()));}
    private static Map<UUID,Vec3> positions(ServerLevel level,WorkshopLedger l,UUID extra){
        var ids=new HashSet<>(l.metroPulseGame.participants());if(extra!=null)ids.add(extra);
        var result=new HashMap<UUID,Vec3>();for(var id:ids){var p=level.getServer().getPlayerList().getPlayer(id);if(p!=null&&p.serverLevel()==level&&MetroSocialService.pedestrian(p,l))result.put(id,p.position());}return result;
    }
    private static void notify(ServerLevel level,Set<UUID> ids,String detail){for(var id:ids){var p=level.getServer().getPlayerList().getPlayer(id);if(p!=null)p.sendSystemMessage(Component.literal(detail));}}
    static void execute(ServerPlayer p,String action,String desk){
        if(!accessible(p,desk))return;
        var side=MetroPulseGame.Side.parse(desk);var l=WorkshopLedger.get(p.serverLevel());var g=l.metroPulseGame;var id=p.getUUID();var level=p.serverLevel();
        if("pg_cancel".equals(action)){notify(level,g.cancel(id),"Sincronía · mesa abandonada.");return;}
        if("pg_join".equals(action)){
            if(l.metroSocialRun.active(id)||l.metroSocialRun.waiting(id)||!g.join(id,side,l.activeTicks(),positions(level,l,id))){notify(level,Set.of(id),"Sincronía · consola no disponible.");return;}
            notify(level,g.participants(),g.active()?"Sincronía · pareja confirmada. Consultad vuestra consola.":"Sincronía · espera a otra persona en la consola opuesta.");return;
        }
        var symbol=switch(action){case "pg_cyan"->MetroPulseGame.Signal.CYAN;case "pg_magenta"->MetroPulseGame.Signal.MAGENTA;case "pg_amber"->MetroPulseGame.Signal.AMBER;default->null;};
        if(symbol==null)return;
        var ids=g.participants();var result=g.submit(id,side,symbol,g.quote(),l.activeTicks(),positions(level,l,null));
        switch(result){
            case CORRECT->notify(level,ids,"Sincronía · señal correcta. Intercambiad los papeles.");
            case WRONG->notify(level,ids,"Sincronía · señal incorrecta. Conserváis la ronda.");
            case FAILED->notify(level,ids,"Sincronía · tres errores; sesión finalizada.");
            case COMPLETE->{l.setDirty();notify(level,ids,"Sincronía · seis rondas completadas. Sin créditos ni XP.");}
            default->notify(level,Set.of(id),"Sincronía · comprueba tu turno y posición.");
        }
    }
    static void tick(ServerLevel level,WorkshopLedger l){
        if(!l.metroEnabled())return;var g=l.metroPulseGame;
        if(g.beginDay(l.activeTicks()/WorkshopLedger.DAY))l.setDirty();
        if(g.hasSessions())notify(level,g.sample(l.activeTicks(),positions(level,l,null)),"Sincronía · sesión interrumpida por tiempo o ausencia.");
    }
    static void pause(ServerLevel level,WorkshopLedger l){if(l.metroPulseGame.hasSessions())notify(level,l.metroPulseGame.pause(),"Sincronía · sesión interrumpida.");}
}
