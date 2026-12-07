package dev.cyberspace.workshop;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Regional freight is a physical itinerary over the existing reserved merchant/workshop ledger. */
final class MetroFreight {
    private MetroFreight(){}
    static final BlockPos DEST=MetroDistrict.p(352,292);
    enum Route {
        WEST("calderas","metro_calderas","metro_works","Calderas",MetroDistrict.p(-352,104),MetroDistrict.p(-160,160),4,1,14),
        EAST("puerto","metro_puerto","metro_works","Puerto Seco",MetroDistrict.p(480,40),MetroDistrict.p(416,224),6,1,8);
        final String key,origin,destination,label;final BlockPos pickup,inspect;final int max,level,bonus;
        Route(String key,String origin,String destination,String label,BlockPos pickup,BlockPos inspect,int max,int level,int bonus){
            this.key=key;this.origin=origin;this.destination=destination;this.label=label;this.pickup=pickup;this.inspect=inspect;this.max=max;this.level=level;this.bonus=bonus;
        }
        int wage(int quantity){return 20+5*quantity+bonus;}
    }
    static Route route(String origin,String destination){
        for(var r:Route.values())if(r.origin.equals(origin)&&r.destination.equals(destination))return r;return null;
    }
    static Route route(DeliveryLot lot){return lot==null?null:route(lot.origin(),lot.destination());}
    static List<BlockPos> terminals(){return List.of(Route.WEST.pickup,Route.EAST.pickup,Route.WEST.inspect,Route.EAST.inspect,DEST);}
    static String validate(ServerLevel level){
        for(var p:terminals())if(!MetroLife.fixture(level,p)||!DistrictMap.walkable(level,p.south()))return "Puesto de carga V9 incompleto: "+p.toShortString();
        return null;
    }
    static LinkMissionGuide.Objective objective(WorkshopLedger l,DeliveryLot lot){
        var r=route(lot);if(r==null)throw new IllegalArgumentException("Not freight");
        boolean pickup=lot.state()==DeliveryLot.State.RESERVED,checked=l.freightInspected(lot);
        var pos=pickup?r.pickup:checked?DEST:r.inspect;
        String action=pickup?"Retira el lote en "+r.label+" · /district metro freight pickup":checked?"Entrega al almacén local de Fundición · /district metro freight deliver":"Registra el manifiesto en la báscula · /district metro freight inspect";
        return new LinkMissionGuide.Objective("transport","Carga metropolitana · "+lot.quantity()+" CH",action,pos,l.deliveryRemaining(lot.id())/20,"s activos");
    }
    static int status(ServerPlayer p,WorkshopLedger l,DeliveryLot lot){
        if(route(lot)==null)return msg(p,"Sin carga metropolitana activa. Reserva en Calderas o Puerto Seco durante el turno: /district metro freight 1|2|3|4|5|6.",true);
        var o=objective(l,lot);return msg(p,o.title()+" · "+o.action()+" · "+o.target().toShortString()+" · "+o.seconds()+" s activos. Salario "+l.deliveryWage(lot)+" cr.",true);
    }
    static int execute(ServerPlayer p,String action){
        var l=WorkshopLedger.get(p.serverLevel());UUID id=p.getUUID();var lot=l.activeDelivery(id);var r=route(lot);
        if(!l.metroEnabled()||!l.alphaOpened()||!DistrictTalentRuntime.eligible(p))return msg(p,"Red logística cerrada.",false);
        if(action==null||action.isBlank()||action.equals("status"))return status(p,l,lot);
        if(action.matches("[1-6]")){
            if(lot!=null)return msg(p,"Ya tienes una carga activa.",false);
            int quantity=Integer.parseInt(action);
            for(var offer:Route.values())if(MetroLife.at(p,offer.pickup)){
                boolean ok=l.reserveDelivery(UUID.randomUUID(),id,quantity,offer);
                return msg(p,ok?"Reserva confirmada · "+offer.wage(quantity)+" cr. Retira en este mismo puesto.":"Sin stock, presupuesto, capacidad profesional, horario o cupo.",ok);
            }
            return msg(p,"Acércate al patio de Calderas o al almacén de Puerto Seco.",false);
        }
        if(r==null)return msg(p,"No tienes un manifiesto metropolitano.",false);
        boolean ok=switch(action){
            case "pickup"->MetroLife.at(p,r.pickup)&&l.pickUpDelivery(lot.id(),id,r.origin);
            case "inspect"->MetroLife.at(p,r.inspect)&&l.inspectFreight(lot.id(),id,r);
            case "deliver"->MetroLife.at(p,DEST)&&l.completeDelivery(lot.id(),id,r.destination);
            case "return"->MetroLife.at(p,r.pickup)&&l.returnDelivery(lot.id(),id,r.origin,lot.quantity());
            case "cancel"->MetroLife.at(p,r.pickup)&&l.cancelDeliveryReservation(lot.id(),id);
            default->false;
        };
        if(ok){status(p,l,l.activeDelivery(id));return msg(p,"Manifiesto · "+action+" confirmado.",true);}
        return msg(p,"Operación rechazada: acércate al puesto correcto y comprueba estado, plazo y horario.",false);
    }
    static void interact(ServerPlayer p,BlockPos pos,boolean confirm){
        var l=WorkshopLedger.get(p.serverLevel());var lot=l.activeDelivery(p.getUUID());var r=route(lot);
        if(lot==null){
            for(var offer:Route.values())if(offer.pickup.equals(pos)){
                int n=Math.min(2,l.metroDeliveryOffer(p.getUUID(),offer));
                if(confirm&&n>0){execute(p,Integer.toString(n));return;}
                msg(p,"Expedición "+offer.label+" · "+(n>0?"agáchate y pulsa para reservar "+n+" CH por "+offer.wage(n)+" cr":"sin demanda o cupo")+" · cantidades manuales: /district metro freight 1–"+offer.max,false);return;
            }
            msg(p,"Puesto de tránsito. Primero recoge una carga en Calderas o Puerto Seco.",false);return;
        }
        if(r==null){msg(p,"Ya tienes un transporte del taller.",false);return;}
        String action=lot.state()==DeliveryLot.State.RESERVED&&pos.equals(r.pickup)?"pickup":lot.state()==DeliveryLot.State.PICKED_UP&&!l.freightInspected(lot)&&pos.equals(r.inspect)?"inspect":lot.state()==DeliveryLot.State.PICKED_UP&&l.freightInspected(lot)&&pos.equals(DEST)?"deliver":"";
        if(confirm&&!action.isEmpty())execute(p,action);
        else{status(p,l,lot);if(!action.isEmpty())msg(p,"Agáchate y pulsa para confirmar esta etapa.",true);}
    }
    private static int msg(ServerPlayer p,String text,boolean ok){p.sendSystemMessage(Component.literal(text));return ok?1:0;}
}
