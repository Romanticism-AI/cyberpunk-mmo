package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;

/** Municipal purchase from the cooperative, sealed physical delivery to Ivo.
 * Producer and courier receive distinct portions of the one existing food
 * budget. Expiry returns the real lot to the annex, never to the producer. */
final class FosaDispatch{
    static final int LOT=4,PRODUCER_PAY=17,COURIER_PAY=6,RESERVE=30,TRAVEL=600,TTL=9000;
    private final ResidentStore s;private final ResidentEconomy e;
    FosaDispatch(ResidentStore s,ResidentEconomy e){this.s=s;this.e=e;}
    record Producer(UUID player,int day,int held,int credits,int cash,int rations,int serial){}
    record Offer(UUID player,int day,int serial){}
    record Lot(int serial,int ready,int due){}
    private int phase(){return s.global("fosa_dispatch_phase");}
    private int serial(){return s.global("fosa_dispatch_serial");}
    static int incoming(ResidentStore s){return s.global("fosa_dispatch_phase")==0?0:LOT;}
    static int escrow(ResidentStore s){return s.global("fosa_dispatch_phase")==0?0:COURIER_PAY;}
    private boolean shift(int tick){return tick>=0&&tick<=Integer.MAX_VALUE-TTL&&tick%24000>=6000&&tick%24000<16800;}
    Producer producer(UUID p,int tick){
        synchronized(s){
            if(!shift(tick))return null;
            int day=tick/24000,held=s.get(p,Canteen.PACKED_KEY),credits=e.credits(p),cash=s.global("food_cash"),rations=s.global("rations");
            if(phase()!=0||s.global("fosa_dispatch_escrow")!=0||serial()==Integer.MAX_VALUE||s.global("fosa_dispatch_day")>day||rations>4||held<LOT||cash<RESERVE+PRODUCER_PAY+COURIER_PAY||
                e.intro(p)!=ResidentEconomy.CLAIMED||e.career(p)!=ResidentEconomy.Career.COOK||credits>Integer.MAX_VALUE-PRODUCER_PAY)return null;
            return new Producer(p,day,held,credits,cash,rations,serial());
        }
    }
    boolean consign(UUID p,Producer q,int tick)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(producer(p,tick)))return false;
            return s.transact(p,Map.of(Canteen.PACKED_KEY,q.held,"credits",q.credits),Map.of(Canteen.PACKED_KEY,q.held-LOT,"credits",q.credits+PRODUCER_PAY),
                Map.of("fosa_dispatch_phase",0,"food_cash",q.cash,"fosa_dispatch_escrow",0,"fosa_dispatch_serial",q.serial),
                Map.of("fosa_dispatch_phase",1,"food_cash",q.cash-PRODUCER_PAY-COURIER_PAY,"fosa_dispatch_escrow",COURIER_PAY,"fosa_dispatch_serial",q.serial));
        }
    }
    boolean eligible(UUID p,int tick){
        return shift(tick)&&e.intro(p)==ResidentEconomy.CLAIMED&&e.career(p)==ResidentEconomy.Career.LOGISTICS&&s.get(p,"pump_freight_token")==0&&s.get(p,"fosa_dispatch_token")==0&&
            s.get(p,"night_supply_token")==0&&s.get(p,"surplus_token")==0&&s.get(p,"utility_waste_token")==0&&s.get(p,"water_project_custody")==0&&s.get(p,"cleanup_kind")==0&&
            !e.chemicalBusy(p)&&!e.kitchen(p)&&e.delivery(p)==null&&e.mechanic(p)==null&&e.credits(p)<=Integer.MAX_VALUE-COURIER_PAY;
    }
    Offer quote(UUID p,int tick){
        synchronized(s){return eligible(p,tick)&&phase()==1&&s.global("fosa_dispatch_escrow")==COURIER_PAY&&serial()<Integer.MAX_VALUE?new Offer(p,tick/24000,serial()):null;}
    }
    boolean pickup(UUID p,Offer q,int tick)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(quote(p,tick)))return false;int next=serial()+1;
            return s.transact(p,Map.of("fosa_dispatch_token",0),Map.of("fosa_dispatch_token",next),
                Map.of("fosa_dispatch_phase",1,"fosa_dispatch_serial",q.serial,"fosa_dispatch_escrow",COURIER_PAY),
                Map.of("fosa_dispatch_phase",2,"fosa_dispatch_serial",next,"fosa_dispatch_escrow",COURIER_PAY,"fosa_dispatch_ready",tick+TRAVEL,"fosa_dispatch_due",Math.min(tick+TTL,q.day*24000+18000)));
        }
    }
    Lot custody(UUID p){
        int token=s.get(p,"fosa_dispatch_token");return phase()==2&&token>0&&token==serial()?new Lot(token,s.global("fosa_dispatch_ready"),s.global("fosa_dispatch_due")):null;
    }
    boolean deliver(UUID p,Lot q,int tick)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(custody(p))||tick<q.ready||tick>=q.due||!Canteen.annexShift(tick)||s.global("fosa_dispatch_escrow")!=COURIER_PAY||e.credits(p)>Integer.MAX_VALUE-COURIER_PAY||s.global("fosa_dispatch_day")>tick/24000||e.intro(p)!=ResidentEconomy.CLAIMED||e.career(p)!=ResidentEconomy.Career.LOGISTICS)return false;
            int stock=s.global("rations"),balance=e.credits(p);
            if(stock>30-LOT)return false;
            return s.transact(p,Map.of("fosa_dispatch_token",q.serial,"credits",balance),Map.of("fosa_dispatch_token",0,"credits",balance+COURIER_PAY),
                Map.of("fosa_dispatch_phase",2,"fosa_dispatch_escrow",COURIER_PAY,"rations",stock,"fosa_dispatch_day",s.global("fosa_dispatch_day")),
                Map.of("fosa_dispatch_phase",0,"fosa_dispatch_escrow",0,"rations",stock+LOT,"fosa_dispatch_day",tick/24000+1,"fosa_dispatch_ready",0,"fosa_dispatch_due",0));
        }
    }
    boolean release(UUID p,Lot q)throws IOException{
        synchronized(s){return q!=null&&q.equals(custody(p))&&s.transact(p,Map.of("fosa_dispatch_token",q.serial),Map.of("fosa_dispatch_token",0),
            Map.of("fosa_dispatch_phase",2,"fosa_dispatch_serial",q.serial,"fosa_dispatch_escrow",COURIER_PAY),Map.of("fosa_dispatch_phase",1,"fosa_dispatch_ready",0,"fosa_dispatch_due",0));}
    }
    void expire(int tick)throws IOException{
        synchronized(s){
            if(phase()!=2||tick<s.global("fosa_dispatch_due"))return;
            for(UUID p:s.accountsWith("fosa_dispatch_token")){Lot q=custody(p);if(q!=null){if(!release(p,q))throw new IOException("Cooperative custody");return;}}
            throw new IOException("Cooperative custody owner missing");
        }
    }
    String status(int tick){return switch(phase()){
        case 1->"Lote sellado · 4 raciones · espera repartidor";
        case 2->"Lote en custodia · entrega en Ivo";
        default->s.global("fosa_dispatch_day")>tick/24000?"Encargo liquidado hoy":s.global("rations")>4?"Comedor con existencias":"Demanda crítica · 4 raciones · 17 cr productor / 6 cr transporte";
    };}
}
