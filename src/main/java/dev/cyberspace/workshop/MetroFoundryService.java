package dev.cyberspace.workshop;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Actual work at one industrial bench, not a remote settlement command. */
final class MetroFoundryService {
    static final String ID="foundry_order";
    static final BlockPos BENCH=MetroDistrict.p(352,300);
    private record Work(UUID order,UUID owner,long last,int elapsed){}
    private static final Map<ServerLevel,Work> work=new IdentityHashMap<>();
    static boolean busy(ServerLevel level){return work.containsKey(level);}
    static boolean accessible(ServerPlayer p){return MetroLife.staffed(p,BENCH);}
    static LinkMissionGuide.Objective objective(WorkshopLedger l,UUID id){
        var j=l.metroFoundry.job();if(!l.metroEnabled()||j==null||!j.owner().equals(id))return null;
        return new LinkMissionGuide.Objective(ID,"Fabricación en Fundición","Trabaja "+j.quantity()+" kits junto a Bram",BENCH,Math.max(0,(j.deadline()-l.activeTicks())/20),"s activos");
    }
    static int execute(ServerPlayer p,String action){
        var level=p.serverLevel();var l=WorkshopLedger.get(level);var id=p.getUUID();var j=l.metroFoundry.job();
        if(!accessible(p))return msg(p,"Acércate a Bram y al banco de Fundición durante el turno.",false);
        if("status".equals(action)||action==null||action.isBlank())return msg(p,l.metroFoundry.status()+" · "+l.metroExport.status(l)+" · "+l.foundryOffer(id)+" kits por encargo (18 cr/u). /district metro foundry 1|2|work|cancel|buy",true);
        if("buy".equals(action)){var r=l.buyFoundryKit(id,p.getInventory(),36);return msg(p,"Kit de Fundición · "+r,r==WorkshopLedger.Trade.BOUGHT);}
        if("1".equals(action)||"2".equals(action)){boolean ok=l.acceptFoundry(id,Integer.parseInt(action));return msg(p,ok?"Pedido reservado. Agáchate y pulsa para trabajar.":"Sin demanda, materiales, rango, caja o cupo.",ok);}
        if("cancel".equals(action)){boolean ok=l.cancelFoundry(id);if(ok)work.remove(level);return msg(p,ok?"Pedido cancelado; insumos y salario liberados.":"No tienes ese pedido.",ok);}
        if(!"work".equals(action)||j==null||!j.owner().equals(id)||work.containsKey(level))return msg(p,"No hay encargo propio disponible.",false);
        work.put(level,new Work(j.id(),id,level.getGameTime(),0));return msg(p,"Montaje industrial iniciado. Permanece junto al banco.",true);
    }
    static void interact(ServerPlayer p,boolean confirm){
        var l=WorkshopLedger.get(p.serverLevel());var j=l.metroFoundry.job();
        if(confirm)execute(p,j==null?"1":"work");
        else if(!FixerNet.openFoundry(p))msg(p,"Acércate a Bram durante el turno.",false);
    }
    static void tick(ServerLevel level,WorkshopLedger l){
        var w=work.get(level);if(w==null)return;var j=l.metroFoundry.job();var p=level.getServer().getPlayerList().getPlayer(w.owner);long now=level.getGameTime();
        if(p==null||p.serverLevel()!=level||j==null||!j.id().equals(w.order)||now-w.last>1||!accessible(p)){
            work.remove(level);if(p!=null)msg(p,"Montaje interrumpido. El pedido conserva su reserva hasta el plazo.",false);return;
        }
        if(now<=w.last)return;int elapsed=w.elapsed+1;
        int required=l.professionalTalents.mechanicTicks(w.owner,DistrictTalentRuntime.fabricationTicks(p,j.quantity()*MetroFoundry.WORK_TICKS));
        if(elapsed>=required){work.remove(level);boolean ok=l.completeFoundry(w.owner,w.order);msg(p,ok?"Kits almacenados en Fundición. Salario liquidado.":"Montaje rechazado.",ok);}
        else{work.put(level,new Work(w.order,w.owner,now,elapsed));if(elapsed%20==0)p.displayClientMessage(Component.literal("Fundición · montaje "+elapsed*100/required+"%"),true);}
    }
    static void pause(ServerLevel level){work.remove(level);}
    static void clear(){work.clear();}
    private static int msg(ServerPlayer p,String s,boolean ok){p.sendSystemMessage(Component.literal(s));return ok?1:0;}
}
