package dev.cyberspace.workshop;

/** Emergency procurement is a local exception, not a perpetual NPC buyer. */
final class CivicProcurement {
    static final int FOOD_RESERVE=30, MAX_PRICE=36;
    private CivicProcurement(){}
    static boolean critical(int rations,int protein){return rations<=4&&protein<=2;}
    static boolean affordable(int price,int foodBudget){return price>0&&price<=MAX_PRICE&&foodBudget>=FOOD_RESERVE+price;}
    static int yield(boolean enriched){return enriched?4:2;}
    static int growth(int base,boolean enriched){return enriched?base*85/100:base;}
}
