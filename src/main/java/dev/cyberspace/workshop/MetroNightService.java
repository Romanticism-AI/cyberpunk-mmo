package dev.cyberspace.workshop;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

final class MetroNightService {
    static int execute(ServerPlayer p,String action){
        var l=WorkshopLedger.get(p.serverLevel());var id=p.getUUID();
        if(!DistrictTalentRuntime.eligible(p)||(!l.nightExchangeEligible(id)&&!(l.metroNightExchange.carrying(id)&&("return".equals(action)||"status".equals(action)||action==null||action.isBlank()))))return msg(p,"No tienes contacto con el intermediario.",false);
        if(action==null||action.isBlank()||action.equals("status"))return msg(p,l.metroNightExchange.status(l)+" · /district metro night sell|pickup|deliver|return",true);
        boolean ok=switch(action){
            case "sell"->MetroLife.nightStaffed(p,MetroNightExchange.DESK)&&l.sellNightExchange(id,p.getInventory(),36);
            case "pickup"->MetroLife.nightStaffed(p,MetroNightExchange.DESK)&&l.pickupNightFreight(id);
            case "return"->MetroLife.nightStaffed(p,MetroNightExchange.DESK)&&l.returnNightFreight(id);
            case "deliver"->SalvageService.accessible(p)&&l.deliverNightFreight(id);
            default->false;
        };
        return msg(p,ok?l.metroNightExchange.status(l):"Comprueba turno, contacto, oficio, existencias, cupo y puesto físico.",ok);
    }
    static void interact(ServerPlayer p,boolean confirm){
        var l=WorkshopLedger.get(p.serverLevel());var id=p.getUUID();
        if(!confirm){if(!FixerNet.openNight(p))execute(p,"status");return;}
        execute(p,l.metroNightExchange.carrying(id)?"return":l.specialist(id,WorkshopLedger.Profession.TRADER)?"sell":l.specialist(id,WorkshopLedger.Profession.LOGISTICS)?"pickup":"status");
    }
    private static int msg(ServerPlayer p,String s,boolean ok){p.sendSystemMessage(Component.literal(s));return ok?1:0;}
}
