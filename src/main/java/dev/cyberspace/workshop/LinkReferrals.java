package dev.cyberspace.workshop;

import java.util.List;
import java.util.UUID;
import static dev.cyberspace.workshop.LinkPersonalData.Contact;

/** A Fixer's recommendation is earned through completed work, not dialogue repetition. */
final class LinkReferrals {
    private LinkReferrals(){}
    static final int CIVIL_JOBS=1, SPECIALIST_JOBS=3, SPECIALIST_LEVEL=2;
    static List<Contact> eligible(WorkshopLedger ledger,LinkPersonalData personal,UUID id){return eligible(ledger,personal,id,java.util.EnumSet.noneOf(DistrictTalents.Talent.class));}
    static List<Contact> eligible(WorkshopLedger ledger,LinkPersonalData personal,UUID id,java.util.EnumSet<DistrictTalents.Talent> perks){
        if(!ledger.mapBound()||!personal.known(id,Contact.MARA)||ledger.completedDistrictJobs(id)<CIVIL_JOBS)return List.of();
        var candidates=new java.util.ArrayList<Contact>();
        if(ledger.completedDistrictJobs(id)>=(perks.contains(DistrictTalents.Talent.TRUSTED_INTRO)?2:SPECIALIST_JOBS)){
            if(ledger.profession(id,WorkshopLedger.Profession.RECOVERY).level()>=SPECIALIST_LEVEL)candidates.add(Contact.NELA);
            if(ledger.profession(id,WorkshopLedger.Profession.MECHANIC).level()>=SPECIALIST_LEVEL)candidates.add(Contact.TARO);
        }
        // Civil services remain available regardless of profession or faction allegiance.
        candidates.add(Contact.IVO);candidates.add(Contact.VERA);
        if(perks.contains(DistrictTalents.Talent.FIXER_NETWORK)&&ledger.completedDistrictJobs(id)>=3){
            if(ledger.profession(id,WorkshopLedger.Profession.MECHANIC).level()>=2)candidates.add(Contact.ADA);
            if(ledger.profession(id,WorkshopLedger.Profession.LOGISTICS).level()>=2)candidates.add(Contact.ROOK);
        }
        return candidates.stream().filter(c->!personal.known(id,c)).toList();
    }
    static String introduction(Contact c){
        return switch(c){
            case NELA->"Mara me recomendó tus servicios de recuperación. Si surge trabajo, te avisaré. Puedes visitarme en el mercado.";
            case TARO->"Mara me habló de tu experiencia en mecánica. Si hay pedidos, te avisaré; puedes pasar por mi banco.";
            case IVO->"Mara me pasó tu contacto. Si necesitas comida, puedes consultar las raciones del comedor conmigo.";
            case VERA->"Mara me pasó tu contacto. Si buscas alojamiento, pregunta en recepción por las unidades disponibles.";
            case ADA->"Mara me habló de tu práctica en el taller. Podemos hablar de servicios del distrito.";
            case ROOK->"Mara me habló de tu experiencia de reparto. Nos vemos en el distrito.";
            default->throw new IllegalArgumentException("Unsupported referral");
        };
    }
}
