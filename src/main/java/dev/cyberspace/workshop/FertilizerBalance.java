package dev.cyberspace.workshop;
/** Benefits reward using valuable fertilizer deliberately, rather than mixing it into cheap food. */
final class FertilizerBalance {
    private FertilizerBalance(){}
    // Unprocessed contaminated fertilizer can only provide the basic organic benefit.
    static int effectiveTier(int tier,int grade){return grade==0?Math.min(1,tier):tier;}
    static int extraYield(int tier){return switch(tier){case 2->2;case 3->4;default->0;};}
    static int qualityBoost(int tier){return switch(tier){case 1->8;case 2->14;case 3->24;default->0;};}
    static int growth(int current,int base,int tier){int percent=tier==2?85:tier==3?70:100;return Math.max(base/2,current*percent/100);}
}
