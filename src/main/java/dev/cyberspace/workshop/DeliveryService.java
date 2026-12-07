package dev.cyberspace.workshop;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Player-facing gate; station names and quantities never come from the client at settlement. */
final class DeliveryService {
    private DeliveryService(){}
    enum Action { ACCEPT, PICKUP, DELIVER, RETURN, CANCEL }
    static WorkerNpc.Role attendant(Action a){return switch(a){
        case ACCEPT,CANCEL -> WorkerNpc.Role.TARO;
        case PICKUP,RETURN -> WorkerNpc.Role.NELA;
        case DELIVER -> WorkerNpc.Role.TARO;
    };}
    static BlockPos station(Action a,WorkerCycle.Layout g){return switch(a){
        case ACCEPT,CANCEL -> g.mechanic();
        case PICKUP,RETURN -> g.merchant();
        case DELIVER -> g.mechanic();
    };}
    static boolean accessible(WorkshopLedger l,Action a,WorkerCycle.Layout g,WorkerNpc npc,Vec3 player){
        var pos=station(a,g);
        return l.mapBound()&&l.workHours()&&npc!=null&&npc.role()==attendant(a)&&!npc.panicked(l.activeTicks())&&WorkerCycle.at(npc,pos)
            &&player.distanceToSqr(Vec3.atBottomCenterOf(pos))<=16&&player.distanceToSqr(npc.position())<=16;
    }
    static int status(ServerPlayer p){
        var l=WorkshopLedger.get(p.serverLevel());var lot=l.activeDelivery(p.getUUID());
        if(!l.mapBound())return msg(p,"Encargos de transporte: solo Distrito 01.",false);
        if(lot==null)return msg(p,"Taro · demanda disponible "+l.deliveryOffer(p.getUUID())+" CH. /district transport accept <cantidad>. Recoge con Nela y entrega a Taro. Consulta el salario del lote en el taller.",true);
        if(MetroFreight.route(lot)!=null)return MetroFreight.status(p,l,lot);
        var g=WorkerCycle.layout(l);
        return msg(p,"Carga "+lot.id()+" · "+lot.quantity()+" CH · "+lot.state()+" · "+(lot.state()==DeliveryLot.State.RESERVED?"Nela "+g.merchant().toShortString():"Taro "+g.mechanic().toShortString())+" · "+l.deliveryRemaining(lot.id())/20+" s activos · /district transport pickup|deliver|return|cancel",true);
    }
    static int execute(ServerPlayer p,Action a,int quantity){
        var level=p.serverLevel();var l=WorkshopLedger.get(level);var g=WorkerCycle.layout(l);
        if(level!=level.getServer().overworld()||!p.isAlive()||p.isCreative()||p.isSpectator())return msg(p,"Requiere jugador del distrito.",false);
        var npc=WorkerCycle.unique(WorkerCycle.inhabitants(level,l)).get(attendant(a));
        if(!accessible(l,a,g,npc,p.position())||!WorkerCycle.stationPresent(level,g,attendant(a))||!p.hasLineOfSight(npc))return msg(p,"Acércate a "+attendant(a)+" durante atención.",false);
        var id=p.getUUID();var lot=l.activeDelivery(id);
        if(MetroFreight.route(lot)!=null)return msg(p,"Carga metropolitana: consulta District Link o /district metro freight.",false);
        boolean ok;
        if(a==Action.ACCEPT){
            if(quantity<1||quantity>l.deliveryOffer(p.getUUID())||lot!=null)return msg(p,"Sin demanda/capacidad o ya tienes un encargo.",false);
            ok=l.reserveDelivery(UUID.randomUUID(),id,quantity);
        }else{
            if(lot==null)return msg(p,"No tienes un encargo activo.",false);
            ok=switch(a){
                case PICKUP->l.pickUpDelivery(lot.id(),id,"merchant");
                case DELIVER->l.completeDelivery(lot.id(),id,"workshop");
                case RETURN->l.returnDelivery(lot.id(),id,"merchant",lot.quantity());
                case CANCEL->l.cancelDeliveryReservation(lot.id(),id);
                default->false;
            };
        }
        if(ok){status(p);return msg(p,"Transporte: "+a+" confirmado.",true);}
        return msg(p,"Transporte rechazado: revisa el estado, stock y presupuesto.",false);
    }
    private static int msg(ServerPlayer p,String value,boolean ok){p.sendSystemMessage(Component.literal(value));return ok?1:0;}
}
