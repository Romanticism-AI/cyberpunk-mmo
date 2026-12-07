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
            result.add(new LinkPhoneView.Row(n.name(),"talent:"+n.profession.name(),n.label,"R"+n.rank+" · "+(status.equals("OWNED")?"Aprendido":status.equals("UNLOCK")?"Disponible":"Bloqueado")+" · Puntos: "+l.professionalTalents.points(l,id,n.profession),n.description+"\nRequisitos: "+needs+". Cada nodo cuesta un punto de esta profesión.",false,false,status));
        }
        if(l.welcomeEnabled(id))result.addAll(ProgressionMilestones.rows(l,id));
        return List.copyOf(result);
    }
    static List<LinkPhoneView.Row> rows(WorkshopLedger l,UUID id){
        if(!l.mapBound())return List.of();
        var rows=new ArrayList<LinkPhoneView.Row>();
        for(var skill:WorkshopLedger.Profession.values()){
            var job=ProfessionCatalog.Job.valueOf(skill.name());
            if(l.alphaInstalled()&&!l.specialist(id,skill)){
                rows.add(new LinkPhoneView.Row(skill.name(),"career",job.label,l.welcome.focus(id)==null?"Por elegir · visita a Mara":"No especializado",CareerFocus.summary(l,id,skill)+". Los rangos, talentos y recompensas requieren elegir este oficio. La elección es definitiva.",false,false,"LOCKED"));continue;
            }
            var p=l.profession(id,skill);int level=p.level();
            if(skill==WorkshopLedger.Profession.TRADER){
                rows.add(new LinkPhoneView.Row(skill.name(),"career",job.label,ProfessionCatalog.rank(level)+" · R"+level+"/5 · "+p.xp()+" XP","Vende recursos originales: cuerpos, carne, harina y materiales recuperados. La bioproteína legada también tiene comprador. No XP por revender artículos del comercio. R2: chaleco con Mara; R4: lotes de tres con talentos. XP restante a ritmo completo hoy: "+p.remainingToday(DistrictBalance.day()),false,false,level>=2&&!l.uniformClaimed(id,skill)?"CLAIMABLE":""));continue;
            }
            if(skill==WorkshopLedger.Profession.CHEMIST){
                rows.add(new LinkPhoneView.Row(skill.name(),"career",job.label,l.alchemistTrained(id)?ProfessionCatalog.rank(level)+" · R"+level+"/5 · "+p.xp()+" XP":"Prácticas U02: "+l.agriculture.practices(id)+"/2 · Q01: "+l.chemicalFavors(id)+"/2","Aprende sin facción en U02: trata agua (4 cr) y sintetiza el primer suero con los insumos del laboratorio. Alternativa: dos suministros distintos a Selene Voss en Q01. R2 habilita cultivos reforzados. Los talentos reducen tiempos y mejoran rendimiento. No implica afiliación.",false,false,""));continue;
            }
            if(skill==WorkshopLedger.Profession.COOK){
                rows.add(new LinkPhoneView.Row(skill.name(),"career",job.label,ProfessionCatalog.rank(level)+" · R"+level+"/5 · "+p.xp()+" XP","R1: monta un cuchillo, despieza ratas y prepara brochetas; acepta abastecimiento U01 si hay demanda y cocina 2 raciones por pedido de Ivo. N6/R2: carne T2 de murciélago. R3: lotes de 4; talentos R2/R4 desbloquean pizza/plato fresco. B01 es reserva industrial de Ivo, no cultivo público. XP restante a ritmo completo hoy: "+p.remainingToday(DistrictBalance.day())+". Consulta el comedor; sin uniforme ni implante específico habilitados.",false,false,""));continue;
            }
            if(skill==WorkshopLedger.Profession.RIPPERDOC){
                rows.add(new LinkPhoneView.Row(skill.name(),"career",job.label,ProfessionCatalog.rank(level)+" · "+p.xp()+" XP",
                    "C01: practica fabricación de brazo básico (arm_r1) y óptica recuperada (eye_scrap), 2 CH + 1 EL propios por módulo. Acreditaciones "+l.clinicalPractice(id)+"/2. Ambas prácticas habilitan implantes básicos a terceros desde R1 con consentimiento; R4 + Especialización clínica amplía catálogo. XP restante a ritmo completo hoy: "+p.remainingToday(DistrictBalance.day())+". Sin uniforme ni implante profesional habilitados.",false,false,""));
                continue;
            }
            String unlocks=switch(skill){
                case RECOVERY->"N1/R1: heces y chatarra a mano; llave T1 para componentes; guano manual contaminado. N6/R2: martillo T2 y espátula para guano. N15/R3: cizalla, extractor y barrena T3; S03/Q03 requieren acceso territorial. R3: limpieza de incidentes. Fabrica y repara con Taro.";
                case LOGISTICS->"Acepta transporte con Taro, recoge con Nela y entrega en taller. Abastece a Ivo/Mara según necesidades. Capacidad actual: "+l.deliveryLimit(id)+" CH; R3: 5, R5: 6, más talentos.";
                case MECHANIC->"Completa pedidos del taller. R3: pedidos de hasta dos kits según demanda.";
                case RIPPERDOC,COOK,CHEMIST,TRADER->throw new IllegalStateException("Pilot handled separately");
            };
            String uniform=l.uniformClaimed(id,skill)?"Reclamado":level>=2?"Disponible con Mara":"Bloqueado hasta R2";
            String implant=dev.cyberspace.cyberware.Cyberware.find(job.implant).map(part->part.label()).orElse(job.implant);
            String subtitle=ProfessionCatalog.rank(level)+" · R"+level+"/5 · "+p.xp()+" XP"+(level<5?" / "+p.nextThreshold():" · máximo");
            rows.add(new LinkPhoneView.Row(skill.name(),"career",job.label,subtitle,
                unlocks+"\nXP restante a ritmo completo hoy: "+p.remainingToday(DistrictBalance.day())+"/"+DistrictBalance.professionDaily(level)+
                ".\nUniforme: "+uniform+".\nImplante "+implant+": "+(level>=4?"rango autorizado; requiere stock, capacidad y pago.":"requiere R4.")+"\nLa profesión no implica afiliación. En alfa solo progresas en el oficio elegido.",
                false,false,level>=2&&!l.uniformClaimed(id,skill)?"CLAIMABLE":""));
        }
        return List.copyOf(rows);
    }
}
