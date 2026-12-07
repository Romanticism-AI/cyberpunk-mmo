package dev.cyberspace.workshop;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Recovery of a finite structural frame requires continuous work and one fully funded material lot. */
final class MetroSalvageWork {
    static final int TICKS=600,WEAR=12;
    private record Work(ServerLevel level,int frame,long last,int elapsed){}
    private static final Map<UUID,Work> jobs=new HashMap<>();
    private static boolean eligible(ServerPlayer p,WorkshopLedger l,int frame,boolean inputs){
        var tool=p.getMainHandItem();
        return frame>=0&&frame<MetroCollective.PACKAGES&&MetroLife.at(p,MetroCapital.marker(frame))&&MetroCapital.intact(p.serverLevel(),frame)
            &&RecoveryTiers.Tool.of(tool)==RecoveryTiers.Tool.CUTTER&&tool.getDamageValue()+WEAR<tool.getMaxDamage()
            &&ResourceAccess.recover(DistrictTalents.level(l,p.getUUID()),2)&&!l.metroCollective.frameUsed(frame)&&l.workHours()
            &&(!inputs||l.metroCollective.depositable(l,p.getUUID(),p.getInventory(),36,frame));
    }
    static int start(ServerPlayer p,WorkshopLedger l,int frame){
        if(!eligible(p,l,frame,true)||jobs.containsKey(p.getUUID())||jobs.values().stream().anyMatch(w->w.level==p.serverLevel()&&w.frame==frame))return msg(p,"Bastidor no disponible. Requiere martillo T2, N6/R2, materiales completos, capital y cupo.",false);
        jobs.put(p.getUUID(),new Work(p.serverLevel(),frame,p.serverLevel().getGameTime(),0));return msg(p,"Desmontaje autorizado. Mantén herramienta, posición y materiales durante 30 segundos.",true);
    }
    static void tick(ServerLevel level,WorkshopLedger l){
        var it=jobs.entrySet().iterator();
        while(it.hasNext()){
            var entry=it.next();var w=entry.getValue();if(w.level!=level)continue;
            var p=level.getServer().getPlayerList().getPlayer(entry.getKey());long now=level.getGameTime();
            if(p==null||p.serverLevel()!=level||now-w.last>1||!eligible(p,l,w.frame,w.elapsed%20==0)){it.remove();if(p!=null)msg(p,"Desmontaje interrumpido sin consumo.",false);continue;}
            if(now<=w.last)continue;
            int elapsed=w.elapsed+1;
            if(elapsed>=TICKS){
                it.remove();boolean ok=l.metroCollective.deposit(l,p.getUUID(),p.getInventory(),36,w.frame);
                if(ok){var tool=p.getMainHandItem();tool.setDamageValue(tool.getDamageValue()+WEAR);MetroCapital.reconcile(level,l.metroCollective);}
                msg(p,ok?"Bastidor retirado de forma definitiva. Paquete disponible en el almacén local.":"No se certificó el lote.",ok);
            }else{
                entry.setValue(new Work(level,w.frame,now,elapsed));if(elapsed%20==0)p.displayClientMessage(Component.literal("Desmontaje · "+elapsed*100/TICKS+"%"),true);
            }
        }
    }
    static void clear(){jobs.clear();}
    private static int msg(ServerPlayer p,String text,boolean ok){p.sendSystemMessage(Component.literal(text));return ok?1:0;}
}
