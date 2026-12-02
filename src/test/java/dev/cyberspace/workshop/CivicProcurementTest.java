package dev.cyberspace.workshop;

public final class CivicProcurementTest {
    private static int checks;
    private static void check(boolean ok,String name){checks++;if(!ok)throw new AssertionError(name);}
    public static void main(String[] args){
        for(int r=0;r<=30;r++)for(int p=0;p<=24;p++)
            check(CivicProcurement.critical(r,p)==(r<=4&&p<=2),"critical scarcity only");
        for(int price=0;price<=100;price++)for(int funds=0;funds<=150;funds++)
            check(CivicProcurement.affordable(price,funds)==(price>0&&price<=36&&funds-price>=30),"budget floor and maximum procurement price");
        check(CivicProcurement.yield(false)==2&&CivicProcurement.yield(true)==4,"finite physical yield");
        for(int base=20;base<=9600;base++)
            check(CivicProcurement.growth(base,true)==base*85/100&&CivicProcurement.growth(base,false)==base,"bounded growth acceleration");
        check(!CivicProcurement.affordable(38,100)&&CivicProcurement.affordable(31,61)&&!CivicProcurement.affordable(31,60),"standard lot only at current prices");
        System.out.println("PASS "+checks+" assertions");
    }
}
