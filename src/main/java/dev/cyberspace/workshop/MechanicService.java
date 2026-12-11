package dev.cyberspace.workshop;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Timed, physical fabrication. A disconnect, obstruction or leaving the station cancels only work progress. */
public final class MechanicService {
    private MechanicService(){}
    private record Work(UUID order,UUID player,long lastTick,int elapsed){}
    private static final Map<ServerLevel,Work> working=new IdentityHashMap<>();
    static final int PRIVATE_KIT_TICKS=200;
    record PrivateWork(UUID player,long started,long lastTick,int elapsed,int duration){
        boolean interrupted(long now,boolean present){return !present||now<lastTick||now-lastTick>1;}
        PrivateWork advance(long now){
            if(now==lastTick)return this;
            if(interrupted(now,true)||complete())throw new IllegalStateException("Invalid bench work advance");
            return new PrivateWork(player,started,now,elapsed+1,duration);
        }
        boolean complete(){return elapsed>=duration;}
    }
    private static final Map<ServerLevel,PrivateWork> privateWork=new IdentityHashMap<>();
    static PrivateWork privateWork(ServerLevel level){return privateWork.get(level);}
    static boolean busy(ServerLevel level){return working.containsKey(level)||privateWork.containsKey(level);}
    static int startPrivate(ServerPlayer p){
        var level=p.serverLevel();var l=WorkshopLedger.get(level);
        if(!accessible(p,l)||busy(level)||EquipmentCommission.busy(level)||l.privateKitPlan(p.getUUID(),p.getInventory(),36)==null)
            return msg(p,"Materiales, saldo o banco no disponibles.",false);
        int duration=Math.max(20,l.professionalTalents.mechanicTicks(p.getUUID(),DistrictTalentRuntime.fabricationTicks(p,PRIVATE_KIT_TICKS)));
        long now=level.getGameTime();privateWork.put(level,new PrivateWork(p.getUUID(),now,now,0,duration));
        return msg(p,"Montaje privado iniciado. Permanece junto a Taro; materiales y tasa se descuentan al terminar.",true);
    }
    static int cancelPrivate(ServerPlayer p){
        var active=privateWork.get(p.serverLevel());
        if(active==null||!active.player.equals(p.getUUID()))return msg(p,"No tienes montaje privado.",false);
        privateWork.remove(p.serverLevel());return msg(p,"Montaje privado cancelado. Sin coste.",true);
    }
    private static void tickPrivate(ServerLevel level,WorkshopLedger l){
        var job=privateWork.get(level);if(job==null)return;
        var p=level.getServer().getPlayerList().getPlayer(job.player);long now=level.getGameTime();
        boolean present=p!=null&&p.serverLevel()==level&&accessible(p,l)&&!EquipmentCommission.busy(level)&&!working.containsKey(level);
        if(job.interrupted(now,present)){
            privateWork.remove(level);if(p!=null)msg(p,"Montaje privado interrumpido. No se han consumido materiales ni créditos.",false);return;
        }
        var next=job.advance(now);if(next==job)return;
        if(next.complete()){
            privateWork.remove(level);
            boolean ok=l.makePrivateKit(p.getUUID(),p.getInventory(),36);
            msg(p,ok?"Kit propio fabricado · 8 cr de banco.":"Los insumos, saldo o requisitos cambiaron. Montaje cancelado sin coste.",ok);
        }else{
            privateWork.put(level,next);
            if(next.elapsed()%10==0)p.displayClientMessage(Component.literal("Montaje privado · "+next.elapsed()*100/next.duration()+"%"),true);
        }
    }
    static boolean accessible(ServerPlayer p,WorkshopLedger l){
        var level=p.serverLevel();var station=WorkerCycle.Layout.district().mechanic();
        if(level!=level.getServer().overworld()||!p.isAlive()||p.isCreative()||p.isSpectator()||!l.mapBound()||!l.workHours())return false;
        if(!level.hasChunkAt(station)||!level.getBlockState(station.south()).is(Blocks.SMITHING_TABLE))return false;
        var taro=WorkerCycle.unique(WorkerCycle.inhabitants(level,l)).get(WorkerNpc.Role.TARO);
        return WorkerCycle.at(taro,station)&&!taro.panicked(l.activeTicks())&&p.distanceToSqr(taro)<=16&&p.position().distanceToSqr(Vec3.atBottomCenterOf(station))<=16&&p.hasLineOfSight(taro);
    }
    static int status(ServerPlayer p){
        var l=WorkshopLedger.get(p.serverLevel());if(!l.mapBound())return 0;
        var j=l.mechanicJob();
        if(j==null)return msg(p,"Taro · fabricación por encargo · "+l.mechanicOffer(p.getUUID())+" kits disponibles · 14 cr y 15 XP por kit. /district mechanic accept <1-2>",true);
        if(!j.owner().equals(p.getUUID()))return msg(p,"Taro · pedido reservado por otro mecánico.",true);
        return msg(p,"Taro · "+j.quantity()+" kits · "+j.pay()+" cr · plazo "+Math.max(0,(j.deadline()-l.activeTicks())/20)+" s activos · /district mechanic work|cancel",true);
    }
    static int execute(ServerPlayer p,String action,int quantity){
        var l=WorkshopLedger.get(p.serverLevel());
        if(!accessible(p,l))return msg(p,"Acércate a Taro y al banco en horario de trabajo.",false);
        var j=l.mechanicJob();
        if(action.equals("work")){
            if(j==null||!j.owner().equals(p.getUUID()))return msg(p,"No tienes pedido de fabricación.",false);
            if(busy(p.serverLevel())||EquipmentCommission.busy(p.serverLevel()))return msg(p,"Fabricación en curso.",false);
            working.put(p.serverLevel(),new Work(j.id(),p.getUUID(),p.serverLevel().getGameTime(),0));
            return msg(p,"Fabricando · permanece junto al banco.",true);
        }
        var result=action.equals("accept")?l.acceptMechanic(p.getUUID(),quantity):l.cancelMechanic(p.getUUID());
        if(result==WorkshopLedger.MechanicResult.OK&&action.equals("cancel")){var active=working.get(p.serverLevel());if(active!=null&&active.player().equals(p.getUUID()))working.remove(p.serverLevel());}
        return msg(p,"Mecánico: "+result,result==WorkshopLedger.MechanicResult.OK);
    }
    static void tick(ServerLevel level,WorkshopLedger l){
        tickPrivate(level,l);
        var work=working.get(level);if(work==null)return;
        var p=level.getServer().getPlayerList().getPlayer(work.player());var j=l.mechanicJob();long now=level.getGameTime();
        if(p==null||p.serverLevel()!=level||j==null||!j.id().equals(work.order())||now-work.lastTick()>1||!accessible(p,l)){
            working.remove(level);if(p!=null)msg(p,"Fabricación interrumpida; el encargo sigue reservado hasta su vencimiento.",false);return;
        }
        if(now<=work.lastTick())return;
        int elapsed=work.elapsed()+1;
        int required=l.professionalTalents.mechanicTicks(p.getUUID(),DistrictTalentRuntime.fabricationTicks(p,j.workTicks()));
        if(elapsed>=required){
            working.remove(level);var result=l.completeMechanic(j.id(),p.getUUID());msg(p,"Fabricación: "+result+(result==WorkshopLedger.MechanicResult.OK?" · "+j.pay()+" cr · "+j.quantity()*MechanicJob.XP+" XP potencial":"") ,result==WorkshopLedger.MechanicResult.OK);
        }else{
            working.put(level,new Work(work.order(),work.player(),now,elapsed));
            if(elapsed%10==0)p.displayClientMessage(Component.literal("Fabricación · "+elapsed*100/required+"%"),true);
        }
    }
    static void pause(ServerLevel level){working.remove(level);privateWork.remove(level);}
    public static void stopped(ServerStoppedEvent e){working.clear();privateWork.clear();MetroFoundryService.clear();MetroWorksService.clear();MetroSalvageWork.clear();KitchenService.clear();ChemicalService.clear();ClinicService.clear();EquipmentCommission.clear();EquipmentNet.clear();}
    private static int msg(ServerPlayer p,String text,boolean success){p.sendSystemMessage(Component.literal(text));return success?1:0;}
}
