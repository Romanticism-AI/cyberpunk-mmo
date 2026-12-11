package dev.cyberspace.workshop;

import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;

/** Public guard dialogue, with server-authoritative contribution when a resolved case exists. */
final class MetroCustodyRows {
    record Desk(MetroCrime.Site site,boolean bonded){}
    static String desk(MetroCrime.Site site,boolean bonded){return "CUSTODY_"+site.name()+(bonded?"_BONDED":"");}
    static Desk parse(String desk){
        if(desk==null||!desk.startsWith("CUSTODY_"))return null;
        String name=desk.substring(8);boolean bonded=name.endsWith("_BONDED");
        if(bonded)name=name.substring(0,name.length()-7);
        try{var site=MetroCrime.Site.valueOf(name);return !bonded||site==MetroCrime.Site.PUERTO?new Desk(site,bonded):null;}catch(IllegalArgumentException e){return null;}
    }
    static boolean action(String id){return "mcust_info".equals(id)||"mcust_reinforce".equals(id);}
    static boolean accessible(ServerPlayer p,Desk d){
        if(d==null||!DistrictTalentRuntime.eligible(p))return false;
        var l=WorkshopLedger.get(p.serverLevel());if(!l.metroEnabled()||!l.welcomeEnabled(p.getUUID()))return false;
        var post=MetroCustody.guardPost(d.site(),d.bonded());var target=MetroCustody.target(d.site(),d.bonded());
        return !p.serverLevel().getEntitiesOfClass(MilitechGuard.class,p.getBoundingBox().inflate(4),
            g->g.isAlive()&&l.security.assigned(g.getUUID(),post)&&p.distanceToSqr(g)<=16&&p.hasLineOfSight(g)&&
                (g.blockPosition().distManhattan(post)<=20||g.blockPosition().distManhattan(target)<=12)).isEmpty();
    }
    static List<FixerNet.Row> rows(WorkshopLedger l,UUID id,Container inv,int slots,Desk d){
        var site=d.site();var loss=l.metroIncidents.get(site);
        var info=FixerDesk.row("mcust_info","info","Militech · "+MetroIncidents.label(site)+(d.bonded()?" / aduana":""),l.custodyStatus(site)+". Las calles y la actividad legal siguen abiertas.","Consultar",false);
        if(loss==null||loss.bonded()!=d.bonded()||!l.metroCustody.eligible(site,loss,l.activeTicks()))return List.of(info);
        int material=l.custodyMaterialSlot(id,inv,slots,site);
        return List.of(info,FixerDesk.row("mcust_reinforce",loss.key()+":"+material,"Reforzar custodia del depósito","Entrega 1 CH T1 original estándar al guardia para asegurar este depósito durante un día activo. Colaboradores conocidos de Militech (12+), sin alerta, contrato de combate ni afiliación rival. +3 afinidad sujeta al límite diario; sin salario, XP ni cupo.","Contribuir",material>=0));
    }
    static void execute(ServerPlayer p,String action,Desk d){
        if(!"mcust_reinforce".equals(action)||!accessible(p,d))return;
        var l=WorkshopLedger.get(p.serverLevel());var loss=l.metroIncidents.get(d.site());
        boolean ok=loss!=null&&loss.bonded()==d.bonded()&&l.reinforceCustody(p.getUUID(),p.getInventory(),36,d.site());
        p.sendSystemMessage(net.minecraft.network.chat.Component.literal(ok?"Militech · Custodia reforzada. "+l.custodyStatus(d.site()):"Militech · El caso, material o autorización cambió."));
    }
}
