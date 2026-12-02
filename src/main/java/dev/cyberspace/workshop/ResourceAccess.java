package dev.cyberspace.workshop;

/** Global resource access is independent of territorial permission and quality. */
final class ResourceAccess {
    static int level(int tier){return switch(tier){case 1->1;case 2->6;case 3->DistrictBalance.FRONTIER_LEVEL;default->throw new IllegalArgumentException("tier");};}
    static boolean recover(int level,int tier){return level>=level(tier);}
    // A whole ordinary carcass can be lifted by anyone; specialist sampling is different.
    static boolean collectCarcass(int level,int tier){return tier==2?level>=1:recover(level,tier);}
    static int carcassXp(int level,int tier){return tier==2&&!recover(level,tier)?2:tier==2?5:8;}
    static boolean extract(int level,int rank,int tier){return recover(level,tier)&&rank>=tier;}
    static boolean butcher(int level,int rank,int tier){return tier<=2&&extract(level,rank,tier);}
    static int carcassValue(int tier){return tier==1?4:tier==2?16:0;}
    static int meatValue(int tier){return tier==1?6:tier==2?24:60;}
    private ResourceAccess(){}
}
