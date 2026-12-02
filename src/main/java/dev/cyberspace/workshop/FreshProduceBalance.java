package dev.cyberspace.workshop;

/** Fresh food is a scarce commercial product, never a substitute for the emergency ration reserve. */
final class FreshProduceBalance {
    static final int LOT=3, TOTAL_CAP=2, RESERVE=30, IMPORT_PRICE=12;
    private FreshProduceBalance(){}
    static int bid(int grade){return grade>=1&&grade<=3?3+grade:0;}
    static boolean stable(int rations){return rations>=12;}
    static boolean room(int raw,int finished){return raw>=0&&finished>=0&&raw+finished<TOTAL_CAP;}
    static boolean affordable(int price,int funds){return price>=LOT*bid(1)&&price<=LOT*bid(3)&&funds-price>=RESERVE;}
    static boolean importFallback(int rations,int raw,int finished,int funds){return stable(rations)&&raw==0&&finished==0&&funds>=RESERVE+IMPORT_PRICE;}
}
