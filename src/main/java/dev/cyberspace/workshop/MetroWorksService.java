package dev.cyberspace.workshop;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Physical construction session; no progress while absent, disconnected or out of shift. */
final class MetroWorksService {
    private record Work(UUID owner,int expected,long last,int elapsed){}
    private static final Map<ServerLevel,Work> work=new IdentityHashMap<>();
    static int start(ServerPlayer p,WorkshopLedger l){
        var level=p.serverLevel();var c=l.metroCollective;
        if(c.open()||!MetroLife.at(p,MetroPassage.workstation(c.installed()))||!c.installable(l,p.getUUID(),p.getInventory(),36))return msg(p,"Desciende al banco del tramo activo con un kit limpio, rango 2 y cupo disponible.",false);
        if(work.containsKey(level))return msg(p,"Otro mecánico está trabajando en este tramo.",false);
        work.put(level,new Work(p.getUUID(),c.installed(),level.getGameTime(),0));return msg(p,"Montaje de refuerzo iniciado. Permanece junto al banco.",true);
    }
    static void tick(ServerLevel level,WorkshopLedger l){
        var w=work.get(level);if(w==null)return;var c=l.metroCollective;var p=level.getServer().getPlayerList().getPlayer(w.owner);long now=level.getGameTime();
        if(p==null||p.serverLevel()!=level||now-w.last>1||c.installed()!=w.expected||!MetroLife.at(p,MetroPassage.workstation(c.installed()))||!c.installable(l,w.owner,p.getInventory(),36)){
            work.remove(level);if(p!=null)msg(p,"Montaje interrumpido. Material y presupuesto siguen en obra; no se consumió tu kit.",false);return;
        }
        if(now<=w.last)return;
        int elapsed=w.elapsed+1;
        if(elapsed>=MetroCollective.WORK_TICKS){
            work.remove(level);boolean ok=c.install(l,w.owner,p.getInventory(),36);
            if(ok)MetroPassage.reconcile(level,c.installed());
            msg(p,ok?"Módulo certificado. "+c.detail(l):"Montaje no liquidado; comprueba tus recursos.",ok);
        }else{
            work.put(level,new Work(w.owner,w.expected,now,elapsed));
            if(elapsed%20==0)p.displayClientMessage(Component.literal("Obra oriental · montaje "+elapsed*100/MetroCollective.WORK_TICKS+"%"),true);
        }
    }
    static void clear(){work.clear();}
    private static int msg(ServerPlayer p,String text,boolean ok){p.sendSystemMessage(Component.literal(text));return ok?1:0;}
}
