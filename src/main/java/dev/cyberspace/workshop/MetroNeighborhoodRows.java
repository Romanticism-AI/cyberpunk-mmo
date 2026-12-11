package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;

final class MetroNeighborhoodRows {
    static final String DISPATCH="WATER_DISPATCH",PREFIX="WATER_";
    static String desk(MetroNeighborhoodWater.Route r){return PREFIX+r.name();}
    static MetroNeighborhoodWater.Route route(String desk){
        if(desk==null||!desk.startsWith(PREFIX))return null;
        try{return MetroNeighborhoodWater.Route.valueOf(desk.substring(PREFIX.length()));}catch(IllegalArgumentException e){return null;}
    }
    static BlockPos terminal(String desk){if(DISPATCH.equals(desk))return MetroNeighborhoodWater.ORIGIN;var r=route(desk);return r==null?null:r.terminal;}
    static boolean action(String id){return id!=null&&switch(id){case "nw_info","nw_bridge","nw_court","nw_return","nw_deliver","nw_buy"->true;default->false;};}
    static boolean accessible(ServerPlayer p,String desk){
        var pos=terminal(desk);return pos!=null&&WorkshopLedger.get(p.serverLevel()).welcomeEnabled(p.getUUID())&&MetroLife.staffed(p,pos);
    }
    static List<FixerNet.Row> rows(WorkshopLedger l,UUID id,Container inv,int slots,String desk){
        var w=l.metroNeighborhoodWater;var rows=new ArrayList<FixerNet.Row>();
        if(DISPATCH.equals(desk)){
            rows.add(FixerDesk.row("nw_info","info","Niko · distribución vecinal","Reserva central "+l.agriculture.drinkingStock()+" · protegidas "+MetroNeighborhoodWater.CENTRAL_RESERVE+" botellas · caja de alquileres "+l.housingFunds()+" cr · protegidos "+MetroNeighborhoodWater.reserve(l)+" cr para obra y reserva. "+l.metroUtility.detail(l.metroCollective.open()),"Consultar",false));
            var own=w.custody(id);
            if(own!=null)rows.add(FixerDesk.row("nw_return","return:"+own.name()+":"+w.shipment(own).deadline(),"Devolver carga · "+own.label,"Regresa a consigna; no hay cobro ni pago.","Devolver",l.workHours()));
            else for(var r:MetroNeighborhoodWater.Route.values()){
                var s=w.shipment(r);
                rows.add(FixerDesk.row(r==MetroNeighborhoodWater.Route.BRIDGE?"nw_bridge":"nw_court",r.name()+":"+w.stock(r)+":"+(s!=null),"Reparto · "+r.label+" · "+r.wage+" cr",w.status(r)+" Dos botellas selladas; salario reservado en caja vecinal, sin adelanto del jugador.","Recoger",l.neighborhoodWaterOffer(id,r)));
            }
        }else{
            var r=route(desk);if(r==null)return List.of();
            rows.add(FixerDesk.row("nw_info","info",r.attendant+" · "+r.label,w.status(r),"Consultar",false));
            var s=w.shipment(r);
            if(w.carrying(id)&&w.custody(id)==r)rows.add(FixerDesk.row("nw_deliver","deliver:"+s.deadline(),"Entregar dos botellas","El lote ingresa al inventario de este barrio. Salario "+r.wage+" cr.","Entregar",l.workHours()&&l.activeTicks()<s.deadline()&&l.daily(id).can(false)&&l.canPayWorks(id,r.wage)));
            rows.add(FixerDesk.row("nw_buy","buy:"+w.stock(r),"Agua potable · "+MetroNeighborhoodWater.PRICE+" cr","Compra una botella del stock local; ingreso íntegro a la caja vecinal.","Comprar",l.neighborhoodWaterCheck(id,inv,slots,r)==WorkshopLedger.Trade.BOUGHT));
        }
        return List.copyOf(rows);
    }
    static List<FixerNet.Row> rows(ServerPlayer p,String desk){return rows(WorkshopLedger.get(p.serverLevel()),p.getUUID(),p.getInventory(),36,desk);}
    static boolean execute(ServerPlayer p,String action,String desk){
        if(!accessible(p,desk))return false;
        var l=WorkshopLedger.get(p.serverLevel());var id=p.getUUID();var r=route(desk);
        boolean ok=DISPATCH.equals(desk)?switch(action){
            case "nw_bridge"->l.pickupNeighborhoodWater(id,MetroNeighborhoodWater.Route.BRIDGE);
            case "nw_court"->l.pickupNeighborhoodWater(id,MetroNeighborhoodWater.Route.COURT);
            case "nw_return"->l.returnNeighborhoodWater(id);
            default->false;
        }:r!=null&&switch(action){
            case "nw_deliver"->l.deliverNeighborhoodWater(id,r);
            case "nw_buy"->l.buyNeighborhoodWater(id,p.getInventory(),36,r)==WorkshopLedger.Trade.BOUGHT;
            default->false;
        };
        p.sendSystemMessage(Component.literal(ok?"Red vecinal · operación registrada.":"Comprueba turno, saldo, cupo, existencias y custodia."));return ok;
    }
    static int command(ServerPlayer p,String action){
        var l=WorkshopLedger.get(p.serverLevel());var id=p.getUUID();
        if(!l.metroEnabled()||!DistrictTalentRuntime.eligible(p)||!l.welcomeEnabled(id))return 0;
        if(action==null||action.isBlank()||action.equals("status")){
            for(var r:MetroNeighborhoodWater.Route.values())p.sendSystemMessage(Component.literal(l.metroNeighborhoodWater.status(r)));
            p.sendSystemMessage(Component.literal("Niko: consulta el reparto en Planta de Bombeo. /district metro waternet puente|ventilacion|deliver|return|buy"));return 1;
        }
        if(DISPATCH.equals(action))return FixerNet.openNeighborhood(p,DISPATCH)?1:0;
        for(var r:MetroNeighborhoodWater.Route.values()){
            if(r.key.equals(action)&&accessible(p,DISPATCH))return execute(p,r==MetroNeighborhoodWater.Route.BRIDGE?"nw_bridge":"nw_court",DISPATCH)?1:0;
            if(accessible(p,desk(r))&&(action.equals("deliver")||action.equals("buy")))return execute(p,action.equals("deliver")?"nw_deliver":"nw_buy",desk(r))?1:0;
        }
        if(action.equals("return")&&accessible(p,DISPATCH))return execute(p,"nw_return",DISPATCH)?1:0;
        p.sendSystemMessage(Component.literal("Acércate al puesto correspondiente durante el turno."));return 0;
    }
}
