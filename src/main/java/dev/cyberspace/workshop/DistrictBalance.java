package dev.cyberspace.workshop;

/** Server-owned v2 balance. Pure arithmetic, no dependence on ticks or client input. */
final class DistrictBalance {
    static final int MAX_LEVEL=30, ALPHA_LEVEL=20, FRONTIER_LEVEL=15;
    static final int ORDINARY_LIMIT=3, PRIORITY_LIMIT=1;
    static final int ENTRY=180, RENT=420, BACKPACK=140, MUTANT_MEAT=60;
    static final long DAY_MS=86_400_000L;
    private DistrictBalance(){}
    static long day(){return Math.floorDiv(System.currentTimeMillis(),DAY_MS);}
    static int nextXp(int level){if(level<1||level>=MAX_LEVEL)throw new IllegalArgumentException("level");int n=level-1;return 80+45*n+12*n*n;}
    static int threshold(int level){if(level<1||level>MAX_LEVEL)throw new IllegalArgumentException("level");int xp=0;for(int i=1;i<level;i++)xp+=nextXp(i);return xp;}
    static int level(int xp){int l=1;while(l<MAX_LEVEL&&xp>=threshold(l+1))l++;return l;}
    static int tier(int level){return level<6?1:level<FRONTIER_LEVEL?2:3;}
    static int adjusted(int base,int rankTier,int activityTier){return Math.max(0,base)*(rankTier<=activityTier?100:rankTier==activityTier+1?40:10)/100;}
    static int practiceCap(int level){return switch(tier(level)){case 1->120;case 2->180;default->260;};}
    static int professionThreshold(int rank){return switch(rank){case 1->0;case 2->600;case 3->3000;case 4->9000;case 5->18000;default->throw new IllegalArgumentException("rank");};}
    static int professionRank(int xp){int rank=1;while(rank<5&&xp>=professionThreshold(rank+1))rank++;return rank;}
    static int professionTier(int rank){return Math.min(3,Math.max(1,rank));}
    static int professionDaily(int rank){return switch(professionTier(rank)){case 1->240;case 2->360;default->480;};}
    static int repeated(int xp,int actions){return Math.max(0,xp)*(actions<20?100:actions<40?50:15)/100;}
    static int resourceValue(int family,int tier,int grade){
        int[] values=switch(family){case 0->new int[]{6,22,44};case 1->new int[]{18,36,76};case 2->new int[]{3,20,40};case 3->new int[]{6,24,60};default->throw new IllegalArgumentException("family");};
        int base=values[Math.clamp(tier,1,3)-1];
        return qualityValue(base,grade);
    }
    static int qualityValue(int base,int grade){return base*switch(Math.clamp(grade,0,3)){case 0->50;case 2->120;case 3->140;default->100;}/100;
    }
    static int reentry(int debt){return ENTRY+RENT+Math.clamp(debt,0,RENT);}
    record Daily(long day,int ordinary,int priority,int practice){
        static final Daily EMPTY=new Daily(0,0,0,0);
        Daily{if(day<0||ordinary<0||ordinary>ORDINARY_LIMIT||priority<0||priority>PRIORITY_LIMIT||practice<0||practice>260)throw new IllegalArgumentException("daily state");}
        Daily at(long now){return now>day?new Daily(now,0,0,0):this;}
        boolean can(boolean urgent){return urgent?priority<PRIORITY_LIMIT:ordinary<ORDINARY_LIMIT;}
        Daily settle(boolean urgent){if(!can(urgent))throw new IllegalStateException("quota exhausted");return new Daily(day,ordinary+(urgent?0:1),priority+(urgent?1:0),practice);}
        Daily practice(int amount){return new Daily(day,ordinary,priority,Math.min(260,practice+Math.max(0,amount)));}
    }
}
