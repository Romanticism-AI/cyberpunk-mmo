package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.List;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/** Public addresses only. No discovery, private coordinates, chunk loads or transactions. */
final class LinkPublicDirectory {
    private LinkPublicDirectory(){}
    static final String PREFIX="directory:";
    private static final List<LinkPersonalData.Contact> PUBLIC=List.of(
        LinkPersonalData.Contact.MARA,LinkPersonalData.Contact.NELA,LinkPersonalData.Contact.TARO,
        LinkPersonalData.Contact.IVO,LinkPersonalData.Contact.VERA);
    private static String description(LinkPersonalData.Contact c){
        return switch(c){
            case MARA->"Encargos de suministros, transporte y limpieza; intervenciones voluntarias. Un buen primer contacto.";
            case NELA->"Compra y venta de materiales, limpieza comercial y recogida o devolución de cargas.";
            case TARO->"Entrega de transporte, pedidos profesionales, fabricación personal, equipamiento y suministros.";
            case IVO->"Raciones y atención de comedor.";
            case VERA->"Recepción y consulta de unidades de vivienda.";
            default->throw new IllegalArgumentException("Not a public address");
        };
    }
    static LinkMissionGuide.Objective resolve(WorkshopLedger l,String id){
        if(id==null||!id.startsWith(PREFIX)||!l.mapBound())return null;
        var c=LinkPersonalData.Contact.parse(id.substring(PREFIX.length()));
        if(c==null||!PUBLIC.contains(c)||!id.equals(PREFIX+c.name()))return null;
        var target=LinkContactGuide.station(l,c);
        return target==null?null:new LinkMissionGuide.Objective(id,c.occupation+" · "+c.label,
            "Puesto público · confirma atención al llegar",target,-1,"");
    }
    static Map<LinkPersonalData.Contact,String> status(ServerLevel level,WorkshopLedger l){
        var result=new EnumMap<LinkPersonalData.Contact,String>(LinkPersonalData.Contact.class);
        if(!l.mapBound())return result;
        // Single bounded census for the five public addresses. Do not request tickets.
        var workers=new EnumMap<WorkerNpc.Role,WorkerNpc>(WorkerNpc.Role.class);
        var duplicates=java.util.EnumSet.noneOf(WorkerNpc.Role.class);
        for(var worker:WorkerCycle.inhabitants(level,l))if(workers.putIfAbsent(worker.role(),worker)!=null)duplicates.add(worker.role());
        for(var role:duplicates)workers.remove(role);
        for(var c:PUBLIC){
            var station=LinkContactGuide.station(l,c);
            if(station==null||!level.hasChunkAt(station)){result.put(c,"Sin información en vivo");continue;}
            if(!l.workHours()){result.put(c,"Fuera del horario de atención");continue;}
            var worker=workers.get(WorkerNpc.Role.valueOf(c.name()));
            boolean open=WorkerCycle.at(worker,station)&&!worker.panicked(l.activeTicks());
            if(c==LinkPersonalData.Contact.TARO)
                open=open&&level.hasChunkAt(station.south())&&level.getBlockState(station.south()).is(Blocks.SMITHING_TABLE);
            result.put(c,open?"Atención disponible al consultar":"Sin atención confirmada");
        }
        return result;
    }
    static List<LinkPhoneView.Row> rows(WorkshopLedger l,double x,double z,String tracking,Map<LinkPersonalData.Contact,String> status){
        var result=new ArrayList<LinkPhoneView.Row>();
        for(var c:PUBLIC){
            var o=resolve(l,PREFIX+c.name());if(o==null)continue;
            String state=status.getOrDefault(c,l.workHours()?"Confirma atención al llegar":"Fuera del horario de atención");
            result.add(new LinkPhoneView.Row(o.id(),"public",o.title(),state+" · "+LinkTracking.detail(o,x,z),
                description(c)+" Dirección: "+o.target().toShortString()+". Visita personalmente para establecer contacto. No reserva servicios.",
                false,false,o.id().equals(tracking)?"TRACKED":""));
        }
        return List.copyOf(result);
    }
}
