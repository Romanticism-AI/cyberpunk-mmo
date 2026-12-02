package dev.cyberspace.workshop;

/** Concentrated nutrients are divided into sealed cultivation doses, not sold as raw food. */
final class SerumBatch {
    private SerumBatch(){}
    static int doses(int tier,int grade){if(grade<1||grade>3)return 0;return tier==2?3+grade:tier==3?6+2*grade:0;}
    static int water(int tier){return tier==2?1:tier==3?2:0;}
    static int bottles(int tier,int grade){return Math.max(0,doses(tier,grade)-water(tier));}
    static boolean qualified(int tier,int grade,int level,int rank,boolean trained){return doses(tier,grade)>0&&trained&&ResourceAccess.extract(level,rank,tier);}
    static int potency(int tier,int grade){return tier>=2&&grade>=1?Math.min(tier,3):0;}
    static int opportunityCost(int tier,int grade,int fee){return DistrictBalance.resourceValue(2,tier,grade)+water(tier)*fee;}
}
