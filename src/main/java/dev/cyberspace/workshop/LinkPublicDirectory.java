package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.List;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/** Public addresses only. No discovery, private coordinates, chunk loads or transactions. */
final class LinkPublicDirectory {
    private LinkPublicDirectory(){}
    static final String PREFIX="directory:";
    private static final List<LinkPersonalData.Contact> PUBLIC=List.of(
        LinkPersonalData.Contact.MARA,LinkPersonalData.Contact.NELA,LinkPersonalData.Contact.TARO,
        LinkPersonalData.Contact.IVO,LinkPersonalData.Contact.VERA);
    private static String description(LinkPersonalData.Contact c){
        return switch(c){
            case MARA->"Crisis industriales y alimentarias, limpieza tras incidentes e intervenciones prioritarias. Cupo extraordinario. Militech protege civiles; sólo objetivos autorizados. Un buen primer contacto.";
            case NELA->"Compra y venta de materiales, limpieza comercial y recogida o devolución de cargas.";
            case TARO->"Entrega de transporte, pedidos profesionales, fabricación personal, equipamiento y suministros.";
            case IVO->"Comedor comunitario: raciones subvencionadas para vecinos; agua y platos según existencias.";
            case VERA->"Recepción y consulta de unidades de vivienda.";
            default->throw new IllegalArgumentException("Not a public address");
        };
    }
    static LinkMissionGuide.Objective resolve(WorkshopLedger l,String id){
        if(id==null||!id.startsWith(PREFIX)||!l.mapBound())return null;
        if(l.metroEnabled()){var metro=MetroDistrict.objective(id);if(metro!=null)return metro;var life=MetroLife.objective(id);if(life!=null)return life;}
        if(l.urbanEnabled()){var urban=UrbanDistrict.objective(id);if(urban!=null)return urban;var event=UrbanEvents.objective(l,id);if(event!=null)return event;}
        if(id.equals(PREFIX+"CLINIC")){
            var station=l.clinicStation();
            return station==null?null:new LinkMissionGuide.Objective(id,"Clínica · C01","Estación clínica · confirma servicio y stock",station,-1,"");
        }
        if(id.equals(PREFIX+"SEWER")&&l.sewerEnabled())return new LinkMissionGuide.Objective(id,"U01 · Alcantarillado","Entrada por escalera del desguace; recuperación subterránea",SewerZone.ENTRY,-1,"");
        if(id.equals(PREFIX+"BIOFOOD")&&l.bioFood())return new LinkMissionGuide.Objective(id,"B01 · Reserva industrial","Biocultivo del comedor en caso de escasez",BioFoodService.APPROACH,-1,"");
        if(id.equals(PREFIX+"CHEMICAL"))return new LinkMissionGuide.Objective(id,"Quimiobarones · Q01","Consumibles de esfuerzo · consulta a Dra. Selene Voss",ChemicalService.OPERATOR,-1,"");
        if(id.equals(PREFIX+"SALVAGE"))return new LinkMissionGuide.Objective(id,"Chatarreros · S02","Intercambio de material clasificado · consulta a Bronce",SalvageService.OPERATOR,-1,"");
        if(id.equals(PREFIX+"RECOVERY")){
            var target=WorkerCycle.Layout.district().depot();
            return new LinkMissionGuide.Objective(id,"Depósito de recuperación","Zona pública de recuperación · sigue señalización de nodos",target,-1,"");
        }
        var c=LinkPersonalData.Contact.parse(id.substring(PREFIX.length()));
        if(c==null||!PUBLIC.contains(c)||!id.equals(PREFIX+c.name()))return null;
        var target=LinkContactGuide.station(l,c);
        return target==null?null:new LinkMissionGuide.Objective(id,c.occupation+" · "+c.label,
            "Puesto público · confirma atención al llegar",target,-1,"");
    }
    static Map<LinkPersonalData.Contact,String> status(ServerLevel level,WorkshopLedger l){
        var result=new EnumMap<LinkPersonalData.Contact,String>(LinkPersonalData.Contact.class);
        if(!l.mapBound())return result;
        // Single bounded census for the five public addresses. Do not request tickets.
        var workers=new EnumMap<WorkerNpc.Role,WorkerNpc>(WorkerNpc.Role.class);
        var duplicates=java.util.EnumSet.noneOf(WorkerNpc.Role.class);
        for(var worker:WorkerCycle.inhabitants(level,l))if(workers.putIfAbsent(worker.role(),worker)!=null)duplicates.add(worker.role());
        for(var role:duplicates)workers.remove(role);
        for(var c:PUBLIC){
            var station=LinkContactGuide.station(l,c);
            if(station==null||!level.hasChunkAt(station)){result.put(c,"Sin información en vivo");continue;}
            if(!l.workHours()){result.put(c,"Fuera del horario de atención");continue;}
            var worker=workers.get(WorkerNpc.Role.valueOf(c.name()));
            if(!WorkerCycle.stationPresent(level,WorkerCycle.Layout.district(),WorkerNpc.Role.valueOf(c.name()))){
                result.put(c,"Puesto sin infraestructura confirmada");continue;
            }
            boolean open=WorkerCycle.at(worker,station)&&!worker.panicked(l.activeTicks());
            result.put(c,open?"Atención disponible al consultar":"Sin atención confirmada");
        }
        return result;
    }
    static List<LinkPhoneView.Row> rows(WorkshopLedger l,double x,double z,String tracking,Map<LinkPersonalData.Contact,String> status){
        var result=new ArrayList<LinkPhoneView.Row>();
        for(var c:PUBLIC){
            var o=resolve(l,PREFIX+c.name());if(o==null)continue;
            String state=status.getOrDefault(c,l.workHours()?"Confirma atención al llegar":"Fuera del horario de atención");
            result.add(new LinkPhoneView.Row(o.id(),"public",o.title(),state+" · "+LinkTracking.detail(o,x,z),
                description(c)+(c==LinkPersonalData.Contact.IVO?" Raciones: "+l.rations()+"; sustrato: "+l.ingredients()+(l.bioFood()?"; proteína: "+l.protein()+"; pizza: "+l.menuStock(MenuFood.PIZZA)+"; fresco: "+l.menuStock(MenuFood.FRESH):"")+"; pedidos vecinales pendientes: "+l.mealDemand()+"; residentes atendidos: "+l.residentMealsServed()+"/"+l.residentMealTarget()+"; residentes con hambre atrasada: "+l.residentMissed()+"; sustrato en almacén: "+l.community.depot()+"; carga en reparto: "+l.community.cargo()+".":"")+" Dirección: "+o.target().toShortString()+". Visita personalmente para establecer contacto. No reserva servicios.",
                false,false,o.id().equals(tracking)?"TRACKED":""));
        }
        return List.copyOf(result);
    }
    static List<LinkPhoneView.Row> extraRows(ServerLevel level,WorkshopLedger l,java.util.UUID owner,double x,double y,double z,String tracking){
        var result=new ArrayList<LinkPhoneView.Row>();
        var clinic=resolve(l,PREFIX+"CLINIC");
        if(clinic!=null){
            var pos=clinic.target();
            String status=!level.hasChunkAt(pos)?"Sin información en vivo":
                !level.getBlockState(pos).is(Blocks.SMITHING_TABLE)?"Estación no habilitada":
                l.workHours()?"Horario de atención · confirma existencias":"Fuera del horario de atención";
            result.add(extra(clinic,status,"Instalación y retirada de implantes de la clínica piloto. La disponibilidad depende del stock, capacidad, rango y créditos. Formación: fabrica brazo básico y óptica recuperada usando materiales propios en el banco C01. Atención a terceros exige acreditación o autorización de operador y consentimiento expreso.",x,y,z,tracking));
        }
        var recovery=resolve(l,PREFIX+"RECOVERY");
        if(recovery!=null){
            int intact=0,depleted=0,unknown=0;
            var recoveryMarkers=new ArrayList<>(DistrictMap.markers());if(l.metroEnabled())recoveryMarkers.addAll(MetroDistrict.markers());
            for(var marker:recoveryMarkers){
                if(!(marker.replacement() instanceof RecoveryNodeBlock))continue;
                if(!level.hasChunkAt(marker.pos())){unknown++;continue;}
                var state=level.getBlockState(marker.pos());
                if(!state.is(marker.replacement()))continue;
                if(state.getValue(RecoveryNodeBlock.DEPLETED))depleted++;else intact++;
            }
            result.add(extra(recovery,"Nodos sin agotar: "+intact+" · agotados: "+depleted+(unknown>0?" · sin señal: "+unknown:""),
                "N1/R1: chatarra suelta a mano y componentes con llave T1. N6/R2: martillo T2 para residuos compactos; espátula T2 para guano. N15/R3: cizalla de chatarra, extractor de circuitos, barrena sellada para sustrato. Consulta /district resources.",x,y,z,tracking));
        }
        var salvage=resolve(l,PREFIX+"SALVAGE");
        if(salvage!=null){
            boolean known=level.hasChunkAt(SalvageService.OPERATOR);String status=!known?"Sin información en vivo":!SalvageService.physical(level)?"Puesto no habilitado":!DistrictFactions.enabled(level)?"Organizaciones inactivas":!l.salvageHours()?"Atención por la tarde":DistrictFactions.salvageOperator(level)==null?"Bronce aún no está en el puesto":!l.salvageEligible(owner)?"Acceso comercial denegado":"Atención disponible al consultar";
            result.add(extra(salvage,status,"Intercambio voluntario de chatarra y componentes. Chatarra registrada: "+l.salvageRaw()+"/12; componentes: "+l.salvageElectronics()+"/4. Tu afinidad: "+l.affinity.score(owner,FactionAffinity.Faction.CHATARREROS)+"/100. S03: pacto colectivo y luego aliado o N15 y 12 encargos Mara; aliado evita ataques, no la competencia por material. Afiliación en Mara.",x,y,z,tracking));
        }
        var chemical=resolve(l,PREFIX+"CHEMICAL");
        if(chemical!=null){
            String status=!level.hasChunkAt(ChemicalService.OPERATOR)?"Sin información en vivo":!ChemicalService.physical(level)?"Puesto no habilitado":!DistrictFactions.enabled(level)?"Organizaciones inactivas":!l.chemicalHours()?"Atención por la mañana":DistrictFactions.chemicalOperator(level)==null?"Dra. Selene Voss aún no está en el puesto":!l.chemicalEligible(owner)?"Acceso comercial denegado":"Atención disponible al consultar";
            result.add(extra(chemical,status,"Consumible ficticio de esfuerzo. Existencias: "+l.chemicalStock()+"/6; insumos: "+l.chemicalRaw()+"/12. Favores distintos: "+l.chemicalFavors(owner)+"/2; calibración "+l.chemicalCalibration()+"/12. Afinidad: "+l.affinity.score(owner,FactionAffinity.Faction.QUIMIOBARONES)+"/100. Q03: pacto colectivo y luego aliado o N15 y 12 encargos Mara; fauna hostil y agua tóxica. Afiliación voluntaria en Mara.",x,y,z,tracking));
        }
        var bio=resolve(l,PREFIX+"BIOFOOD");
        if(bio!=null){long left=l.cultureRemaining(0);String status=!level.hasChunkAt(BioFoodService.APPROACH)?"Sin información en vivo":left<0?"En reserva":left==0?"Lote listo para Ivo":"Producción industrial: "+((left+19)/20)+" s activos";result.add(extra(bio,status,"Solo se activa ante escasez real, sin carne por procesar. Consume 2 sustratos, agua y 4 cr de energía. Elabora cuatro porciones base para el comedor; no es una cosecha libre.",x,y,z,tracking));}
        var sewer=resolve(l,PREFIX+"SEWER");
        if(sewer!=null)result.add(extra(sewer,SewerZone.present(level)?"Acceso físico por escalera":"Sin acceso confirmado","Galería de residuos: "+l.sewerWaste(false)+" CH y "+l.sewerWaste(true)+" CO acumulados. El taller y los servicios generan desechos; sin producción no hay reposición. Residuos orgánicos: "+l.sewerEcology.organic()+"/12; ratas registradas: "+l.sewerEcology.count()+"/"+SewerEcology.NORMAL_LIMIT+"; heces T1: "+l.wild.count(WildPatches.Kind.DUNG)+"/10; guano "+l.wild.count(WildPatches.Kind.GUANO)+"/6; murciélagos "+l.batColony.count()+"/6. N6/R2 y espátula para guano o martillo para chatarra y componentes. Entrega cuerpos o carne a Ivo. "+(l.agriculture.enabled()?"U02: agua estancada, purificadora (4 cr), trigo, remolacha, laboratorio y molino. ":"")+" Baja por la escalera; sin combate de facciones.",x,y,z,tracking));
        var player=level.getServer().getPlayerList().getPlayer(owner);
        var starter=player==null?null:StarterGuide.resolve(l,owner,player.getInventory(),36);
        if(starter!=null)result.add(StarterGuide.row(starter,x,y,z,tracking));
        var home=LinkTracking.personalHome(l,owner,"home:own");
        if(home!=null)result.add(extra(home,HousingService.leaseText(l,owner),"Accede a tu cama y stash desde la entrada de tu unidad. Usa la circulación existente del edificio; no hay teletransporte.",x,y,z,tracking));
        result.addAll(UrbanDistrict.directory(l,x,y,z,tracking));result.addAll(MetroDistrict.directory(l,x,y,z,tracking));result.addAll(MetroLife.directory(l,x,y,z,tracking));result.addAll(UrbanEvents.directory(l,x,y,z,tracking));
        return List.copyOf(result);
    }
    private static LinkPhoneView.Row extra(LinkMissionGuide.Objective o,String status,String body,double x,double y,double z,String tracking){
        return new LinkPhoneView.Row(o.id(),"place",o.title(),status+" · "+LinkTracking.detail3d(o,x,y,z),
            body+" Dirección: "+o.target().toShortString()+".",false,false,o.id().equals(tracking)?"TRACKED":"");
    }
}
