package dev.cyberspace.workshop;

import java.util.List;
import java.util.UUID;
import static dev.cyberspace.workshop.LinkPersonalData.Contact;

/** A Fixer's recommendation is earned through completed work, not dialogue repetition. */
final class LinkReferrals {
    private LinkReferrals(){}
    static final int CIVIL_JOBS=1, SPECIALIST_JOBS=3, SPECIALIST_LEVEL=2;
    static List<Contact> eligible(WorkshopLedger ledger,LinkPersonalData personal,UUID id){
        if(!ledger.mapBound()||!personal.known(id,Contact.MARA)||ledger.completedDistrictJobs(id)<CIVIL_JOBS)return List.of();
        var candidates=new java.util.ArrayList<Contact>();
        if(ledger.completedDistrictJobs(id)>=SPECIALIST_JOBS){
            if(ledger.profession(id,WorkshopLedger.Profession.RECOVERY).level()>=SPECIALIST_LEVEL)candidates.add(Contact.NELA);
            if(ledger.profession(id,WorkshopLedger.Profession.MECHANIC).level()>=SPECIALIST_LEVEL)candidates.add(Contact.TARO);
        }
        // Civil services remain available regardless of profession or faction allegiance.
        candidates.add(Contact.IVO);candidates.add(Contact.VERA);
        return candidates.stream().filter(c->!personal.known(id,c)).toList();
    }
    static String introduction(Contact c){
        return switch(c){
            case NELA->"Mara me recomendó tus servicios de recuperación. Si surge trabajo, te avisaré. Puedes visitarme en el mercado.";
            case TARO->"Mara me habló de tu experiencia en mecánica. Si hay pedidos, te avisaré; puedes pasar por mi banco.";
            case IVO->"Mara me pasó tu contacto. Si necesitas comida, puedes consultar las raciones del comedor conmigo.";
            case VERA->"Mara me pasó tu contacto. Si buscas alojamiento, pregunta en recepción por las unidades disponibles.";
            default->throw new IllegalArgumentException("Unsupported referral");
        };
    }
}
