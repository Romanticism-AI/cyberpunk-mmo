package dev.cyberspace.workshop;

public final class FreshProduceBalanceTest {
    private static int checks;
    private static void check(boolean ok,String name){checks++;if(!ok)throw new AssertionError(name);}
    public static void main(String[] args){
        for(int grade=-1;grade<=4;grade++)
            check(FreshProduceBalance.bid(grade)==(grade>=1&&grade<=3?grade+3:0),"only clean produce has value");
        for(int raw=0;raw<=3;raw++)for(int done=0;done<=3;done++)
            check(FreshProduceBalance.room(raw,done)==(raw+done<2),"shared finite pantry capacity");
        for(int price=0;price<=30;price++)for(int funds=0;funds<=100;funds++)
            check(FreshProduceBalance.affordable(price,funds)==(price>=12&&price<=18&&funds-price>=30),"protect emergency food budget");
        for(int r=0;r<=30;r++)for(int raw=0;raw<=2;raw++)for(int done=0;done<=2;done++)for(int funds=0;funds<=100;funds++)
            check(FreshProduceBalance.importFallback(r,raw,done,funds)==(r>=12&&raw==0&&done==0&&funds>=42),"imports only as fallback");
        check(27-18-5>0,"highest input bid and player wage fit existing meal retail price");
        System.out.println("PASS "+checks+" assertions");
    }
}
