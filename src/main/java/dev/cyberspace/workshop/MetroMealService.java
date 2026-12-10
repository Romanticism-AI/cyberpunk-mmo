package dev.cyberspace.workshop;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;

final class MetroMealService {
    static final String ID="meal_freight";
    static List<BlockPos> terminals(){return java.util.Arrays.stream(MetroMeals.Route.values()).map(r->r.terminal).toList();}
    static String validate(ServerLevel l){for(var p:terminals())if(!MetroLife.fixture(l,p)||!DistrictMap.walkable(l,p.south()))return "Comedor industrial incompleto: "+p.toShortString();return null;}
    static LinkMissionGuide.Objective objective(WorkshopLedger l,UUID id){
        if(!l.metroEnabled()||!l.welcomeEnabled(id))return null;var r=l.metroMeals.custody(id);if(r==null)return null;
        var s=l.metroMeals.shipment(r);return new LinkMissionGuide.Objective(ID,"Reparto de comida · "+r.label,"Entrega 4 raciones al comedor durante el turno",r.terminal,Math.max(0,(s.deadline()-l.activeTicks())/20),"s activos");
    }
    static String status(WorkshopLedger l){var b=new StringBuilder();for(var r:MetroMeals.Route.values())b.append(l.metroMeals.status(r));return b.toString();}
    static int execute(ServerPlayer p,String action){
        var l=WorkshopLedger.get(p.serverLevel());var id=p.getUUID();var r=l.metroMeals.custody(id);
        if(!l.metroEnabled()||!DistrictTalentRuntime.eligible(p))return msg(p,"Red cerrada.",false);
        if(action==null||action.isBlank()||action.equals("status"))return msg(p,status(l)+" · Retira con Ivo: /district metro meals fundicion|puerto|calderas.",true);
        if(action.equals("buy")){for(var route:MetroMeals.Route.values())if(MetroLife.staffed(p,route.terminal)){var result=l.buyRegionalMeal(id,p.getInventory(),36,route);return msg(p,"Comedor · "+result,result==WorkshopLedger.Trade.BOUGHT);}return msg(p,"Acércate al puesto de comida durante el turno.",false);}
        if(r==null){for(var route:MetroMeals.Route.values())if(route.key.equals(action)){
            boolean ok=KitchenService.near(p,l)&&l.pickupMealShipment(id,route);
            return msg(p,ok?"Carga de cuatro raciones asignada. Sigue District Link.":"Necesitas a Ivo, especialidad logística, demanda local, stock, caja y cupo.",ok);
        }}
        boolean ok=r!=null&&switch(action){case "deliver"->MetroLife.staffed(p,r.terminal)&&l.deliverMealShipment(id,r);case "return"->KitchenService.near(p,l)&&l.returnMealShipment(id);default->false;};
        return msg(p,ok?"Carga liquidada.":"Operación rechazada; comprueba destino, turno y custodia.",ok);
    }
    static void interact(ServerPlayer p,BlockPos pos,boolean confirm){
        var l=WorkshopLedger.get(p.serverLevel());var cargo=l.metroMeals.custody(p.getUUID());
        if(confirm&&cargo!=null&&cargo.terminal.equals(pos))execute(p,"deliver");
        else if(confirm)execute(p,"buy");
        else for(var route:MetroMeals.Route.values())if(route.terminal.equals(pos)){if(!FixerNet.openCanteen(p,route))msg(p,"Acércate al personal durante el turno comercial.",false);return;}
    }
    private static int msg(ServerPlayer p,String s,boolean ok){p.sendSystemMessage(Component.literal(s));return ok?1:0;}
}
