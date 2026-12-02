package dev.cyberspace.workshop;
import java.util.IdentityHashMap;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
/** Session progress only; financial reservation lives in the ledger. */
final class KitchenService {
    private record Work(UUID job,UUID owner,long tick,int elapsed){}
    private static final IdentityHashMap<ServerLevel,Work> work=new IdentityHashMap<>();
    static boolean busy(ServerLevel l){return work.containsKey(l);}
    static void pause(ServerLevel l){work.remove(l);}
    static void clear(){work.clear();}
    private static boolean near(ServerPlayer p,WorkshopLedger l){
        var level=p.serverLevel();var station=WorkerCycle.Layout.district().food();
        if(level!=level.getServer().overworld()||!p.isAlive()||p.isCreative()||p.isSpectator()||!l.mapBound()||!l.workHours()||!level.hasChunkAt(station.north())||!level.getBlockState(station.north()).is(WorkshopContent.FOOD_STALL.get()))return false;
        var ivo=WorkerCycle.unique(WorkerCycle.inhabitants(level,l)).get(WorkerNpc.Role.IVO);
        return WorkerCycle.at(ivo,station)&&!ivo.panicked(l.activeTicks())&&p.distanceToSqr(ivo)<=16&&p.position().distanceToSqr(Vec3.atBottomCenterOf(station))<=16&&p.hasLineOfSight(ivo);
    }
    static void execute(ServerPlayer p,String action,int quantity){
        var level=p.serverLevel();var l=WorkshopLedger.get(level);var id=p.getUUID();
        if(!near(p,l)){tell(p,"Acércate al comedor y a Ivo en horario de atención.");return;}
        if(action.equals("work")){
            var j=l.kitchenJob();
            if(j==null||!j.owner().equals(id)||busy(level)){tell(p,"No hay pedido propio disponible o la cocina está ocupada.");return;}
            work.put(level,new Work(j.id(),id,level.getGameTime(),0));tell(p,"Preparando raciones. Permanece junto al comedor.");return;
        }
        if(action.equals("cancel")){var result=l.cancelKitchen(id);if(result==WorkshopLedger.KitchenResult.OK)pause(level);tell(p,"Cocina: "+result);}
        else if(action.equals("accept"))tell(p,"Cocina: "+l.acceptKitchen(id,quantity));
        else if(action.equals("pizza")||action.equals("fresh"))tell(p,"Cocina: "+l.acceptSpecial(id,action.equals("pizza")?MenuFood.PIZZA:MenuFood.FRESH));
    }
    static void tick(ServerLevel level,WorkshopLedger l){
        var w=work.get(level);if(w==null)return;
        var j=l.kitchenJob();var p=level.getServer().getPlayerList().getPlayer(w.owner());long now=level.getGameTime();
        if(p==null||p.serverLevel()!=level||j==null||!j.id().equals(w.job())||now-w.tick()>1||!near(p,l)){pause(level);if(p!=null)tell(p,"Preparación interrumpida. El pedido permanece hasta su plazo.");return;}
        if(now<=w.tick())return;
        int elapsed=w.elapsed()+1;
        int required=l.professionalTalents.cookTicks(w.owner(),j.workTicks());
        if(elapsed>=required){pause(level);tell(p,"Cocina: "+l.completeKitchen(j.id(),w.owner()));}
        else{work.put(level,new Work(w.job(),w.owner(),now,elapsed));if(elapsed%10==0)p.displayClientMessage(Component.literal("Preparación · "+elapsed*100/required+"%"),true);}
    }
    private static void tell(ServerPlayer p,String s){p.sendSystemMessage(Component.literal(s));}
}
