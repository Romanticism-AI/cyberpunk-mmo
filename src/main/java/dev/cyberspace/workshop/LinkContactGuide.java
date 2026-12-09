package dev.cyberspace.workshop;

import java.util.UUID;
import net.minecraft.core.BlockPos;

/** Navigation to public business stations only; never tracks workers' private positions or homes. */
final class LinkContactGuide {
    private LinkContactGuide(){}
    static final String PREFIX="contact:";
    static BlockPos station(WorkshopLedger ledger,LinkPersonalData.Contact c){
        if(c==null||!ledger.mapBound())return null;
        var g=WorkerCycle.Layout.district();
        return switch(c){
            case MARA->g.fixer();case NELA->g.merchant();case TARO->g.mechanic();
            case IVO->g.food();case VERA->g.reception();case SABLE->ChemicalService.OPERATOR;case LONJA->ledger.metroEnabled()?MetroPlayerMarket.DESK:null;
            default->null;
        };
    }
    static LinkMissionGuide.Objective resolve(WorkshopLedger ledger,LinkPersonalData personal,UUID player,String id){
        if(id==null||!id.startsWith(PREFIX))return null;
        var contact=LinkPersonalData.Contact.parse(id.substring(PREFIX.length()));
        if(!personal.known(player,contact))return null;
        var target=station(ledger,contact);
        if(target==null)return null;
        return new LinkMissionGuide.Objective(PREFIX+contact.name(),contact.label+" · "+contact.occupation,
            (contact==LinkPersonalData.Contact.SABLE?ledger.chemicalHours():ledger.workHours())?"Puesto habitual · confirma atención al llegar":"Fuera del horario de atención · puesto habitual",target,-1,"");
    }
}
