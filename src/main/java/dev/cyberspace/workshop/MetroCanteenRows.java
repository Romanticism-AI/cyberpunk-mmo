package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;

/** Local food shelf and ordinary ration purchase; no remote transaction or stock duplication. */
final class MetroCanteenRows {
    static String desk(MetroMeals.Route r){return "CANTEEN_"+r.name();}
    static MetroMeals.Route route(String desk){
        if(desk==null||!desk.startsWith("CANTEEN_"))return null;
        try{return MetroMeals.Route.valueOf(desk.substring(8));}catch(IllegalArgumentException e){return null;}
    }
    static boolean action(String id){return "mc_info".equals(id)||"mc_ration".equals(id)||"mc_buy".equals(id)||"mc_sell".equals(id);}
    static List<FixerNet.Row> rows(WorkshopLedger l,UUID id,Container inv,int slots,int selected,MetroMeals.Route route){
        var rows=new ArrayList<FixerNet.Row>();var spec=MetroMeals.specialty(route);var stock=l.metroMeals;
        rows.add(FixerDesk.row("mc_info","info",route.label,stock.status(route)+" La reserva de especialidades es independiente de las cargas de Ivo; si un empleado toma una, la caja industrial reembolsa su coste.","Consultar",false));
        boolean valid=inv!=null&&slots>0&&slots<=inv.getContainerSize();
        rows.add(FixerDesk.row("mc_ration","ration:"+stock.stock(route),"Ración sintética · 5 cr","Existencias locales: "+stock.stock(route)+"/"+MetroMeals.CAP+".","Comprar",valid&&l.metroEnabled()&&l.welcomeEnabled(id)&&l.workHours()&&stock.stock(route)>0&&l.credits(id)>=WorkshopLedger.RATION_BUY&&l.budget()<=Integer.MAX_VALUE-WorkshopLedger.RATION_BUY-10000&&InventoryOps.planAdd(inv,slots,WorkshopContent.RATION.get(),1)!=null));
        var check=l.regionalSpecialtyCheck(id,inv,slots,route);
        rows.add(FixerDesk.row("mc_buy","special:"+stock.specialtyStock(route),spec.label+" · "+spec.retail+" cr","Compra una unidad de la despensa local. Existencias "+stock.specialtyStock(route)+"/"+MetroMeals.SPECIAL_CAP+".","Comprar",check==WorkshopLedger.Trade.BOUGHT));
        int pay=l.regionalSpecialtyOffer(id,inv,slots,selected,route);
        rows.add(FixerDesk.row("mc_sell","sell:"+selected+":"+stock.specialtyStock(route)+":"+pay,"Abastecer · "+spec.label,"Cocinero acreditado: selecciona una brocheta limpia y sin modificaciones. Pago "+spec.purchase+" cr desde caja alimentaria. No consume cupo ni concede XP.","Vender",pay>0));
        return List.copyOf(rows);
    }
    static void execute(ServerPlayer p,String action,MetroMeals.Route route){
        var l=WorkshopLedger.get(p.serverLevel());var id=p.getUUID();var inv=p.getInventory();
        boolean ok=switch(action){
            case "mc_ration"->l.buyRegionalMeal(id,inv,36,route)==WorkshopLedger.Trade.BOUGHT;
            case "mc_buy"->l.buyRegionalSpecialty(id,inv,36,route)==WorkshopLedger.Trade.BOUGHT;
            case "mc_sell"->l.sellRegionalSpecialty(id,inv,36,inv.selected,route);
            default->false;
        };
        p.sendSystemMessage(net.minecraft.network.chat.Component.literal(ok?MetroMeals.attendant(route)+" · Operación registrada.":"Existencias, saldo, mano o demanda cambiaron."));
    }
}
