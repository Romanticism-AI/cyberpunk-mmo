package dev.cyberspace.workshop;
/** Pure production rules shared by the physical colony simulation and balance tests. */
final class FaunaCycle {
    static final int DUNG_LIFE=6000,CORPSE_LIFE=3600;
    private FaunaCycle(){}
    static int cap(int tier){return switch(tier){case 1->10;case 2->6;default->throw new IllegalArgumentException("tier");};}
    static int minDelay(int tier){return tier==1?1400:1800;}
    static int spread(int tier){return tier==1?1000:1200;}
    static int delay(int tier,int roll){if(roll<0||roll>spread(tier))throw new IllegalArgumentException("delay");return minDelay(tier)+roll;}
    static boolean canDrop(int tier,int present,int organic,boolean living){return living&&present<cap(tier)&&(tier==2||organic>0);}
}
