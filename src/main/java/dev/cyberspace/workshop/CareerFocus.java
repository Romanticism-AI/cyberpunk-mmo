package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.Container;

/** One permanent profession; ordinary survival and civilian tasks stay accessible. */
final class CareerFocus {
    private CareerFocus(){}
    static WorkshopLedger.Profession parse(String id){
        if(id==null||!id.startsWith("focus_")||id.equals("focus_free"))return null;
        try{return WorkshopLedger.Profession.valueOf(id.substring(6));}catch(IllegalArgumentException ex){return null;}
    }
    static boolean action(String id){return parse(id)!=null;}
    static List<FixerNet.Row> rows(WorkshopLedger l,UUID id){
        var out=new ArrayList<FixerNet.Row>();var selected=l.welcome.focus(id);
        for(var skill:WorkshopLedger.Profession.values()){
            boolean active=skill==selected;
            out.add(FixerDesk.row("focus_"+skill.name(),"focus:"+skill.name(),ProfessionCatalog.Job.valueOf(skill.name()).label+(active?" · elegida":""),summary(l,id,skill)+" Elección definitiva: solo este oficio gana XP profesional, rangos y talentos.",active?"Elegida":selected==null?"Especializar":"Bloqueada",selected==null));
        }
        return List.copyOf(out);
    }
    static String summary(WorkshopLedger l,UUID id,WorkshopLedger.Profession skill){
        var p=l.profession(id,skill);int rank=p.level(),level=DistrictTalents.level(l,id);
        String next=switch(skill){
            case RECOVERY->rank<2?"R2: uniforme con Mara, y herramientas T2 desde N6.":level<6?"Alcanza N6 para herramientas y depósitos T2.":rank<3?"R3: limpieza de incidentes y herramientas T3 desde N15.":level<15?"N15: herramientas T3; frontera tras pacto colectivo y mérito o alianza.":"Explora depósitos T3 solo con permiso y herramienta correcta.";
            case LOGISTICS->rank<2?"R2: uniforme y talento de capacidad.":rank<3?"R3: transporte de cinco unidades antes de talentos.":"Amplía capacidad, encadena abastecimiento y ahorra para equipo.";
            case MECHANIC->rank<2?"R2: uniforme y talento de preparación.":rank<3?"R3: pedidos de hasta dos kits.":"Optimiza banco y comisiones cuando exista demanda.";
            case COOK->rank<2?"R2: talento para pizza; N6 para despiece T2.":rank<3?"R3: pedidos de cuatro raciones.":"R4: plato fresco con talentos; atiende escasez y recetas.";
            case CHEMIST->!l.alchemistTrained(id)?"Acreditación: dos prácticas U02 o dos favores distintos Q01.":rank<2?"R2: cultivos reforzados y talentos.":"Q01: preparación según calibración; U02: sueros y cultivo.";
            case RIPPERDOC->l.clinicalPractice(id)<2?"C01: dos prácticas distintas de fabricación, con materiales propios.":"Atiende pacientes reales con consentimiento; Iris compra producción básica y Trauma Team remunera preparación de paquetes si hay demanda. R4 y talento amplían catálogo.";
            case TRADER->rank<2?"Pedidos de Nela por escasez real; R2: chaleco con Mara y talento comercial.":"Pedidos de Nela y R4: lotes de tres con talentos; vende recursos originales, no reventas.";
        };
        return ProfessionCatalog.Job.valueOf(skill.name()).label+" · R"+rank+"/5 · "+p.xp()+" XP"+(rank<5?" / "+p.nextThreshold():"")+" · "+next;
    }
    private static LinkMissionGuide.Objective goal(String title,String detail,net.minecraft.core.BlockPos target){
        return new LinkMissionGuide.Objective(StarterGuide.ID,"Carrera · "+title,detail,target,-1,"");
    }
    private static boolean holds(Container inv,int slots,RecoveryTiers.Tool tool){
        for(int i=0;i<DistrictInventory.usable(inv,slots);i++){var s=inv.getItem(i);if(s.is(tool.item())&&s.getDamageValue()<s.getMaxDamage())return true;}return false;
    }
    static LinkMissionGuide.Objective practice(WorkshopLedger l,UUID id,Container inv,int slots,WorkshopLedger.Profession skill){
        if(!l.specialist(id,skill)||inv==null||slots<1||slots>inv.getContainerSize())return null;
        var g=WorkerCycle.Layout.district();int rank=l.profession(id,skill).level(),level=DistrictTalents.level(l,id);
        if(l.workHours()&&rank>=2&&!l.uniformClaimed(id,skill)&&(switch(skill){case RECOVERY,LOGISTICS,MECHANIC,TRADER->true;default->false;}))
            return goal("Reconocimiento profesional","Reclama tu uniforme R2 con Mara si tienes espacio. Una sola entrega.",g.fixer());
        return switch(skill){
            case RECOVERY->{
                if(ResourceAccess.extract(level,rank,3)&&l.danger.installed()){
                    if(DangerZones.entryAllowed(l,id,DangerZones.Zone.YARD)&&(holds(inv,slots,RecoveryTiers.Tool.DRILL)&&l.danger.stock(DangerZones.Deposit.SCRAP)>0||holds(inv,slots,RecoveryTiers.Tool.CIRCUIT)&&l.danger.stock(DangerZones.Deposit.COMPONENTS)>0))
                        yield goal("Desguace S03","Entra con permiso vigente y herramienta T3. Depósitos compartidos; prepara agua, equipo y ruta de salida.",DangerZones.YARD_EXIT);
                    if(DangerZones.entryAllowed(l,id,DangerZones.Zone.DEEP)&&holds(inv,slots,RecoveryTiers.Tool.CORER)&&l.danger.stock(DangerZones.Deposit.SUBSTRATE)>0)
                        yield goal("Profundidad Q03","Desciende por U01 y accede solo con permiso. Sustrato T3 con barrena sellada.",SewerZone.APPROACH);
                    for(var t:new RecoveryTiers.Tool[]{RecoveryTiers.Tool.DRILL,RecoveryTiers.Tool.CIRCUIT,RecoveryTiers.Tool.CORER})
                        if(!holds(inv,slots,t)&&RecoveryTiers.canMake(l,id,inv,slots,t))yield goal("Herramienta T3","Fabrica "+t.label+" con Taro; requiere insumos avanzados.",g.mechanic());
                }
                if(ResourceAccess.extract(level,rank,2)&&l.sewerEnabled()){
                    if(holds(inv,slots,RecoveryTiers.Tool.CUTTER)&&(l.sewerWaste(false)>0||l.sewerWaste(true)>0))
                        yield goal("Recuperación U01","Usa martillo T2 en residuos acumulados bajo la calle. No hay reposición sin actividad industrial.",SewerZone.APPROACH);
                    if(!holds(inv,slots,RecoveryTiers.Tool.CUTTER)&&RecoveryTiers.canMake(l,id,inv,slots,RecoveryTiers.Tool.CUTTER))
                        yield goal("Herramienta T2","Fabrica martillo de precisión con Taro.",g.mechanic());
                }
                if(holds(inv,slots,RecoveryTiers.Tool.WRENCH))yield goal("Componentes T1","Recupera componentes con llave. Alterna con chatarra según agotamiento de nodos.",g.collect());
                if(RecoveryTiers.canMake(l,id,inv,slots,RecoveryTiers.Tool.WRENCH))yield goal("Llave T1","Fabrica una llave de desmontaje con Taro usando 2 CH.",g.mechanic());
                yield goal("Chatarra T1","Extrae chatarra a mano; conserva material para herramientas.",LinkMissionGuide.starterScrap(g));
            }
            case COOK->{
                if(l.workHours()&&(InventoryOps.count(inv,slots,WorkshopContent.RAT_CARCASS.get())>0||InventoryOps.count(inv,slots,WorkshopContent.SEWER_MEAT.get())>0||InventoryOps.count(inv,slots,WorkshopContent.BAT_CARCASS.get())>0))
                    yield goal("Preparación de comida","Consulta con Ivo despiece y cocina de tus provisiones. No necesitas un pedido para preparar comida personal.",g.food());
                if(l.workHours()&&InventoryOps.count(inv,slots,WorkshopContent.BUTCHER_KNIFE.get())==0&&l.canPersonalFood(id,inv,slots,WorkshopLedger.PersonalFood.KNIFE))
                    yield goal("Cuchillo","Monta tu cuchillo con Ivo antes de despiezar.",g.food());
                if(l.sewerEnabled())yield goal("Provisiones U01","Consigue cuerpos de rata; prepara carne con Ivo. Cazar no sustituye la XP de cocina.",SewerZone.APPROACH);
                yield null;
            }
            case CHEMIST->l.agriculture.enabled()?goal("Laboratorio U02",!l.alchemistTrained(id)?"Aprende a filtrar agua y preparar tu primer suero con insumos reales. Necesitas una botella y créditos para el tratamiento.":"Cultiva, trata agua y prepara sueros; consulta Q01 si prefieres pedidos de celdas.",SewerZone.APPROACH):null;
            case RIPPERDOC->l.clinicStation()==null?null:goal("Clínica C01",l.clinicalPractice(id)<2?"Fabrica brazo básico y óptica recuperada; cada práctica utiliza 2 CH y 1 componente propios.":"Busca pacientes que soliciten tratamiento y otorguen consentimiento, o consulta los encargos financiados de Iris y Keira. No se generan pacientes ficticios.",DistrictMap.CLINIC_OPERATOR);
            case TRADER->{
                if(l.workHours()&&(l.tradeCheck(id,inv,slots,WorkshopContent.SCRAP.get(),false,1)==WorkshopLedger.Trade.SOLD||l.tradeCheck(id,inv,slots,WorkshopContent.ELECTRONICS.get(),false,1)==WorkshopLedger.Trade.SOLD))
                    yield goal("Mercado","Vende materiales a Nela. Solo los recursos de origen recuperado aportan XP comercial.",g.merchant());
                yield goal("Abastecimiento comercial","Consigue materiales originales para vender cuando haya demanda y fondos.",LinkMissionGuide.starterScrap(g));
            }
            case LOGISTICS,MECHANIC->null; // No fictitious jobs or XP when a real service is not available.
        };
    }
}
