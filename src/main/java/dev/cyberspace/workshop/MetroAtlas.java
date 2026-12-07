package dev.cyberspace.workshop;

import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Canonical public atlas: describes only implemented services, not speculative reward sources. */
final class MetroAtlas {
    record District(String id,String name,BlockPos pos,String lore,String people,String play,String access){}
    static final List<District> ALL=List.of(
        new District("RESIDENTIAL","Los Bloques",MetroLife.SPAWN,"Megacomplejo de antiguos trabajadores del corredor; el alquiler sostiene la vivienda.","Lena, Omar, Kira.","24 viviendas, raciones y agua según existencias, asistencia, encargos de armas.","Atrio, escaleras y dos conductos verticales; refugio civil."),
        new District("CLINIC","Bajo Puente",MetroDistrict.p(-288,-160),"Refugio reconvertido en vivienda de emergencia y clínica de barrio.","Mina e Iris Vega.","4 viviendas y banco C01 satélite: implantes, práctica de matasanos y tratamiento consentido; stock único.","Pasajes al oeste del acueducto. Sin acceso clínico fuera del turno."),
        new District("EXCHANGE","Calderas",MetroDistrict.p(-352,96),"Mercado de productores de subsistencia; los cargadores redistribuyen material hacia la industria.","Tess, Luma, Simón, Bastián; patrulla Militech.","Comercio, flete oeste, reparto de raciones desde Ivo, comidas de tres trabajadores, escasez en el turno y robo del stock local; CH T1.","Puestos y cruces de carga; no se puede atravesar todos los recintos."),
        new District("SUMP","Sumidero",MetroDistrict.p(-288,352),"Demolición y depósitos de residuos bajo las antiguas instalaciones.","Vico e Inez en el desguace cercano; Militech.","CH y EL T1 de lotes de demolición, patio de desmontaje T2 y ocho bastidores de capital finitos en el desguace sur; saqueo nocturno de CH local.","Patios cercados y cámaras bajas; T2 exige N6/R2 y martillo; stock finito, recepción física de lotes importados."),
        new District("SORTING","Cámara de Clasificación",MetroSorting.DESK,"Instalación de recuperación clausurada tras fallar la trituradora y su aislamiento.","Vesta, Uma; Nadir tras apertura.","Cuatro oficios rehabilitan el banco; tratamiento de materiales T2 contaminados y selección. No genera material bruto.","Portón físico y turno de atención; R2/N6 y martillo T2 para tratar lotes."),
        new District("WASTE","Vertedero de Escorias",MetroDistrict.p(32,416),"El corredor descarga metal que todavía puede volver a la producción.","Fenn.","CH T1/T2 para herramientas, mantenimiento y armamento; T1 de demolición comprada y T2 por manifiesto. No es fuente de alimentos.","Cercas y pilas de residuos; no construir ni romper a voluntad."),
        new District("WORKS","Fundición Este",MetroDistrict.p(352,288),"Antigua industria pesada que sigue recibiendo repuestos pese al cierre de líneas.","Rhea (recepción), Bram (fabricación), Eda (comedor); Taro atiende el núcleo.","Fletes y repuestos alimentan almacén local de CH/EL. Bram fabrica kits, los vende y despacha repuestos para Bombeo; Eda recibe raciones por reparto. Dos trabajadores consumen raciones en sus descansos; fabricación genera residuos T1 locales.","Corredores de carga y conexión hacia Patio de Agujas."),
        new District("DOCKS","Puerto Seco",MetroDistrict.p(480,32),"Almacenes y viviendas de estibadores cerca de los accesos de Militech.","Dax, León, Ciro (aduana), Nara (recepción), Milo (comedor) y Oren (Agujas).","4 viviendas, EL T1/T2, aduana de lotes avanzados, flete este, ocho bastidores finitos al sur, comedor abastecido desde Ivo y depósito de EL T1 local susceptible de robo.","Recintos ferroviarios, almacenes y accesos diferenciados."),
        new District("CORPORATE","Cordón Corporativo",MetroDistrict.p(288,-160),"Infraestructura empresarial retirada tras la crisis. El control de equipos útiles sigue siendo estratégico.","Noa en equipos retirados; Militech controla el exterior.","EL T1/T2 en transformadores (stock avanzado y reposición por flete) y ocho bastidores finitos al sureste.","Portones y recintos eléctricos; no hay libre acceso al exterior."),
        new District("RESERVOIR","Reservorio",MetroDistrict.p(32,-160),"Agua escasa y redes deterioradas abastecen al distrito.","Sira y Niko en bombeo.","Turno de agua, alertas por escasez, mantenimiento de bomba, CH/EL T1 generados por mantenimiento; no brota agua infinita.","Acueducto separa barrios; cruces físicos y conductos de servicio."),
        new District("CORE","Núcleo histórico",MetroDistrict.p(48,96),"La antigua calle obrera sobrevivió al colapso y conserva la primera red cívica.","Mara, Nela, Taro, Ivo, Vera, Sima, Lio, Rook, Ada; Bronce, Selene y sus organizaciones.","Introducción, encargos, taller, comercio, clínica C01, comida, alcantarillas, agricultura, reputación, Folio 17 y T3 de frontera.","Cruces del antiguo muro; zonas de facciones con permisos reales."),
        new District("INTERCHANGE","Intercambiador del Acueducto",MetroFreight.Route.WEST.inspect,"Los puentes conservan el control del agua y del tránsito de carga.","Control industrial por terminal.","Báscula de flete occidental y control de obras occidental; atajo de mantenimiento oeste explorable.","Tres cruces por el acueducto; no teletransporte."),
        new District("SWITCHYARD","Patio de Agujas",MetroFreight.Route.EAST.inspect,"Patio ferroviario detenido donde se pesan los manifiestos que van a Fundición y a obras.","Oren.","Control de flete este y de paquetes de construcción. No hay transporte ferroviario de pasajeros todavía.","Vagones estacionarios, vías, andenes y corredores peatonales."),
        new District("GALLERY","Galería de Regulación",MetroMicrozones.SURVEY,"Depósito clausurado tras la avería hidráulica; recuperación comunitaria.","Lázaro, Rita, Gael; Elena atiende tras la apertura.","Inspección, transporte de repuesto y reparación por tres oficios. Después, reserva local de agua abastecida por repartos.","Portón físico cerrado hasta rehabilitar la instalación."),
        new District("PUMP","Planta de Bombeo",MetroUtility.PUMP,"Tanques y válvulas conservan una red hidráulica al límite.","Niko.","Logística desde Fundición al llegar a desgaste 6; el mecánico R2 consume el repuesto local al alcanzar el límite. Agua de emergencia por turno.","Acceso a consola en la planta; sin fuente de agua gratis."),
        new District("VENT_COURT","Patio de Ventilación",MetroDistrict.p(-96,-96),"Vecindad de antiguos empleados de mantenimiento junto al megacomplejo; patio abierto de ventilación.","Tania (administración).","8 viviendas de alquiler con almacenamiento privado y acceso por escalera; sin extracción ni comercio inventado.","Galerías, dos plantas y patio común."),
        new District("CUSTOMS_YARD","Patio de Aduana",MetroDistrict.p(544,96),"Los cargamentos exteriores quedan retenidos entre Militech y los almacenes del corredor.","Militech en control exterior; Ciro despacha en Puerto Seco.","Paso físico por recintos de contenedores y conexión a la aduana de mercancías; sin salida al exterior.","Portones de carga y corredor peatonal; no teletransporte."),
        new District("RELAY","Paso oriental",MetroCollective.TERMINAL,"Conducto industrial colapsado tras el abandono de la línea de servicio.","Inez, Noa, León y Oren en sus instalaciones; especialistas de jugadores.","Obra pública tras Folio 17: bastidores finitos, lotes, transporte y montaje por tramos. Restablece la alimentación hidráulica auxiliar de todo el distrito.","La superficie permanece transitable; la obra no elimina todos los límites de la ciudad.")
    );
    static District byId(String key){return ALL.stream().filter(d->d.id.equalsIgnoreCase(key)).findFirst().orElse(null);}
    static String description(String id){var d=byId(id);return d==null?"Sector del distrito.":d.lore+" "+d.people+" "+d.play+" "+d.access;}
    static int execute(ServerPlayer p,String key){
        if(key==null||key.isBlank()){
            p.sendSystemMessage(Component.literal("ATLAS DEL DISTRITO · /district metro district <id>"));
            for(var d:ALL)p.sendSystemMessage(Component.literal(d.id.toLowerCase(Locale.ROOT)+" · "+d.name+" · "+d.pos.toShortString()));
            return 1;
        }
        var d=byId(key);if(d==null){p.sendSystemMessage(Component.literal("Sector desconocido. Consulta /district metro district."));return 0;}
        p.sendSystemMessage(Component.literal(d.name+" · "+d.pos.toShortString()+"\n"+description(d.id)));return 1;
    }
}
