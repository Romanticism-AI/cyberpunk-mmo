package dev.cyberspace.workshop;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.EnumSet;
import dev.cyberspace.cyberware.CyberwareRuntime;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import static dev.cyberspace.workshop.DistrictTalents.Talent;

/** Physical extraction of controller firmware in place of the node's normal electronics output. */
final class RpgBreach {
    private record Session(ServerLevel level,BlockPos pos,long expires,RpgCircuit puzzle){}
    private static final Map<UUID,Session> sessions=new HashMap<>();
    static boolean start(ServerPlayer p,WorkshopLedger l,DistrictTalents t,EnumSet<Talent> perks){
        if(!perks.contains(Talent.DATA_BREACH)||!RpgNeuralInterface.installed(CyberwareRuntime.profile(p))||sessions.containsKey(p.getUUID()))return false;
        if(!(p.pick(4.5,0,false) instanceof BlockHitResult hit)||hit.getType()!=HitResult.Type.BLOCK)return false;
        var pos=hit.getBlockPos();var level=p.serverLevel();var id=p.getUUID();
        if(DangerZones.deposit(pos)!=null||SewerZone.wasteNode(level,pos)||!RecoveryWork.professionalNode(level,pos)||!RecoveryWork.visible(p,pos,4.5)||!level.getBlockState(pos).is(WorkshopContent.ELECTRONICS_NODE.get())||level.getBlockState(pos).getValue(RecoveryNodeBlock.DEPLETED)||t.ram(l,id)<2)return false;
        if(!RecoveryWork.reserveBreach(id,level,pos))return false;
        if(!t.spendRam(l,id,2)){RecoveryWork.releaseBreach(id,level,pos);return false;}
        long expires=level.getGameTime()+(perks.contains(Talent.CIRCUIT_MASTERY)?600:400);
        var session=new Session(level,pos.immutable(),expires,new RpgCircuit(level.random.nextLong()));sessions.put(id,session);send(p,session,"open");return true;
    }
    static boolean valid(ServerPlayer p,Session s){
        return DistrictTalentRuntime.eligible(p)&&p.serverLevel()==s.level()&&s.level().getGameTime()<s.expires()&&
            RecoveryWork.ownsBreach(p.getUUID(),s.level(),s.pos())&&RecoveryWork.visible(p,s.pos(),4.5)&&
            s.level().getBlockState(s.pos()).is(WorkshopContent.ELECTRONICS_NODE.get())&&!s.level().getBlockState(s.pos()).getValue(RecoveryNodeBlock.DEPLETED)&&
            DistrictTalentRuntime.active(p).contains(Talent.DATA_BREACH)&&RpgNeuralInterface.installed(CyberwareRuntime.profile(p));
    }
    static void pick(ServerPlayer p,int cell){
        var id=p.getUUID();var s=sessions.get(id);if(s==null)return;
        if(!valid(p,s)){finish(id,p,"Enlace interrumpido");return;}
        var result=s.puzzle().pick(cell);
        if(result==RpgCircuit.Result.INVALID){send(p,s,"Conexión no válida");return;}
        if(result==RpgCircuit.Result.WRONG){
            var l=WorkshopLedger.get(s.level());var t=DistrictTalents.get(s.level());
            if(!s.puzzle().mistake&&t.active(l,id).contains(Talent.CIRCUIT_MASTERY)&&t.spendRam(l,id,1)){
                s.puzzle().mistake=true;send(p,s,"Error corregido · 1 RAM");return;
            }
            finish(id,p,"Circuito fallido · RAM consumida");return;
        }
        if(result==RpgCircuit.Result.COMPLETE){
            sessions.remove(id);RecoveryWork.releaseBreach(id,s.level(),s.pos());
            var extracted=WorkshopContent.ELECTRONICS_NODE.get().extractFirmware(s.level(),s.pos(),p.getInventory(),36);
            if(extracted==RecoveryNodeBlock.Result.EXTRACTED){
                WorkshopLedger.get(s.level()).awardProfession(id,WorkshopLedger.Profession.RECOVERY,8);
                RpgNet.breach(p,new RpgNet.CircuitView(false,new int[0],new int[0],new int[0],0,0,"Firmware recuperado"));
                p.sendSystemMessage(Component.literal("Firmware recuperado. El nodo quedó agotado."));
            }else {RpgNet.breach(p,new RpgNet.CircuitView(false,new int[0],new int[0],new int[0],0,0,"Extracción rechazada: "+extracted));}
            return;
        }
        send(p,s,"Conexión estable");
    }
    static void cancel(ServerPlayer p){finish(p.getUUID(),p,"Enlace cancelado");}
    static void tick(MinecraftServer server){
        for(var id:new java.util.ArrayList<>(sessions.keySet())){
            var p=server.getPlayerList().getPlayer(id);var s=sessions.get(id);
            if(s!=null&&(p==null||!valid(p,s)))finish(id,p,"Enlace interrumpido o vencido");
            else if(s!=null&&s.level().getGameTime()%20==0)send(p,s,"Enlace activo");
        }
    }
    private static void finish(UUID id,ServerPlayer p,String message){
        var s=sessions.remove(id);if(s==null)return;RecoveryWork.releaseBreach(id,s.level(),s.pos());
        if(p!=null)RpgNet.breach(p,new RpgNet.CircuitView(false,new int[0],new int[0],new int[0],0,0,message));
    }
    private static void send(ServerPlayer p,Session s,String message){
        var q=s.puzzle();RpgNet.breach(p,new RpgNet.CircuitView(true,q.cells.clone(),q.target.clone(),q.chosen.clone(),q.progress,Math.max(0,(s.expires()-s.level().getGameTime()+19)/20),message));
    }
    static void clear(){sessions.clear();}
}
