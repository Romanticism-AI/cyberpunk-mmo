package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Visible long-term goals from existing unlock gates. No unlock authority, invented XP or achievements. */
final class ProgressionMilestones {
    private ProgressionMilestones(){}
    private static LinkPhoneView.Row row(String id,String title,String state,String body){
        return new LinkPhoneView.Row("MILESTONE_"+id,"milestone",title,state,body,false,false,"");
    }
    static List<LinkPhoneView.Row> rows(WorkshopLedger l,UUID id){
        var result=new ArrayList<LinkPhoneView.Row>();int level=DistrictTalents.level(l,id);
        var stage=l.welcome.stage(id);
        String intro=switch(stage){case NEW->"Por aceptar";case ACTIVE->"Trabajo 0/1";case READY->"Trabajo 1/1 · vuelve a Mara";case CLAIMED->"Completado · mochila entregada";};
        result.add(row("WELCOME","01 · Una mano en el distrito",intro,"Acepta con Mara. Termina un encargo ordinario real o el favor de recuperar 2 CH T1 limpias. Reclama una mochila de 9 espacios. No hay pago extra por reclamar."));
        int balance=l.credits(id),home=l.home(id);
        result.add(row("SETTLE","02 · Establecerse","N"+level+" · "+balance+" / "+WorkshopLedger.RENEWAL+" cr de reserva",
            (home>0?"Vivienda "+HousingService.label(home)+" · "+HousingService.leaseText(l,id):"Sin unidad asignada; consulta a Vera.")+
            ". Hasta N5 existe subsidio inicial. Desde N6, renta de 420 cr/15 días reales, con gracia de 72 horas. Prioriza agua, alimento y reserva; el equipo es una inversión, no un requisito de combate."));
        var focus=l.welcome.focus(id);
        var skill=focus!=null?focus:java.util.Arrays.stream(WorkshopLedger.Profession.values()).max(java.util.Comparator.comparingInt(p->l.profession(id,p).xp())).orElseThrow();
        result.add(row("CAREER","03 · Especialización",focus==null?"Elige un oficio con Mara":"Especialización: "+ProfessionCatalog.Job.valueOf(skill.name()).label,
            CareerFocus.summary(l,id,skill)+" R2: talentos de oficio; uniformes disponibles en recuperación, logística, mecánica y comercio. N6/R2 habilita recursos T2. Elección definitiva con Mara. Recados civiles y supervivencia universales; solo el oficio elegido gana XP profesional."));
        var member=l.affinity.member(id);
        result.add(row("FACTION","04 · Contactos y organizaciones",member==null?"N"+level+"/8 · sin afiliación":member.label,
            "Afiliación voluntaria desde N8 y 60 de afinidad. Militech "+l.affinity.score(id,FactionAffinity.Faction.MILITECH)+"/60; Chatarreros "+l.affinity.score(id,FactionAffinity.Faction.CHATARREROS)+"/60; Quimiobarones "+l.affinity.score(id,FactionAffinity.Faction.QUIMIOBARONES)+"/60. Las intervenciones requieren incidentes y condiciones reales. No es obligatorio unirse."));
        boolean yard=l.danger.installed()&&DangerZones.entryAllowed(l,id,DangerZones.Zone.YARD),deep=l.danger.installed()&&DangerZones.entryAllowed(l,id,DangerZones.Zone.DEEP);
        result.add(row("FRONTIER","05 · Tierra de nadie","N"+level+"/15 · Mara "+l.maraJobs(id)+"/12",
            "Entrada S03: "+(yard?"autorizada":"restringida")+"; Q03: "+(deep?"autorizada":"restringida")+". "+(l.alphaInstalled()&&!l.story.frontierOpen()?"Primero el pacto colectivo del distrito. ":"")+"Mérito: N15 y 12 encargos extraordinarios liquidados con Mara, o alianza local. La extracción T3 exige además N15/R3 y herramienta específica; afiliación no elimina esos requisitos. Prepara recursos, equipo y salida antes de entrar."));
        result.add(row("EQUIPMENT","06 · Equipo y armamento","N"+level+" · "+l.completedDistrictJobs(id)+" encargos",
            "T1 N1; T2 N6; T3 N12; T4 N20; T5 N27 (fuera de la meta alfa N20). Compra servicios de Taro para modelos comunes T1–T3; T2 pide 3 trabajos, T3 pide 6. Fabricación personal: oficio mecánico, rango, materiales y plano. Solo modelos externos habilitados; calibra chasis compatibles y usa módulos únicamente cuando exista ranura."));
        result.add(row("CYBERWARE","07 · Tu cuerpo, tu inversión","Clínica C01 · capacidad piloto 10",
            "Instala mejoras de movilidad, defensa o trabajo en C01 con pago, stock, ranura y capacidad disponibles. Las piezas profesionales requieren el rango indicado; las vinculadas a organizaciones requieren autorización. Matasanos acreditado: dos prácticas para operar a terceros con consentimiento; R4 amplía servicios. No se otorgan implantes por nivel."));
        return List.copyOf(result);
    }
}
