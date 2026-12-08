package dev.cyberspace.workshop;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

final class MetroPlayerMarketService {
    static int execute(ServerPlayer p,String action){
        var l=WorkshopLedger.get(p.serverLevel());var id=p.getUUID();
        if(!DistrictTalentRuntime.eligible(p)||!l.playerMarketEligible(id))return msg(p,"La lonja atiende en horario comercial.",false);
        boolean desk=MetroLife.staffed(p,MetroPlayerMarket.DESK),pickup=MetroLife.staffed(p,MetroPlayerMarket.PICKUP);
        if(!desk&&!pickup)return msg(p,"Acércate a Alma o Eren en la Lonja de Calderas.",false);
        if(action==null||action.isBlank()||action.equals("status")){
            var lots=l.metroPlayerMarket.active(l.activeTicks());msg(p,"Lonja · "+lots.size()+"/8 lotes activos · comisión 5% (mínimo 1 cr)",true);
            for(var x:lots)msg(p,"#"+x.id()+" · "+x.description()+" · "+x.price()+" cr"+(x.seller().equals(id)?" · tu lote":""),true);
            var own=l.metroPlayerMarket.own(id);if(own!=null&&!own.active(l.activeTicks()))msg(p,"Tu depósito venció; recupéralo con Alma.",true);
            return msg(p,"Alma: /district metro exchange list-<cantidad>-<precio> (lote de la mano) | reclaim. Eren: /district metro exchange buy-<ID>.",true);
        }
        try{
            var args=action.split("-",-1);boolean ok=false;
            if(desk&&args.length==3&&args[0].equals("list"))ok=l.listPlayerMarket(id,p.getInventory(),36,p.getInventory().selected,Integer.parseInt(args[1]),Integer.parseInt(args[2]));
            else if(pickup&&args.length==2&&args[0].equals("buy"))ok=l.buyPlayerMarket(id,p.getInventory(),36,Integer.parseInt(args[1]));
            else if(desk&&action.equals("reclaim"))ok=l.reclaimPlayerMarket(id,p.getInventory(),36);
            return msg(p,ok?"Lonja · operación registrada.":"Operación rechazada: comprueba puesto, oficio, precio, saldo, espacio y estado del lote.",ok);
        }catch(NumberFormatException e){return msg(p,"Identificador, cantidad o precio inválido.",false);}
    }
    private static int msg(ServerPlayer p,String s,boolean ok){p.sendSystemMessage(Component.literal(s));return ok?1:0;}
}
