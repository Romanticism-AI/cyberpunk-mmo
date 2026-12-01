package dev.cyberspace.core;

/** District roster affiliation; A/B are internal encounter slots, not organization names. */
public enum DistrictOrganization {
    CHATARREROS("chatarreros","Chatarreros",Rules.Role.A),
    QUIMIOBARONES("quimiobarones","Quimiobarones",Rules.Role.B),
    MILITECH("militech","Militech",Rules.Role.C),
    TRAUMA_TEAM("trauma_team","Trauma Team",Rules.Role.C),
    FIXERS("fixers","Fixers",Rules.Role.C);
    public final String id,label;public final Rules.Role encounterSide;
    DistrictOrganization(String id,String label,Rules.Role encounterSide){this.id=id;this.label=label;this.encounterSide=encounterSide;}
    public static DistrictOrganization combatSide(Rules.Role side){return switch(side){case A->CHATARREROS;case B->QUIMIOBARONES;default->throw new IllegalArgumentException("Neutral is not a combat sponsor");};}
}
