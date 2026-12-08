package dev.cyberspace.workshop;

import java.util.List;
import net.minecraft.core.BlockPos;

/** Named residents with staggered three-stop daily routines; no automatic goods or wage generation. */
final class MetroPopulation {
    record Routine(String key,BlockPos social,int leave,int visit,int returnAt,String detail){
        Routine{if(key==null||social==null||leave<0||visit<=leave||returnAt<=visit||returnAt>=WorkshopLedger.DAY)throw new IllegalArgumentException("Invalid civilian schedule");}
        BlockPos target(MetroLife.Employee e,long now){
            long t=now%WorkshopLedger.DAY;
            return t<leave||t>=returnAt?e.rest():t<visit?e.station():social;
        }
        String activity(long now){long t=now%WorkshopLedger.DAY;return t<leave||t>=returnAt?"Descanso":t<visit?"Actividad habitual":"Paseo / encuentro";}
    }
    private static BlockPos p(int x,int z){return MetroDistrict.p(x,z);}
    static final List<Routine> ALL=List.of(
        new Routine("CIV_LB_1",p(-163,-19),2200,11600,16400,"Los apartamentos de arriba son privados. El atrio de abajo sigue siendo de todos."),
        new Routine("CIV_LB_2",p(-157,-18),3400,13100,17200,"Omar atiende según las existencias. No hay agua gratis aunque vivamos en el edificio."),
        new Routine("CIV_COURT",p(-93,-80),1800,12400,16800,"El patio da ventilación a las viviendas. Tania registra las rentas, no los comerciantes."),
        new Routine("CIV_CLINIC",p(-291,-143),2900,10500,15800,"En Bajo Puente las consultas dependen del banco clínico C01. Iris no instala implantes sin autorización."),
        new Routine("CIV_CAL",p(-354,79),1200,9400,15100,"El mercado recibe material recuperado y los patios expiden carga a Fundición."),
        new Routine("CIV_SUMP",p(-291,368),800,10500,15700,"Las piezas útiles y los bastidores certificados son cosas distintas. No todo vuelve a aparecer."),
        new Routine("CIV_WASTE",p(29,431),1600,11300,16600,"Si el lote avanzado no llega, la chatarra compacta se termina. Fenn controla la clasificación."),
        new Routine("CIV_CORP",p(285,-176),2600,12100,17600,"La estación conserva equipamiento retirado; la frontera de Militech no es un acceso público."),
        new Routine("CIV_FOUNDRY",p(349,274),1400,10400,16000,"Bram fabrica repuestos con material de almacén. La planta no funciona sin ese suministro."),
        new Routine("CIV_DOCK",p(477,16),1000,10900,16600,"Entre turnos descansamos cerca de los almacenes. Los manifiestos de Ciro deben llegar a su barrio."),
        new Routine("SORTING_YARD",p(-371,354),2000,11400,17100,"Entre turnos me reúno en el refugio del patio. La clasificación no genera materia prima."),
        new Routine("SUBSTATION_YARD",p(432,-169),3100,12700,18200,"Vigilo los equipos externos. El patio es público, el banco necesita calibración."),
        new Routine("TRIAGE_CIVIL",p(-273,-80),2300,10800,16200,"El refugio conserva asientos para los desplazados. La sala de atención sólo funciona con suministros y personal."),
        new Routine("NIGHT_CIVIL",p(-238,-7),4100,15200,21900,"Los talleres de esta calle no tienen todos el mismo turno. Al anochecer se reúne gente que trabaja en el otro horario.")
    );
    static Routine byKey(String key){return ALL.stream().filter(r->r.key.equals(key)).findFirst().orElse(null);}
}
