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
            var node=RecoveryTiers.node(m.pos(),b);String tool=node.required()==RecoveryTiers.Tool.SCOOP&&node.label().startsWith("Guano de murciélago")?"mano N1/R1: contaminado; espátula N6/R2":node.required()!=null?node.required().label:node.power()==0?"mano vacía o herramienta compatible":node.power()==1?"llave T1":node.power()==2?"martillo T2":"desmontador T3";
            var d=DangerZones.deposit(m.pos());int max=ResourceYield.max(RecoveryTiers.family(b),node.tier());String n=max==1?"1":"1–"+max;
            say(p,node.label()+" · T"+node.tier()+" · N"+(node.required()==RecoveryTiers.Tool.SCOOP&&node.label().startsWith("Guano de murciélago")?1:ResourceAccess.level(node.tier()))+"/R"+(node.required()==RecoveryTiers.Tool.SCOOP&&node.label().startsWith("Guano de murciélago")?1:node.rank())+" · "+tool+" · "+node.ticks()/20.0+" s base · "+n+" u. · "+m.pos().toShortString()+(d!=null?" · permiso territorial":"")+(w.metroEnabled()&&MetroRecovery.isNode(m.pos(),b.electronic())?" · stock "+w.metroRecovery.stock(m.pos())+"/"+MetroRecovery.CAPACITY+" · "+w.metroRecovery.state(m.pos(),w.activeTicks()):w.metroEnabled()&&MetroResidues.isNode(m.pos(),b.electronic())?" · "+w.metroResidues.status(m.pos(),w.activeTicks()):""));
        }
        if(w.metroEnabled())say(p,"T2 metropolitano: seis depósitos con existencias persistentes. Las entregas externas se compran con caja comercial; sin stock no hay extracción aunque pase el tiempo.");
        if(w.metroEnabled())say(p,"T1 metropolitano: depósitos finitos; Fundición y Reservorio dependen de producción y mantenimiento. Los demás reciben lotes pagados de demolición. Los nodos iniciales históricos conservan su regla propia.");
        say(p,"U01: heces N1/R1 mano vacía (hasta 10); guano a mano N1/R1 (18 s, contaminado), espátula N6/R2 (mejor calidad, más rápida; hasta 6 pilas). Aparecen cerca de cada animal, duran 5 minutos activos, 1 unidad por pila.");
        say(p,"U01: rata → cuerpo T1 → cuchillo, Cocinero R1 → carne T1.");
        say(p,"U01: cuerpo de murciélago: se recoge sin herramienta desde N1; despiece con cuchillo, personaje N6/Cocinero R2.");
        say(p,"Q03: mutantes dañables con permiso territorial; recuperar muestra requiere N15 y muestreador sellado.");
        if(w.agriculture.enabled()){say(p,"U02 agua estancada: botella vacía, "+AgricultureService.WATER.toShortString()+" · 32 extracciones por día activo; purificación: "+AgricultureService.FILTER.toShortString()+" · "+w.agriculture.filterFee()+" cr.");say(p,w.agriculture.filterStatus()+" Entrega sustrato T3 limpio en la purificadora cuando solicite mantenimiento.");say(p,"Laboratorio U02: guano limpio T2 → 4–6 dosis (1 agua); sustrato T3 limpio → 8–12 (2 aguas). Lleva botellas vacías; requiere acreditación y Químico R2/R3. Cada dosis conserva tier y se consume al sembrar.");say(p,"Cultivos: semillas + agua; parcelas públicas "+AgricultureService.PLOTS.subList(0,2)+"; protegidas "+AgricultureService.PLOTS.subList(2,4)+" (acreditación y Químico R2). Molino "+AgricultureService.MILL.toShortString()+".");}
        if(w.bioFood())say(p,"B01: biocultivo industrial de Ivo, solo en escasez. Consume sustrato T1, agua y energía; no hay cosecha libre para jugadores.");
        return 1;
    }
    private static void say(ServerPlayer p,String s){p.sendSystemMessage(Component.literal(s));}
}
