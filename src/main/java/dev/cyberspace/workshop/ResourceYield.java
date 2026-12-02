package dev.cyberspace.workshop;

/** Separate market rarity from quantity. All rolls are server-generated, stock is a hard bound. */
final class ResourceYield {
    enum Family { SCRAP, COMPONENT, ORGANIC }
    private ResourceYield(){}
    static int max(Family family,int tier){return family==Family.ORGANIC?1:family==Family.COMPONENT&&tier==3?2:3;}
    static int roll(Family family,int tier,int rank,int toolPower,boolean precise,int roll){
        if(tier<1||tier>3||rank<1||rank>5||toolPower<0||toolPower>3||roll<0||roll>=100)throw new IllegalArgumentException("yield inputs");
        if(family==Family.ORGANIC)return 1;
        int bonus=Math.max(0,rank-tier)*4+(toolPower>0?7+Math.max(0,toolPower-tier)*3:0)+(precise?6:0);
        int two=family==Family.SCRAP?switch(tier){case 1->42;case 2->35;default->24;}:switch(tier){case 1->24;case 2->16;default->8;};
        int three=family==Family.SCRAP?switch(tier){case 1->5;case 2->4;default->2;}:tier==3?0:1;
        two=Math.min(85,two+bonus);
        three=max(family,tier)==3?Math.min(two,three+bonus/3):0;
        return roll<three?3:roll<two?2:1;
    }
    static int limit(int desired,int available){return Math.min(Math.max(0,desired),Math.max(0,available));}
}
