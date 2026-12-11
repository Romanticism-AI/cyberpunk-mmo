package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;

/** A night-only physical exchange; the existing ledger remains the sole authority. */
final class MetroNightRows {
    static final String DESK="NIGHT_EXCHANGE";
    static boolean action(String id){return "mn_info".equals(id)||"mn_sell".equals(id)||"mn_pickup".equals(id)||"mn_return".equals(id);}
    static boolean accessible(ServerPlayer p){
        var l=WorkshopLedger.get(p.serverLevel());var id=p.getUUID();
        return DistrictTalentRuntime.eligible(p)&&l.metroEnabled()&&MetroLife.nightStaffed(p,MetroNightExchange.DESK)&&(l.nightExchangeEligible(id)||l.metroNightExchange.carrying(id));
    }
    static List<FixerNet.Row> rows(WorkshopLedger l,UUID id,Container inv,int slots){
        var m=l.metroNightExchange;var rows=new ArrayList<FixerNet.Row>();
        rows.add(FixerDesk.row("mn_info","info","Risco · Pasaje del Humo",m.status(l)+". Los suministros pasan a S02 tras la entrega física; no se otorga mercancía gratuita.","Consultar",false));
        var purchase=MetroNightExchange.plan(inv,slots);
        rows.add(FixerDesk.row("mn_sell",purchase==null?"none":"lot:"+purchase.scrap()+":"+purchase.electronics()+":"+purchase.cost()+":"+l.activeTicks()/WorkshopLedger.DAY,
            "Depositar lote clandestino",purchase==null?"Requiere 3 unidades sustraídas de CH/EL.":purchase.scrap()+" CH + "+purchase.electronics()+" EL · "+purchase.cost()+" cr. Caja S02 y capacidad real; un lote diario.","Depositar",l.nightExchangeOffer(id,inv,slots)));
        if(m.carrying(id))rows.add(FixerDesk.row("mn_return","return:"+m.deadline(),"Devolver consignación","Se conserva exactamente el lote y su salario reservado. Sin pago.","Devolver",MetroNightExchange.hours(l.activeTicks())));
        else rows.add(FixerDesk.row("mn_pickup","pickup:"+m.scrap()+":"+m.electronics()+":"+l.activeTicks()/WorkshopLedger.DAY,"Transportar consignación","Tres unidades selladas para S02 en su turno de tarde. Salario "+MetroNightExchange.PAY+" cr al entregar.","Recoger",l.nightFreightOffer(id)));
        return List.copyOf(rows);
    }
    static void execute(ServerPlayer p,String id){
        if(!accessible(p))return;
        String action=switch(id){case "mn_sell"->"sell";case "mn_pickup"->"pickup";case "mn_return"->"return";default->"status";};
        MetroNightService.execute(p,action);
    }
}
