package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Physical access, objective and interaction for paid regional imports. */
final class MetroImportService {
    static final String ID="regional_import";
    static List<BlockPos> terminals(){
        var r=new ArrayList<BlockPos>(List.of(MetroRecovery.ORIGIN,MetroRecovery.WEST_SCALE,MetroRecovery.EAST_SCALE));
        for(var route:MetroRecovery.Route.values())r.add(route.dest);return List.copyOf(r);
    }
    static String validate(ServerLevel level){
        for(var p:terminals())if(!MetroLife.fixture(level,p)||!DistrictMap.walkable(level,p.south()))return "Puesto de importación incompleto: "+p.toShortString();return null;
    }
    static LinkMissionGuide.Objective objective(WorkshopLedger l,UUID id){
        if(!l.metroEnabled()||!l.welcomeEnabled(id))return null;var r=l.metroRecovery.custody(id);
        if(r==null)return null;
        var s=l.metroRecovery.shipment(r);
        return new LinkMissionGuide.Objective(ID,"Abastecimiento T2 · "+r.label,s.checked()?"Entrega en recepción del barrio":"Registra el manifiesto de importación",s.checked()?r.dest:r.scale,Math.max(0,(s.deadline()-l.activeTicks())/20),"s activos");
    }
    static String status(WorkshopLedger l){
        var b=new StringBuilder("Depósito · ");
        for(var r:MetroRecovery.Route.values()){var s=l.metroRecovery.shipment(r);if(s!=null)b.append(r.label).append(r==MetroRecovery.Route.DOCK&&l.metroCustoms.open()?" (Aduana)":"").append(": ").append(s.quantity()).append(" u. ").append(s.owner()==null?"en almacén":"en tránsito").append(" / ").append(r.wage(s.quantity())).append(" cr · ");}
        return b.append("Cupo y presupuesto reales. Sin entrega no se reponen nodos.").toString();
    }
    static int execute(ServerPlayer p,String action){
        var l=WorkshopLedger.get(p.serverLevel());var id=p.getUUID();var r=l.metroRecovery.custody(id);
        if(!l.metroEnabled()||!DistrictTalentRuntime.eligible(p))return msg(p,"Red cerrada.",false);
        if(action==null||action.isBlank()||action.equals("status")){
            var o=objective(l,id);return msg(p,o==null?status(l)+" · /district metro supply sumidero|escorias|corporativo|puerto":o.title()+" · "+o.action()+" · "+o.target().toShortString(),true);
        }
        if(r==null){
            for(var route:MetroRecovery.Route.values())if(route.key.equals(action)){
                boolean ok=MetroLife.staffed(p,MetroCustoms.origin(l,route))&&l.pickupRegionalSupply(id,route);
                return msg(p,ok?"Manifiesto asignado. Consulta District Link.":"Acércate al origen indicado en horario laboral; requiere lote financiado y liberado, especialidad logística, capacidad de carga y cupo.",ok);
            }
        }
        boolean ok=r!=null&&switch(action){
            case "inspect"->r.scale!=null&&MetroLife.at(p,r.scale)&&l.inspectRegionalSupply(id,r);
            case "deliver"->MetroLife.at(p,r.dest)&&(r!=MetroRecovery.Route.DOCK||MetroLife.staffed(p,r.dest))&&l.deliverRegionalSupply(id,r);
            case "return"->MetroLife.staffed(p,MetroCustoms.origin(l,r))&&l.returnRegionalSupply(id);
            default->false;
        };
        return msg(p,ok?"Manifiesto confirmado.": "Operación rechazada: comprueba puesto, turno, plazo y estado de la carga.",ok);
    }
    static void interact(ServerPlayer p,BlockPos pos,boolean confirm){
        var l=WorkshopLedger.get(p.serverLevel());var r=l.metroRecovery.custody(p.getUUID());
        if(l.metroExport.carrying(p.getUUID())&&(pos.equals(MetroExport.SCALE)||pos.equals(MetroExport.DEST))){MetroExport.execute(p,!confirm?"status":pos.equals(MetroExport.SCALE)?"inspect":"deliver");return;}
        if(!confirm){execute(p,"status");return;}
        if(r==null&&pos.equals(MetroRecovery.ORIGIN)){for(var route:MetroRecovery.Route.values()){if(MetroCustoms.origin(l,route).equals(pos)&&l.regionalSupplyOffer(p.getUUID(),route)>0){execute(p,route.key);return;}}msg(p,"No hay manifiestos disponibles.",false);return;}
        if(r!=null&&pos.equals(r.scale))execute(p,"inspect");
        else if(r!=null&&pos.equals(r.dest))execute(p,"deliver");
        else execute(p,"status");
    }
    private static int msg(ServerPlayer p,String s,boolean ok){p.sendSystemMessage(Component.literal(s));return ok?1:0;}
}
