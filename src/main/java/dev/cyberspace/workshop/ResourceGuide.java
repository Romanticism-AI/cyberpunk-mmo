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
            var d=DangerZones.deposit(m.pos());int n=d!=null?DangerZones.quantity(d):b.organicKind()!=0||b.electronic()?1:2;
            say(p,node.label()+" · T"+node.tier()+" · N"+ResourceAccess.level(node.tier())+"/R"+node.rank()+" · "+tool+" · "+node.ticks()/20.0+" s base · "+n+" u. · "+m.pos().toShortString()+(d!=null?" · permiso territorial":""));
        }
        say(p,"U01: rata N1 → cuerpo T1 → cuchillo, Cocinero R1 → carne T1.");
        say(p,"U01: murciélago N6 → cuerpo T2 → cuchillo, Cocinero R2 y N6 → carne T2.");
        say(p,"Q03: rata mutante N15 y permiso territorial → carne mutante T3. No ataque de niveles inferiores.");
        return 1;
    }
    private static void say(ServerPlayer p,String s){p.sendSystemMessage(Component.literal(s));}
}
