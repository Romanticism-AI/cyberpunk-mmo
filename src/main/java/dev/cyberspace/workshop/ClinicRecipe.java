package dev.cyberspace.workshop;

import java.util.List;
import java.util.UUID;

/** Prices account for the existing maximum 30% clinical installation commission. */
record ClinicRecipe(String part,int firstCH,int secondCH,int electronics,int pay,int ticks,FactionAffinity.Faction issuer) {
    static final List<ClinicRecipe> ALL=List.of(
        basic("arm_r1"),basic("leg_r1"),basic("eye_scrap"),basic("hands_civil"),
        new ClinicRecipe("arm_r2",1,1,2,70,400,null),
        new ClinicRecipe("leg_r2",1,1,2,68,400,null),
        new ClinicRecipe("hands_scrap",1,1,2,57,400,null),
        new ClinicRecipe("os_deck",1,1,2,74,400,null),
        new ClinicRecipe("skeleton_mil",1,2,2,88,400,null),
        new ClinicRecipe("os_scrap",1,2,2,86,400,FactionAffinity.Faction.CHATARREROS),
        new ClinicRecipe("os_mil",2,2,3,136,400,FactionAffinity.Faction.MILITECH),
        new ClinicRecipe("circulatory_chem",1,1,3,104,400,FactionAffinity.Faction.QUIMIOBARONES));
    private static ClinicRecipe basic(String part){return new ClinicRecipe(part,1,1,1,48,240,null);}
    static ClinicRecipe find(String id){return ALL.stream().filter(r->r.part.equals(id)).findFirst().orElse(null);}
    boolean advanced(){return ticks>240;}
    boolean authorized(WorkshopLedger l,UUID id){
        if(!l.clinicalQualified(id,part))return false;
        if(issuer==null)return true;
        return l.affinity.member(id)==issuer&&l.affinity.score(id,issuer)>=FactionAffinity.JOIN&&
            l.combat.contract(id,l.activeTicks())==null&&!l.security.flagged(id,l.activeTicks());
    }
    String materials(){return (firstCH==secondCH?"2 CH T"+firstCH:"1 CH T"+firstCH+" + 1 CH T"+secondCH)+" + 1 EL T"+electronics+" estándar limpios";}
}
