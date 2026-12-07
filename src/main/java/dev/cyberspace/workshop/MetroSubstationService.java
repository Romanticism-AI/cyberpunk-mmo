package dev.cyberspace.workshop;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Physical terminals with continuous installation, staffed intake and checked freight. */
final class MetroSubstationService {
    private record Work(UUID owner,long last,int elapsed){}
    private static final Map<ServerLevel,Work> work=new IdentityHashMap<>();
    static int execute(ServerPlayer p,String action){
        var level=p.serverLevel();var l=WorkshopLedger.get(level);var id=p.getUUID();var m=l.metroSubstation;
        if(!l.metroEnabled()||!DistrictTalentRuntime.eligible(p))return msg(p,"Red cerrada.",false);
        if(action==null||action.isBlank()||action.equals("status"))return msg(p,m.status()+" · /district metro substation inspect|parts|install|certify|pickup|weigh|deliver|return",true);
        if(action.equals("install")){
            if(work.containsKey(level)||!MetroLife.staffed(p,MetroSubstation.DESK)||!l.substationInstallable(id,p.getInventory(),36))return msg(p,"Faltan turno, rango, kits, caja o cupo.",false);
            work.put(level,new Work(id,level.getGameTime(),0));return msg(p,"Montaje iniciado; permanece con Mael 25 segundos.",true);
        }
        boolean ok=switch(action){
            case "inspect"->MetroLife.staffed(p,MetroSubstation.DESK)&&l.inspectSubstation(id);
            case "parts"->MetroLife.staffed(p,MetroSubstation.DESK)&&l.supplySubstation(id,p.getInventory(),36);
            case "certify"->m.open()&&MetroLife.staffed(p,MetroSubstation.BENCH)&&l.certifySubstationLot(id,p.getInventory(),36);
            case "pickup"->m.open()&&MetroLife.staffed(p,MetroSubstation.BENCH)&&l.pickupSubstation(id);
            case "weigh"->MetroLife.at(p,MetroSubstation.SCALE)&&l.inspectSubstationFreight(id);
            case "deliver"->MetroLife.at(p,MetroFreight.DEST)&&l.deliverSubstation(id);
            case "return"->MetroLife.staffed(p,MetroSubstation.BENCH)&&l.returnSubstation(id);
            default->false;
        };
        return msg(p,ok?m.status():"Operación rechazada: comprueba puesto, oficio, turno, existencias, fondos y custodia.",ok);
    }
    static void interact(ServerPlayer p,boolean desk,boolean confirm){
        var l=WorkshopLedger.get(p.serverLevel());var m=l.metroSubstation;var focus=l.welcome.focus(p.getUUID());
        if(!confirm){execute(p,"status");return;}
        execute(p,desk?(!m.surveyed()?"inspect":!m.supplied()?"parts":!m.open()?"install":"status"):focus==WorkshopLedger.Profession.TRADER?"certify":focus==WorkshopLedger.Profession.LOGISTICS?"pickup":"status");
    }
    static void tick(ServerLevel level,WorkshopLedger l){
        var w=work.get(level);if(w==null)return;var p=level.getServer().getPlayerList().getPlayer(w.owner);long now=level.getGameTime();
        if(p==null||p.serverLevel()!=level||now-w.last>1||!MetroLife.staffed(p,MetroSubstation.DESK)||!l.substationInstallable(w.owner,p.getInventory(),36)){pause(level);if(p!=null)msg(p,"Montaje interrumpido sin consumo.",false);return;}
        if(now<=w.last)return;int elapsed=w.elapsed+1;
        if(elapsed>=500){pause(level);boolean ok=l.installSubstation(w.owner,p.getInventory(),36);if(ok)MetroSubstation.reconcile(level,true);msg(p,ok?l.metroSubstation.status():"Montaje rechazado.",ok);}
        else{work.put(level,new Work(w.owner,now,elapsed));if(elapsed%20==0)p.displayClientMessage(Component.literal("Subestación · montaje "+elapsed*100/500+"%"),true);}
    }
    static void pause(ServerLevel level){work.remove(level);}
    private static int msg(ServerPlayer p,String s,boolean ok){p.sendSystemMessage(Component.literal(s));return ok?1:0;}
}
