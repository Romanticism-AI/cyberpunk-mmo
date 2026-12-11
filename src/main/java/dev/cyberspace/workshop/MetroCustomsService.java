package dev.cyberspace.workshop;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

final class MetroCustomsService {
    private record Work(UUID owner,long last,int elapsed){}
    private static final Map<ServerLevel,Work> work=new IdentityHashMap<>();
    static int execute(ServerPlayer p,String action){
        var level=p.serverLevel();var l=WorkshopLedger.get(level);var id=p.getUUID();var m=l.metroCustoms;
        if(!l.metroEnabled()||!DistrictTalentRuntime.eligible(p))return msg(p,"Red cerrada.",false);
        if(action==null||action.isBlank()||action.equals("status"))return msg(p,m.status(l)+l.metroCustody.status(MetroCrime.Site.PUERTO,l.activeTicks())+" · /district metro customs install|audit|pickup|return|raid",true);
        if(action.equals("install")){
            if(work.containsKey(level)||!MetroLife.staffed(p,MetroCustoms.DESK)||!l.customsInstallable(id,p.getInventory(),36))return msg(p,"Faltan turno, rango, kits, caja o cupo.",false);
            work.put(level,new Work(id,level.getGameTime(),0));return msg(p,"Montaje iniciado; permanece con Belen 25 segundos.",true);
        }
        if(action.equals("pickup"))return MetroImportService.execute(p,"puerto");
        if(action.equals("return"))return MetroImportService.execute(p,"return");
        if("raid".equals(action)&&(l.affinity.member(id)==FactionAffinity.Faction.MILITECH||l.metroCustody.active(MetroCrime.Site.PUERTO,true,l.activeTicks())))return msg(p,"Aduana bajo custodia reforzada o tu propia afiliación Militech. El tránsito y el comercio legal siguen abiertos.",false);
        boolean ok=switch(action){
            case "audit"->MetroLife.staffed(p,MetroCustoms.STORE)&&l.auditCustoms(id);
            case "raid"->MetroLife.at(p,MetroCustoms.STORE)&&l.raidCustoms(id,p.getInventory(),36,!level.getEntitiesOfClass(MilitechGuard.class,p.getBoundingBox().inflate(12),g->g.isAlive()&&g.distanceToSqr(p)<=144&&g.hasLineOfSight(p)).isEmpty());
            default->false;
        };
        return msg(p,ok?m.status(l):"Operación rechazada: comprueba puesto, turno, oficio, reputación, cupo y mercancía real.",ok);
    }
    static void interact(ServerPlayer p,boolean desk,boolean confirm){
        var l=WorkshopLedger.get(p.serverLevel());var m=l.metroCustoms;var id=p.getUUID();
        if(!confirm){execute(p,"status");return;}
        if(desk){execute(p,!m.open()&&m.surveyed()?"install":"status");return;}
        if(l.phase()==3){msg(p,m.status(l)+" · El depósito está fuera de turno. Una sustracción deliberada requiere /district metro customs raid y tiene consecuencias.",true);return;}
        execute(p,l.specialist(id,WorkshopLedger.Profession.TRADER)?"audit":l.specialist(id,WorkshopLedger.Profession.LOGISTICS)?"pickup":"status");
    }
    static void tick(ServerLevel level,WorkshopLedger l){
        var w=work.get(level);if(w==null)return;var p=level.getServer().getPlayerList().getPlayer(w.owner);long now=level.getGameTime();
        if(p==null||p.serverLevel()!=level||now-w.last>1||!MetroLife.staffed(p,MetroCustoms.DESK)||!l.customsInstallable(w.owner,p.getInventory(),36)){pause(level);if(p!=null)msg(p,"Montaje interrumpido sin consumo.",false);return;}
        if(now<=w.last)return;int elapsed=w.elapsed+1;
        if(elapsed>=500){pause(level);boolean ok=l.installCustoms(w.owner,p.getInventory(),36);if(ok)MetroCustoms.reconcile(level,true);msg(p,ok?l.metroCustoms.status(l):"Montaje rechazado.",ok);}
        else{work.put(level,new Work(w.owner,now,elapsed));if(elapsed%20==0)p.displayClientMessage(Component.literal("Aduana · montaje "+elapsed*100/500+"%"),true);}
    }
    static void pause(ServerLevel level){work.remove(level);}
    private static int msg(ServerPlayer p,String s,boolean ok){p.sendSystemMessage(Component.literal(s));return ok?1:0;}
}
