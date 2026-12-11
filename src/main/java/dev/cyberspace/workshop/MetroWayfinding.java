package dev.cyberspace.workshop;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.SignBlockEntity;

/** Signs report the world state, not the initial build state. Only loaded signs are changed. */
final class MetroWayfinding {
    private static BlockPos p(int x,int z){return MetroDistrict.p(x,z);}
    static boolean set(ServerLevel level,BlockPos pos,String... lines){
        if(lines.length!=4||!level.hasChunkAt(pos)||!(level.getBlockEntity(pos) instanceof SignBlockEntity sign))return false;
        var old=sign.getFrontText();var next=old;
        for(int i=0;i<4;i++)if(!old.getMessage(i,false).getString().equals(lines[i]))next=next.setMessage(i,Component.literal(lines[i]));
        if(next==old)return false;
        if(!sign.setText(next,true))return false;
        sign.setChanged();var state=level.getBlockState(pos);level.sendBlockUpdated(pos,state,state,3);return true;
    }
    static void update(ServerLevel level,WorkshopLedger l){
        if(level.getGameTime()%20!=0||!l.metroEnabled())return;
        var g=l.metroMicrozones;
        set(level,p(77,-166),"GALERIA",g.open()?"ABIERTA":"CLAUSURADA","LAZARO",g.open()?"AGUA "+g.stock()+"/"+MetroMicrozones.CAP:g.supplied()?"REPARACION":g.surveyed()?"REPUESTO":"DIAGNOSTICO");
        var s=l.metroSorting;
        set(level,p(-370,351),"CLASIFICACION","VESTA",s.open()?"BANCO ABIERTO":"OBRA PUBLICA",s.open()?"LOTES "+s.used(l.activeTicks())+"/3":s.purchased()?"MONTAJE":s.supplied()?"MATERIALES":s.surveyed()?"FLETE":"DIAGNOSTICO");
        var e=l.metroSubstation;
        set(level,p(398,-161),"SUBESTACION 09","AREL",e.open()?"ACCESO PUBLICO":"CLAUSURADA",e.open()?e.operational()?"DESGASTE "+e.wear()+"/6":"CALIBRAR":e.supplied()?"MONTAJE":e.surveyed()?"CALIBRADORES":"DIAGNOSTICO");
        set(level,p(-208,-54),"FRECUENCIA CERO",MetroSocialRun.registration(l.activeTicks())?"INSCRIPCION":MetroSocialRun.hours(l.activeTicks())?"CIRCUITO EN CURSO":"FUERA DE HORARIO","PAREJAS "+l.metroSocialRun.teams(),"HOY "+l.metroSocialRun.completed());
        set(level,p(-214,-55),"SINCRONIA","CONSOLA OESTE",MetroSocialRun.hours(l.activeTicks())?"6 RONDAS":"CERRADA","SIN APUESTAS");
        set(level,p(-198,-54),"SINCRONIA","CONSOLA ESTE",MetroSocialRun.hours(l.activeTicks())?"6 RONDAS":"CERRADA","HOY "+l.metroPulseGame.completed());
        var nw=l.metroNeighborhoodWater;
        set(level,p(-269,-110),"AGUA VECINAL","ASHA",l.workHours()?"AGUA "+nw.stock(MetroNeighborhoodWater.Route.BRIDGE)+"/4":"FUERA DE TURNO","8 CR");
        set(level,p(-78,-105),"AGUA VECINAL","YUN",l.workHours()?"AGUA "+nw.stock(MetroNeighborhoodWater.Route.COURT)+"/4":"FUERA DE TURNO","8 CR");
        var trauma=l.metroTrauma;
        set(level,p(334,-224),"TRAUMA TEAM",l.workHours()?"PUESTO ABIERTO":"FUERA DE TURNO","LISTOS "+trauma.ready()+"/"+MetroTrauma.CAP,"65 CR / SIN RESCATE");
        set(level,p(335,-231),"NADIA","RECEPCION",trauma.prepared()?"LOTE RESERVADO":"CAJA CORPORATIVA","PENDIENTES "+trauma.raw());
        set(level,p(335,-240),"KEIRA","ESTABILIZACION","PAQUETES "+trauma.ready(),"65 CR");
        var t=l.metroTriage;
        set(level,p(-304,-98),"TRIAJE","AMAL",t.open()?"SALA ABIERTA":"REFUGIO PUBLICO",t.open()?"SUMINISTROS "+t.stock()+"/6":t.inspected()?"MONTAJE":"INSPECCION");
        var c=l.metroCustoms;
        set(level,p(524,28),"ADUANA","BELEN",c.open()?"DEPOSITO ABIERTO":"DEPOSITO CERRADO",c.open()?"CONSULTA DARIO":c.surveyed()?"MONTAJE":"FLETE T2");
        var lot=l.metroRecovery.shipment(MetroRecovery.Route.DOCK);
        set(level,p(524,15),"DARIO","CONSIGNACION T2",lot==null?"SIN LOTE":lot.quantity()+" EL T2",lot==null?"SIN DEMANDA":lot.owner()!=null?"EN TRANSITO":c.cleared()?"LIBERADA":"RETENIDA");
        set(level,p(-368,148),"LONJA","ALMA","DEPOSITO","LOTES "+l.metroPlayerMarket.active(l.activeTicks()).size()+"/8");
        set(level,p(-344,148),"LONJA","EREN","ENTREGAS",l.workHours()?"PEDIDOS "+l.metroPlayerOrders.active(l.activeTicks()).size()+"/8":"FUERA DE TURNO");
        for(var site:MetroCrime.Site.values()){
            var loss=l.metroIncidents.get(site);boolean active=l.metroIncidents.active(site,l.activeTicks());
            set(level,MetroIncidents.sign(site),"MILITECH",active?"INSPECCION":"DEPOSITO",active?"FALTAN "+loss.remaining()+"/"+loss.original():loss!=null&&loss.remaining()==0?(loss.replaced()>0?"REPUESTO":"RECUPERADO"):"CONTROL LOCAL",active?"DEVOLUCION":"ACCESO PUBLICO");
        }
        var w=l.metroWalkway;
        set(level,p(-119,-60),"PASAJE SERVICIO",w.open()?"PASO ABIERTO":"OBRA VECINAL","FIRMAS "+w.signatures()+"/2","TRAMOS "+w.completed()+"/2");
        set(level,p(-118,-46),"TRAMO 1","LIOR",w.completed()>=1?"REPARADO":"UN KIT",w.completed()>=1?"PASO PUBLICO":"65 CR");
        set(level,p(-118,-42),"TRAMO 2","DALIA",w.completed()>=2?"REPARADO":"UN KIT",w.completed()>=2?"PASO PUBLICO":"65 CR");
    }
}
