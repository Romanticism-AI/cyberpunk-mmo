package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;
import dev.cyberspace.workshop.PaperDomainAccess;

/** Persistent original attribute/perk budgets. Only talents with an implemented
 * Paper effect are offered; keys are stable names, never transient GUI positions. */
public final class ResidentTalents {
    public static final int BASE=3,MAX=20,START=7;
    public enum Attribute{
        BODY("Constitución"),REFLEXES("Reflejos"),TECHNICAL("Técnica"),INTELLIGENCE("Inteligencia"),COOL("Temple");
        public final String label;Attribute(String label){this.label=label;}
        String key(){return "attribute_"+name();}
    }
    public enum Talent{
        BRUTE_FORCE(Attribute.BODY,4,"Fuerza bruta","+1 daño melee",null),
        HEAVY_FRAME(Attribute.BODY,4,"Armazón pesado","Contundentes y dispersión: -5 esfuerzo",BRUTE_FORCE),
        QUICK_HANDS(Attribute.REFLEXES,4,"Respuesta rápida","+8% velocidad de ataque",null),
        CARGO_RUNNER(Attribute.REFLEXES,4,"Mensajero","+4% movimiento con carga recogida",null),
        STREET_LEGS(Attribute.REFLEXES,9,"Corredor urbano","+8% movimiento al esprintar",CARGO_RUNNER),
        BLADE_FLOW(Attribute.REFLEXES,4,"Flujo de cuchilla","+0,75 daño de cuchilla y -2 ticks de recuperación",QUICK_HANDS),
        BURST_CONTROL(Attribute.REFLEXES,9,"Control de ráfaga","Repetidor: -4 esfuerzo",BLADE_FLOW),
        QUICK_RELOAD(Attribute.REFLEXES,15,"Recarga entrenada","Recarga -8 ticks",BURST_CONTROL),
        CARGO_BALANCE(Attribute.REFLEXES,15,"Carga estabilizada","+2 bloques de caída segura con carga",STREET_LEGS),
        SALVAGE_PRO(Attribute.TECHNICAL,4,"Desmontaje preciso","Extracción -3 ticks; mínimo 20",null),
        ELECTRONICS_SPECIALIST(Attribute.TECHNICAL,9,"Microsoldadura","Electrónica: -5 ticks adicionales",SALVAGE_PRO),
        BENCH_CALIBRATION(Attribute.TECHNICAL,15,"Banco calibrado","Órdenes de fabricación 20% más rápidas",ELECTRONICS_SPECIALIST),
        PULSE_ENGINEER(Attribute.TECHNICAL,9,"Bobina calibrada","Inductor T-4: carga -8 ticks",ELECTRONICS_SPECIALIST),
        CELL_EFFICIENCY(Attribute.TECHNICAL,15,"Ciclo eficiente","Inductor T-4: una celda por activación",PULSE_ENGINEER),
        BOLT_CONTROL(Attribute.TECHNICAL,15,"Pulso sincronizado","TECH: +15% dentro de 6 ticks de carga completa",PULSE_ENGINEER),
        SIGNAL_READER(Attribute.INTELLIGENCE,4,"Interfaz neural","Cyberdeck: sondeo de nodos visibles por 2 RAM",null),
        SMART_LINK(Attribute.INTELLIGENCE,4,"Enlace inteligente","Habilita SMART con cyberdeck y manos",SIGNAL_READER),
        BUFFER(Attribute.INTELLIGENCE,4,"Buffer optimizado","+2 RAM máxima con cyberdeck",null),
        SMART_ACQUISITION(Attribute.INTELLIGENCE,9,"Adquisición neural","Fijación en 8 ticks en lugar de 16",SMART_LINK),
        NETWORK_MAPPING(Attribute.INTELLIGENCE,9,"Análisis de señales","+4 alcance de sondeo",SIGNAL_READER),
        PACKET_FILTER(Attribute.INTELLIGENCE,9,"Filtro de paquetes","Sondeo por 1 RAM",SIGNAL_READER),
        REBOOT(Attribute.INTELLIGENCE,9,"Reinicio de firmware","3 RAM: reduce 25% de recarga vigente",BUFFER),
        MEMORY_RECOVERY(Attribute.INTELLIGENCE,15,"Recuperación de memoria","RAM cada 6 s en vez de 10",REBOOT),
        FIRMWARE_CACHE(Attribute.INTELLIGENCE,15,"Caché de firmware","Reinicio cuesta 2 RAM",REBOOT),
        COMPOSURE(Attribute.COOL,4,"Autocontrol","2 s inmóvil: reduce un impacto físico 10%",null),
        AIM_DISCIPLINE(Attribute.COOL,4,"Disciplina de tiro","Concentración: equipo lateral y TECH +25% efecto",COMPOSURE),
        RECOVERY_NERVE(Attribute.COOL,9,"Sangre fría","Concentración: protección 15%",COMPOSURE),
        CONTROLLED_BREATH(Attribute.COOL,15,"Respiración controlada","Concentración tras 1 s inmóvil",RECOVERY_NERVE);
        public final Attribute attribute;public final int rank;public final String label,description;public final Talent prerequisite;
        Talent(Attribute a,int rank,String label,String description,Talent prerequisite){this.attribute=a;this.rank=rank;this.label=label;this.description=description;this.prerequisite=prerequisite;}
        String key(){return "talent_"+name();}
        public int cost(){return rank==20?2:1;}
    }
    public enum Result{OK,INVALID,OWNED,ATTRIBUTE,PREREQUISITE,NO_POINTS,MAXED,INACTIVE}
    private final ResidentStore s;private final ResidentEconomy e;
    public ResidentTalents(ResidentStore s,ResidentEconomy e){this.s=s;this.e=e;}
    public int level(UUID p){return PaperDomainAccess.level(e.xp(p));}
    public int attribute(UUID p,Attribute a){return BASE+s.get(p,a.key());}
    public boolean owned(UUID p,Talent t){return s.get(p,t.key())==1;}
    public int attributeSpent(UUID p){int n=0;for(var a:Attribute.values())n+=attribute(p,a)-BASE;return n;}
    public int perkSpent(UUID p){int n=0;for(var t:Talent.values())if(owned(p,t))n+=t.cost();return n;}
    public int attributePoints(UUID p){return Math.max(0,START+level(p)-1-attributeSpent(p));}
    public int perkPoints(UUID p){return Math.max(0,level(p)-perkSpent(p));}
    public boolean valid(UUID p){return e.intro(p)==ResidentEconomy.CLAIMED&&attributeSpent(p)<=START+level(p)-1&&perkSpent(p)<=level(p)&&Arrays.stream(Attribute.values()).allMatch(a->attribute(p,a)<=MAX);}
    public boolean has(UUID p,Talent t){return valid(p)&&owned(p,t)&&attribute(p,t.attribute)>=t.rank&&(t.prerequisite==null||has(p,t.prerequisite));}
    public Result raise(UUID p,Attribute a)throws IOException{
        synchronized(s){
            if(a==null)return Result.INVALID;if(!valid(p))return Result.INACTIVE;
            int n=attribute(p,a);if(n>=MAX)return Result.MAXED;if(attributePoints(p)==0)return Result.NO_POINTS;
            return s.transact(p,Map.of(a.key(),n-BASE),Map.of(a.key(),n-BASE+1),Map.of(),Map.of())?Result.OK:Result.INVALID;
        }
    }
    public Result check(UUID p,Talent t){
        if(t==null)return Result.INVALID;if(!valid(p))return Result.INACTIVE;if(owned(p,t))return Result.OWNED;
        if(attribute(p,t.attribute)<t.rank)return Result.ATTRIBUTE;
        if(t.prerequisite!=null&&!has(p,t.prerequisite))return Result.PREREQUISITE;
        return perkPoints(p)>=t.cost()?Result.OK:Result.NO_POINTS;
    }
    public Result unlock(UUID p,Talent t)throws IOException{
        synchronized(s){Result result=check(p,t);if(result!=Result.OK)return result;
            return s.transact(p,Map.of(t.key(),0),Map.of(t.key(),1),Map.of(),Map.of())?Result.OK:Result.INVALID;}
    }
    public int extraction(UUID p,int ticks,boolean electronic){
        return Math.max(20,ticks-(has(p,Talent.SALVAGE_PRO)?3:0)-(electronic&&has(p,Talent.ELECTRONICS_SPECIALIST)?5:0));
    }
    public int fabrication(UUID p,int ticks){return has(p,Talent.BENCH_CALIBRATION)?Math.max(20,(ticks*80+99)/100):ticks;}
    public double mobility(UUID p,boolean cargo,boolean sprint){
        return (cargo&&has(p,Talent.CARGO_RUNNER)?.04:0)+(sprint&&has(p,Talent.STREET_LEGS)?.08:0);
    }
    public int ramMax(UUID p){return 4+(attribute(p,Attribute.INTELLIGENCE)-3)/4+(has(p,Talent.BUFFER)?2:0);}
    public int ramInterval(UUID p){return has(p,Talent.MEMORY_RECOVERY)?120:200;}
}
