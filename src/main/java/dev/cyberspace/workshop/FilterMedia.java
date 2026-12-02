package dev.cyberspace.workshop;

/** Fictional U02 biofilter maintenance. No new player meter, no water creation. */
final class FilterMedia {
    static final int DEMAND=12, MAX_CHARGES=24, RESERVE=8, NORMAL_FEE=4, SERVICE_FEE=3;
    private FilterMedia(){}
    static int price(int grade){return grade>=1&&grade<=3?DistrictBalance.resourceValue(2,3,grade):0;}
    static int charges(int grade){return grade>=1&&grade<=3?12+4*grade:0;}
    static int fee(int remaining){return remaining>0?SERVICE_FEE:NORMAL_FEE;}
    static boolean mayBuy(int remaining,int demand,int funds,int grade){int p=price(grade);return remaining==0&&demand>=DEMAND&&p>0&&funds>=p+RESERVE;}
    static int nextDemand(int remaining,int demand){return remaining>0?demand:Math.min(DEMAND,demand+1);}
}
