package dev.cyberspace.workshop;
public final class PaperDomainAccess {
    private PaperDomainAccess(){}
    public static int level(int xp){return DistrictBalance.level(xp);}
    public static int levelFloor(int xp){return DistrictBalance.threshold(level(xp));}
    public static int nextLevel(int xp){return DistrictBalance.threshold(Math.min(DistrictBalance.MAX_LEVEL,level(xp)+1));}
    public static int maxLevel(){return DistrictBalance.MAX_LEVEL;}
    public static int practiceCap(int xp){return DistrictBalance.practiceCap(level(xp));}
    public static int rankFloor(int xp){return DistrictBalance.professionThreshold(rank(xp));}
    public static int nextRank(int xp){return DistrictBalance.professionThreshold(Math.min(5,rank(xp)+1));}
    public static int professionDaily(int xp){return DistrictBalance.professionDaily(rank(xp));}
    public static int recoveryYield(int roll){return ResourceYield.roll(ResourceYield.Family.SCRAP,1,1,0,false,roll);}
    public static int bid(boolean component){return DistrictBalance.resourceValue(component?1:0,1,1);}
    public static int rank(int xp){return DistrictBalance.professionRank(xp);}
    public static int yieldT1(boolean component,int rank,int power,int roll){return ResourceYield.roll(component?ResourceYield.Family.COMPONENT:ResourceYield.Family.SCRAP,1,rank,power,false,roll);}
    public static int[] practice(int xp,int prior,int nominal){return practiceTier(xp,prior,nominal,1);}
    public static int[] practiceTier(int xp,int prior,int nominal,int tier){
        int level=DistrictBalance.level(xp);
        int gain=Math.min(DistrictBalance.adjusted(nominal,DistrictBalance.tier(level),tier),Math.max(0,DistrictBalance.practiceCap(level)-prior));
        gain=Math.min(gain,DistrictBalance.threshold(DistrictBalance.MAX_LEVEL)-xp);
        return new int[]{xp+gain,prior+gain};
    }
    public static int[] professional(int xp,int earned,int day,int today,int amount){return professionalTier(xp,earned,day,today,amount,1);}
    public static int[] professionalTier(int xp,int earned,int day,int today,int amount,int tier){
        var p=new ProfessionalProgress(xp,earned,day).earn(DistrictBalance.adjusted(amount,DistrictBalance.professionTier(DistrictBalance.professionRank(xp)),tier),today);
        return new int[]{p.xp(),p.earnedToday(),(int)p.day()};
    }
    public static int jobXp(int xp,int nominal,int tier){
        return Math.min(DistrictBalance.threshold(DistrictBalance.MAX_LEVEL),xp+DistrictBalance.adjusted(nominal,DistrictBalance.tier(DistrictBalance.level(xp)),tier));
    }
    public static int[] industrialPlan(int[] tier,int[] grade,int[] stock,int total,int advanced,int selected){return IndustrialInputs.plan(tier,grade,stock,new IndustrialInputs.Need(total,advanced,selected));}
    public static int yieldTier(int family,int tier,int rank,int power,int roll){return ResourceYield.roll(ResourceYield.Family.values()[family],tier,rank,power,false,roll);}
    public static int recoveryGrade(int rank,int power,int roll){int bonus=15+Math.max(0,rank-1)*5,r=Math.max(0,roll-5*(power-1));return r<Math.min(30,2+bonus/3)?3:r<Math.min(80,15+bonus)?2:1;}
    public static int dungDelay(int roll){return FaunaCycle.delay(1,roll);}
    public static int dungLife(){return FaunaCycle.DUNG_LIFE;}
    public static int ratCap(){return FaunaCycle.cap(1);}
    public static int ratPrice(){return ResourceAccess.carcassValue(1);}
    public static int resourceBid(int family,int tier,int grade){return DistrictBalance.resourceValue(family,tier,grade);}
    public static int filterPrice(int grade){return FilterMedia.price(grade);}
    public static int filterCharges(int grade){return FilterMedia.charges(grade);}
    public static boolean filterMayBuy(int charges,int demand,int funds,int grade){return FilterMedia.mayBuy(charges,demand,funds,grade);}
    public static int filterFee(int charges){return FilterMedia.fee(charges);}
    public static int filterDemand(int charges,int demand){return FilterMedia.nextDemand(charges,demand);}
    public static int produceGrade(int rank,boolean nutrient,int roll){return produceGrade(rank,nutrient?1:0,roll);}
    public static int produceGrade(int rank,int nutrient,int roll){
        int n=Math.max(0,roll-FertilizerBalance.qualityBoost(nutrient)),bonus=Math.max(0,rank-1)*5;
        return n<Math.min(30,2+bonus/3)?3:n<Math.min(80,15+bonus)?2:1;
    }
    public static int serumDoses(int tier,int grade){return SerumBatch.doses(tier,grade);}
    public static int serumWater(int tier){return SerumBatch.water(tier);}
    public static boolean serumQualified(int tier,int grade,int level,int rank,boolean trained){return SerumBatch.qualified(tier,grade,level,rank,trained);}
    public static int cropGrowth(int tier){return cropGrowth(4800,4800,tier);}
    public static int cropGrowth(int current,int base,int tier){return FertilizerBalance.growth(current,base,tier);}
    public static int cropBonus(int tier){return FertilizerBalance.extraYield(tier);}
    public static int freshBid(int grade){return FreshProduceBalance.bid(grade);}
    public static int housingEntry(int debt){return DistrictBalance.reentry(debt);}
    public static int housingRenewal(){return DistrictBalance.RENT;}
    public static int welcomeXp(int xp){return Math.min(DistrictBalance.threshold(DistrictBalance.MAX_LEVEL),xp+DistrictBalance.adjusted(55,DistrictBalance.tier(DistrictBalance.level(xp)),1));}
}
