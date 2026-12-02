package dev.cyberspace.workshop;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Reads the same registered nodes and tier requirements used by the authoritative extraction path. */
final class ResourceGuide {
    static int show(ServerPlayer p){
        var l=p.serverLevel();var w=WorkshopLedger.get(l);
        if(!w.mapBound()||l!=l.getServer().overworld())return 0;
        say(p,"RECURSOS DEL DISTRITO · extracción por clic derecho, línea de visión y herramienta en mano.");
        say(p,"Tu nivel N"+DistrictTalents.level(w,p.getUUID())+" · Recolector R"+w.profession(p.getUUID(),WorkshopLedger.Profession.RECOVERY).level());
        for(var m:DistrictMap.recoveryMarkers(w)){
            if(!(m.replacement() instanceof RecoveryNodeBlock b))continue;
            var node=RecoveryTiers.node(m.pos(),b);String tool=node.required()!=null?node.required().label:node.power()==0?"mano vacía o herramienta compatible":node.power()==1?"llave T1":node.power()==2?"martillo T2":"desmontador T3";
            var d=DangerZones.deposit(m.pos());int max=ResourceYield.max(RecoveryTiers.family(b),node.tier());String n=max==1?"1":"1–"+max;
            say(p,node.label()+" · T"+node.tier()+" · N"+ResourceAccess.level(node.tier())+"/R"+node.rank()+" · "+tool+" · "+node.ticks()/20.0+" s base · "+n+" u. · "+m.pos().toShortString()+(d!=null?" · permiso territorial":""));
        }
        say(p,"U01: excrementos aparecen cerca de cada animal, duran 5 minutos activos y dan 1 unidad. Heces N1/R1 mano vacía; guano N6/R2 espátula.");
        say(p,"U01: rata → cuerpo T1 → cuchillo, Cocinero R1 → carne T1.");
        say(p,"U01: puedes abatir murciélagos desde N1; recuperar su cuerpo requiere N6 y cuchillo; despiezar requiere Cocinero R2.");
        say(p,"Q03: mutantes dañables con permiso territorial; recuperar muestra requiere N15 y muestreador sellado.");
        if(w.agriculture.enabled()){say(p,"U02 agua estancada: botella vacía, "+AgricultureService.WATER.toShortString()+" · 32 extracciones por día activo; purificación: "+AgricultureService.FILTER.toShortString()+" · 4 cr.");say(p,"Cultivos: semillas + agua; parcelas públicas "+AgricultureService.PLOTS.subList(0,2)+"; protegidas "+AgricultureService.PLOTS.subList(2,4)+" (acreditación y Químico R2). Molino "+AgricultureService.MILL.toShortString()+".");}
        if(w.bioFood())say(p,"B01 bioproteína: cuba pública en "+BioFoodService.APPROACH.toShortString()+"; cultivo con demanda y sustrato del comedor, 60 s activos, 4 unidades.");
        return 1;
    }
    private static void say(ServerPlayer p,String s){p.sendSystemMessage(Component.literal(s));}
}
