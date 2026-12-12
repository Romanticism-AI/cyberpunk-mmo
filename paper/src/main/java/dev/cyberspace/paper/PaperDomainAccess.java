package dev.cyberspace.workshop;
public final class PaperDomainAccess {
    private PaperDomainAccess(){}
    public static int level(int xp){return DistrictBalance.level(xp);}
    public static int recoveryYield(int roll){return ResourceYield.roll(ResourceYield.Family.SCRAP,1,1,0,false,roll);}
    public static int welcomeXp(int xp){return Math.min(DistrictBalance.threshold(DistrictBalance.MAX_LEVEL),xp+DistrictBalance.adjusted(55,DistrictBalance.tier(DistrictBalance.level(xp)),1));}
}
