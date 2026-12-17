package dev.cyberspace.paper;
import java.util.*;
/** Read-only authored fauna catalogue; counters are committed only by real
 * encounter settlement, never by opening the guide. */
final class FieldGuide{
    enum Entry {
        RAT("Rata común",1,10,722001,DistrictWayfinding.Destination.SEWER,"U01 · alcantarillas","Huye; no inicia combate.","Cuerpo directo al inventario si hay espacio; heces en el entorno."),
        BAT("Murciélago",2,6,722005,DistrictWayfinding.Destination.SEWER,"U01 · cámaras de techo","Vuela; no inicia combate.","Cadáver o guano; pala de muestreo N6/R2 para guano limpio."),
        BITE("Mordedor",3,56,722002,DistrictWayfinding.Destination.BLACKWATER,"Q03 · colonia occidental","Mordida: 2 s de aviso; radio 2,2; 4 daño base.","Muestreador biológico N15/R3 para recuperar tejido."),
        SPORE("Portaesporas",3,56,722010,DistrictWayfinding.Destination.BLACKWATER,"Q03 · galerías orientales","Esporas: 3 s de aviso; radio 1,8; 3 daño base.","Muestreador biológico N15/R3 para recuperar tejido."),
        CORE("BW-03",3,240,722007,DistrictWayfinding.Destination.BLACKWATER_CONTROL,"Q03 · cámara de depuración","120 VIT; dos bloqueos de blindaje; válvulas cooperativas.","Recompensa solo al sellar la operación; sin cadáver recolectable.");
        final String label,habitat,behavior,recovery;
        final int tier,hp2,model;
        final DistrictWayfinding.Destination destination;
        Entry(String label,int tier,int hp2,int model,DistrictWayfinding.Destination destination,String habitat,String behavior,String recovery){
            this.label=label;this.tier=tier;this.hp2=hp2;this.model=model;this.destination=destination;this.habitat=habitat;this.behavior=behavior;this.recovery=recovery;
        }
        String key(){return "fieldguide_"+name();}
    }
    static Entry species(Wildlife.Species t,int slot){return t==Wildlife.Species.BAT?Entry.BAT:slot<4?Entry.BITE:Entry.SPORE;}
    static int count(ResidentStore s,UUID p,Entry entry){return s.get(p,entry.key());}
    static int recorded(ResidentStore s,UUID p){int n=0;for(var entry:Entry.values())if(count(s,p,entry)>0)n++;return n;}
    static void credit(ResidentStore s,UUID p,Entry entry,Map<String,Integer>b,Map<String,Integer>a){
        int prior=count(s,p,entry);
        b.put(entry.key(),prior);a.put(entry.key(),prior>=10000?10000:prior+1);
    }
    private FieldGuide(){}
}
