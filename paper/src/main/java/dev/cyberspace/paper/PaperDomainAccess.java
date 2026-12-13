package dev.cyberspace.workshop;
public final class PaperDomainAccess {
    private PaperDomainAccess(){}
    public static int level(int xp){return DistrictBalance.level(xp);}
    public static int recoveryYield(int roll){return ResourceYield.roll(ResourceYield.Family.SCRAP,1,1,0,false,roll);}
    public static int bid(boolean component){return DistrictBalance.resourceValue(component?1:0,1,1);}
    public static int rank(int xp){return DistrictBalance.professionRank(xp);}
    public static int yieldT1(boolean component,int rank,int power,int roll){return ResourceYield.roll(component?ResourceYield.Family.COMPONENT:ResourceYield.Family.SCRAP,1,rank,power,false,roll);}
    public static int[] practice(int xp,int prior,int nominal){
        int level=DistrictBalance.level(xp);
        int gain=Math.min(DistrictBalance.adjusted(nominal,DistrictBalance.tier(level),1),Math.max(0,DistrictBalance.practiceCap(level)-prior));
        gain=Math.min(gain,DistrictBalance.threshold(DistrictBalance.MAX_LEVEL)-xp);
        return new int[]{xp+gain,prior+gain};
    }
    public static int[] professional(int xp,int earned,int day,int today,int amount){
        var p=new ProfessionalProgress(xp,earned,day).earn(DistrictBalance.adjusted(amount,DistrictBalance.professionTier(DistrictBalance.professionRank(xp)),1),today);
        return new int[]{p.xp(),p.earnedToday(),(int)p.day()};
    }
    public static int jobXp(int xp,int nominal,int tier){
        return Math.min(DistrictBalance.threshold(DistrictBalance.MAX_LEVEL),xp+DistrictBalance.adjusted(nominal,DistrictBalance.tier(DistrictBalance.level(xp)),tier));
    }
    public static int dungDelay(int roll){return FaunaCycle.delay(1,roll);}
    public static int dungLife(){return FaunaCycle.DUNG_LIFE;}
    public static int ratCap(){return FaunaCycle.cap(1);}
    public static int ratPrice(){return ResourceAccess.carcassValue(1);}
    public static int filterFee(int charges){return FilterMedia.fee(charges);}
    public static int filterDemand(int charges,int demand){return FilterMedia.nextDemand(charges,demand);}
    public static int produceGrade(int rank,boolean nutrient,int roll){
        int n=Math.max(0,roll-FertilizerBalance.qualityBoost(nutrient?1:0)),bonus=Math.max(0,rank-1)*5;
        return n<Math.min(30,2+bonus/3)?3:n<Math.min(80,15+bonus)?2:1;
    }
    public static int freshBid(int grade){return FreshProduceBalance.bid(grade);}
    public static int housingEntry(int debt){return DistrictBalance.reentry(debt);}
    public static int housingRenewal(){return DistrictBalance.RENT;}
    public static int welcomeXp(int xp){return Math.min(DistrictBalance.threshold(DistrictBalance.MAX_LEVEL),xp+DistrictBalance.adjusted(55,DistrictBalance.tier(DistrictBalance.level(xp)),1));}
}
