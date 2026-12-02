package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Read-only career view of currently live progression; never awards XP. */
final class CareerGuide {
    private CareerGuide(){}
    static List<LinkPhoneView.Row> treeRows(WorkshopLedger l,UUID id){
        var result=new ArrayList<LinkPhoneView.Row>(rows(l,id));if(!l.mapBound())return List.of();
        for(var n:ProfessionalTalents.Node.values()){
            String status=l.professionalTalents.status(l,id,n);
            String needs=n.needs.isEmpty()?"Raíz independiente":n.needs.stream().map(v->v.label).collect(java.util.stream.Collectors.joining(" + "));
            result.add(new LinkPhoneView.Row(n.name(),"talent:"+n.profession.name(),n.label,"N"+n.rank+" · "+(status.equals("OWNED")?"Aprendido":status.equals("UNLOCK")?"Disponible":"Bloqueado")+" · Puntos: "+l.professionalTalents.points(l,id,n.profession),n.description+"\nRequisitos: "+needs+". Cada nodo cuesta un punto de esta profesión.",false,false,status));
        }
        return List.copyOf(result);
    }
    static List<LinkPhoneView.Row> rows(WorkshopLedger l,UUID id){
        if(!l.mapBound())return List.of();
        var rows=new ArrayList<LinkPhoneView.Row>();
        for(var skill:WorkshopLedger.Profession.values()){
            var job=ProfessionCatalog.Job.valueOf(skill.name());
            var p=l.profession(id,skill);int level=p.level();
            if(skill==WorkshopLedger.Profession.TRADER){
                rows.add(new LinkPhoneView.Row(skill.name(),"career",job.label,ProfessionCatalog.rank(level)+" · N"+level+"/5 · "+p.xp()+" XP","Vende recursos originales: cuerpos, carne, harina o bioproteína. No XP por comprar/revender artículos del comercio. Talentos: margen mayorista, lotes y mejor XP. N2: chaleco comercial con Mara. Sin implante específico habilitado. XP diaria restante: "+p.remainingToday(l.activeTicks()/WorkshopLedger.DAY),false,false,level>=2&&!l.uniformClaimed(id,skill)?"CLAIMABLE":""));continue;
            }
            if(skill==WorkshopLedger.Profession.CHEMIST){
                rows.add(new LinkPhoneView.Row(skill.name(),"career",job.label,l.alchemistTrained(id)?ProfessionCatalog.rank(level)+" · N"+level+"/5 · "+p.xp()+" XP":"Prácticas U02: "+l.agriculture.practices(id)+"/2 · Q01: "+l.chemicalFavors(id)+"/2","Aprende sin facción en U02: purifica agua en la máquina (4 cr) y sintetiza el primer suero con bioproteína. Alternativa: dos suministros distintos a Sable en Q01. N2 habilita cultivos reforzados. Los talentos reducen tiempos y mejoran rendimiento. No equivale a pertenecer a la organización.",false,false,""));continue;
            }
            if(skill==WorkshopLedger.Profession.COOK){
                rows.add(new LinkPhoneView.Row(skill.name(),"career",job.label,ProfessionCatalog.rank(level)+" · N"+level+"/5 · "+p.xp()+" XP","Cultiva bioproteína B01 y vende a Ivo. N2: cuchillo, despiece y brocheta. U02: procesa grano en harina para pizzas. Prepara lotes de 2 raciones con ingredientes del comedor. N2: encargo de abastecimiento U01 si falta proteína. N3: lotes de 4. Talentos: pizza de proteína y plato fresco. XP diaria disponible: "+p.remainingToday(l.activeTicks()/WorkshopLedger.DAY)+". Consulta el comedor; sin uniforme ni implante específico habilitados.",false,false,""));continue;
            }
            if(skill==WorkshopLedger.Profession.RIPPERDOC){
                rows.add(new LinkPhoneView.Row(skill.name(),"career",job.label,ProfessionCatalog.rank(level)+" · "+p.xp()+" XP",
                    "C01: practica fabricación de brazo básico (arm_r1) y óptica recuperada (eye_scrap), 2 CH + 1 EL propios por módulo. Acreditaciones "+l.clinicalPractice(id)+"/2. N2 habilita implantes básicos a terceros con consentimiento; N4 + Especialización clínica amplía catálogo. XP diaria restante: "+p.remainingToday(l.activeTicks()/WorkshopLedger.DAY)+". Sin uniforme ni implante profesional habilitados.",false,false,""));
                continue;
            }
            String unlocks=switch(skill){
                case RECOVERY->"N1: heces y chatarra suelta a mano; llave T1 para componentes descartados. N2: martillo T2 para chatarra compactada, sustrato y componentes de aparatos averiados. N3: desmontador T3 más rápido y limpieza de incidentes; depósitos T3 pendientes de mapa. Repara en W01.";
                case LOGISTICS->"Entrega lotes y abastece a Mara. Capacidad máxima actual: "+l.deliveryLimit(id)+" CH; N3: 5, N5: 6.";
                case MECHANIC->"Completa pedidos del taller. N3: pedidos de hasta dos kits según demanda.";
                case RIPPERDOC,COOK,CHEMIST,TRADER->throw new IllegalStateException("Pilot handled separately");
            };
            String uniform=l.uniformClaimed(id,skill)?"Reclamado":level>=2?"Disponible con Mara":"Bloqueado hasta N2";
            String implant=dev.cyberspace.cyberware.Cyberware.find(job.implant).map(part->part.label()).orElse(job.implant);
            String subtitle=ProfessionCatalog.rank(level)+" · N"+level+"/5 · "+p.xp()+" XP"+(level<5?" / "+p.nextThreshold():" · máximo");
            rows.add(new LinkPhoneView.Row(skill.name(),"career",job.label,subtitle,
                unlocks+"\nXP diaria disponible: "+p.remainingToday(l.activeTicks()/WorkshopLedger.DAY)+"/"+ProfessionalProgress.DAILY_LIMIT+
                ".\nUniforme: "+uniform+".\nImplante "+implant+": "+(level>=4?"rango autorizado; requiere stock, capacidad y pago.":"requiere N4.")+"\nLa profesión no implica afiliación ni limita otras carreras.",
                false,false,level>=2&&!l.uniformClaimed(id,skill)?"CLAIMABLE":""));
        }
        return List.copyOf(rows);
    }
}
