package dev.cyberspace.workshop;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

final class MetroWalkwayService {
    private record Work(UUID owner,int section,long last,int elapsed){}
    private static final Map<ServerLevel,Work> work=new IdentityHashMap<>();
    static int execute(ServerPlayer p,String action){
        var level=p.serverLevel();var l=WorkshopLedger.get(level);var id=p.getUUID();var m=l.metroWalkway;
        if(!l.metroEnabled()||!DistrictTalentRuntime.eligible(p))return msg(p,"Red cerrada.",false);
        if(action==null||action.isBlank()||action.equals("status"))return msg(p,m.status(l)+" · /district metro walkway sign|repair",true);
        if(action.equals("sign")){
            boolean ok=MetroLife.staffed(p,MetroWalkway.PETITION)&&l.signWalkway(id);
            return msg(p,ok?m.status(l):"Sólo residentes de Los Bloques o Ventilación, con Tania en su turno. Una firma por cuenta.",ok);
        }
        if(!action.equals("repair")||m.open())return msg(p,"No hay reparación pendiente.",false);
        int section=m.completed();
        if(work.containsKey(level)||!MetroLife.staffed(p,MetroWalkway.station(section))||!l.walkwayRepairable(id,p.getInventory(),36,section))return msg(p,"Faltan firmas, tramo, turno, rango, kit, fondos de vivienda o cupo.",false);
        work.put(level,new Work(id,section,level.getGameTime(),0));return msg(p,"Tramo "+(section+1)+" · permanece 20 segundos junto al puesto.",true);
    }
    static void tick(ServerLevel level,WorkshopLedger l){
        var w=work.get(level);if(w==null)return;var p=level.getServer().getPlayerList().getPlayer(w.owner);long now=level.getGameTime();
        if(p==null||p.serverLevel()!=level||now-w.last>1||!MetroLife.staffed(p,MetroWalkway.station(w.section))||!l.walkwayRepairable(w.owner,p.getInventory(),36,w.section)){pause(level);if(p!=null)msg(p,"Reparación interrumpida sin consumo ni cobro.",false);return;}
        if(now<=w.last)return;int elapsed=w.elapsed+1;
        if(elapsed>=400){pause(level);boolean ok=l.repairWalkway(w.owner,p.getInventory(),36,w.section);if(ok)MetroWalkway.reconcile(level,l.metroWalkway.completed());msg(p,ok?l.metroWalkway.status(l):"Reparación rechazada.",ok);}
        else{work.put(level,new Work(w.owner,w.section,now,elapsed));if(elapsed%20==0)p.displayClientMessage(Component.literal("Pasaje · reparación "+elapsed*100/400+"%"),true);}
    }
    static void pause(ServerLevel level){work.remove(level);}
    private static int msg(ServerPlayer p,String s,boolean ok){p.sendSystemMessage(Component.literal(s));return ok?1:0;}
}
