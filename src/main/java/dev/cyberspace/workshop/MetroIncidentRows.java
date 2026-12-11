package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;

final class MetroIncidentRows {
    static String desk(MetroCrime.Site site){return "INCIDENT_"+site.name();}
    static MetroCrime.Site site(String desk){
        if(desk==null||!desk.startsWith("INCIDENT_"))return null;
        try{return MetroCrime.Site.valueOf(desk.substring(9));}catch(IllegalArgumentException e){return null;}
    }
    static boolean action(String id){return "mi_info".equals(id)||"mi_return".equals(id)||"mi_replace".equals(id);}
    static List<FixerNet.Row> rows(WorkshopLedger l,UUID id,Container inv,int slots,int selected,MetroCrime.Site site){
        var rows=new ArrayList<FixerNet.Row>();long now=l.activeTicks();var loss=l.metroIncidents.get(site);
        rows.add(FixerDesk.row("mi_info","info",MetroIncidents.label(site,loss)+" · control local",l.custodyStatus(site)+". Tras recuperar el stock, consulta al guardia de la zona para reforzar custodia. Las calles siguen abiertas. No se identifican públicamente los responsables.","Consultar",false));
        if(loss==null||!loss.active(now))return List.copyOf(rows);
        int n=l.restitutionOffer(id,inv,slots,selected,site),pay=l.replacementOffer(id,inv,slots,selected,site);
        String key=loss.key()+":"+loss.remaining()+":"+selected;
        rows.add(FixerDesk.row("mi_return",key+":"+n,"Devolver mercancía identificada","Sólo las unidades sustraídas en este expediente, seleccionadas en la mano. Devuelve hasta "+n+" unidades en el turno comercial. No borra multas ni concede recompensa.","Devolver",n>0));
        rows.add(FixerDesk.row("mi_replace",key+":"+pay,"Reponer stock · "+(loss.remaining()*MetroIncidents.unitPrice(site,loss))+" cr","Entrega "+loss.remaining()+" "+(site==MetroCrime.Site.CALDERAS?"raciones legítimas":(site==MetroCrime.Site.SUMIDERO?"CH":"EL")+" T"+(loss.bonded()?2:1)+" estándar originales")+" de tu mano. "+(site==MetroCrime.Site.CALDERAS?"Cocinero":"Comerciante")+" sin alerta ni reputación negativa. Caja real, cupo ordinario, no disponible al autor del robo.","Reponer",pay>0));
        return List.copyOf(rows);
    }
    static void execute(ServerPlayer p,String action,MetroCrime.Site site){
        var l=WorkshopLedger.get(p.serverLevel());var inv=p.getInventory();var id=p.getUUID();
        boolean ok=switch(action){case "mi_return"->l.restitute(id,inv,36,inv.selected,site);case "mi_replace"->l.replaceIncident(id,inv,36,inv.selected,site);default->false;};
        p.sendSystemMessage(net.minecraft.network.chat.Component.literal(ok?l.metroIncidents.status(site,l.activeTicks()):"El expediente, los fondos o tu inventario cambiaron."));
    }
}
