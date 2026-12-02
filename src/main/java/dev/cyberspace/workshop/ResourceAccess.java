package dev.cyberspace.workshop;

/** Global resource access is independent of territorial permission and quality. */
final class ResourceAccess {
    static int level(int tier){return switch(tier){case 1->1;case 2->6;case 3->DistrictBalance.FRONTIER_LEVEL;default->throw new IllegalArgumentException("tier");};}
    static boolean hunt(int level,int tier){return level>=level(tier);}
    static boolean extract(int level,int rank,int tier){return hunt(level,tier)&&rank>=tier;}
    static boolean butcher(int level,int rank,int tier){return tier<=2&&extract(level,rank,tier);}
    static int carcassValue(int tier){return tier==1?4:tier==2?16:0;}
    static int meatValue(int tier){return tier==1?6:tier==2?24:60;}
    static int dungInterval(int living){return living>0?1800:Integer.MAX_VALUE;}
    private ResourceAccess(){}
}
