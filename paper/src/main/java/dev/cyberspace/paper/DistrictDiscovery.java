package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;
import dev.cyberspace.workshop.PaperDomainAccess;
/** Permanent personal discovery, independent from collective campaign progress.
 * Only the physical runtime adapter may feed continuous local observations. */
final class DistrictDiscovery {
    enum Landmark{
        CROSSROADS("Central Crossroads",48,65,96,1,12,DistrictWayfinding.Destination.CROSSROADS,"El cruce conecta los talleres y el mercado con las vías de las facciones."),
        GARDEN("Civic Garden",59,65,77,1,12,DistrictWayfinding.Destination.GARDEN,"El cultivo vecinal convierte residuos recuperados en abastecimiento real."),
        TRAUMA("Trauma Bay",55,65,83,1,12,DistrictWayfinding.Destination.TRAUMA,"La clínica de evacuación recibe a los residentes heridos."),
        SEWER("U01 Access",89,65,121,1,16,DistrictWayfinding.Destination.SEWER,"La escalera conduce a la red de residuos y hábitats subterráneos."),
        ARCHIVE("Blue Line Archive",46,70,27,1,16,DistrictWayfinding.Destination.WATER_ARCHIVE,"Los archivos conservan los registros de abastecimiento del Folio 17."),
        CONTROL("Blue Line Control",46,75,27,1,16,DistrictWayfinding.Destination.WATER_CONTROL,"La sala elevada registra el estado de presión y filtración de U02."),
        FOUNDRY("Foundry Dispatch",84,65,160,1,12,DistrictWayfinding.Destination.INDUSTRY,"Las expediciones industriales trasladan repuestos reales al taller."),
        KITCHEN("The Night Kitchen",-12,65,74,1,12,DistrictWayfinding.Destination.FOOD,"El comedor recibe proteína durante el turno nocturno."),
        CUSTOMS("Customs Depot",139,65,129,1,16,DistrictWayfinding.Destination.WATER_DEPOT,"El depósito sirve de origen a los lotes de mantenimiento del biofiltro."),
        EXCHANGE("Relay Exchange",105,65,38,1,12,DistrictWayfinding.Destination.RELAY_EXCHANGE,"Una central recuperada por mecánicos y repartidores."),
        ANTENNA("Antenna Tower",94,80,54,1,20,DistrictWayfinding.Destination.RELAY_ANTENNA,"La azotea es el último punto de comprobación del circuito municipal."),
        BLACKWATER("Blackwater Works",89,50,116,3,25,DistrictWayfinding.Destination.BLACKWATER,"La antigua depuradora alberga una colonia mutante y el núcleo BW-03.");
        final String label,lore;final int x,y,z,tier,xp;final DistrictWayfinding.Destination destination;
        Landmark(String label,int x,int y,int z,int tier,int xp,DistrictWayfinding.Destination dest,String lore){this.label=label;this.x=x;this.y=y;this.z=z;this.tier=tier;this.xp=xp;destination=dest;this.lore=lore;}
        int[] pos(){return new int[]{x,y,z};}
        String key(){return "discovery_"+name();}
        boolean near(double px,double py,double pz){return Math.abs(py-y)<=.85&&Math.hypot(px-x-.5,pz-z-.5)<=2;}
    }
    record Observation(Landmark landmark,int first,int last){}
    record Result(Landmark landmark,int xp){}
    private final ResidentStore s;private final ResidentEconomy e;private final DistrictCampaign campaign;
    private final Map<UUID,Observation> observations=new HashMap<>();
    DistrictDiscovery(ResidentStore s,ResidentEconomy e,DistrictCampaign campaign){this.s=s;this.e=e;this.campaign=campaign;}
    boolean known(UUID p,Landmark landmark){return s.get(p,landmark.key())==1;}
    int count(UUID p){int n=0;for(var l:Landmark.values())if(known(p,l))n++;return n;}
    boolean permitted(UUID p,Landmark l){return e.intro(p)==ResidentEconomy.CLAIMED&&(l!=Landmark.BLACKWATER||campaign.permitted(p,DistrictCampaign.Zone.DEEP));}
    void clear(UUID p){observations.remove(p);}
    void retain(Set<UUID> present){observations.keySet().retainAll(present);}
    void clear(){observations.clear();}
    Result observe(UUID p,Landmark l,int tick)throws IOException{
        if(l==null||tick<0||!permitted(p,l)||known(p,l)){clear(p);return null;}
        Observation prior=observations.get(p);
        if(prior==null||prior.landmark!=l||tick<prior.last||tick-prior.last>20){observations.put(p,new Observation(l,tick,tick));return null;}
        if(tick-prior.first<40){observations.put(p,new Observation(l,prior.first,tick));return null;}
        synchronized(s){
            clear(p);if(known(p,l)||!permitted(p,l))return null;
            int xp=e.xp(p),next=PaperDomainAccess.jobXp(xp,l.xp,l.tier);
            return s.transact(p,Map.of(l.key(),0,"xp",xp),Map.of(l.key(),1,"xp",next),Map.of(),Map.of())?new Result(l,next-xp):null;
        }
    }
}
