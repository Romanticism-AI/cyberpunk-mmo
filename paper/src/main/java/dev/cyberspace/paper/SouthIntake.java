package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;

/** South industrial runoff catchment. Raw water is a different physical
 * reservoir, not an extra U02 draw. A purchased screen and actual mechanic
 * clear one finite batch from the retained surge basin. */
final class SouthIntake {
    static final int[] TERMINAL={20,65,199},APPROACH={20,65,200};
    static final int CLIENTS=26,PRIMARY_DRAW_TRIGGER=28,BATCH=32,MAX_BATCHES=3,SCREEN_COST=2,LABOR=8,RESERVE=40,SETUP=600;
    static final int SCREEN_PAY=SCREEN_COST*ResidentEconomy.Material.SCRAP.bid();
    private final ResidentStore s;private final ResidentEconomy e;private final UtilityService u;
    SouthIntake(ResidentStore s,ResidentEconomy e,UtilityService u){this.s=s;this.e=e;this.u=u;}
    record Screen(UUID player,int day,int cycle,int cash,int held,int credits){}
    record Service(UUID player,int day,int cycle,int ready,int credits){}
    int batches(int day){return day>=0&&day<Integer.MAX_VALUE&&s.global("south_day")==day+1?s.global("south_batches"):0;}
    int used(int day){return day>=0&&day<Integer.MAX_VALUE&&s.global("south_day")==day+1?s.global("south_used"):0;}
    int capacity(int day){return BATCH*batches(day);}
    int left(int day){return Math.max(0,capacity(day)-used(day));}
    boolean kit(){return s.global("south_screen")==1;}
    boolean demand(int day){return day>=0&&day<Integer.MAX_VALUE&&u.drawClients(day)>=CLIENTS&&u.usedDraws(day)>=PRIMARY_DRAW_TRIGGER;}
    private boolean shift(int tick){return tick>=0&&tick<=Integer.MAX_VALUE-SETUP&&tick%24000>=6000&&tick%24000<23000;}
    private boolean eligible(int day){return demand(day)&&s.global("south_day")<=day+1&&batches(day)<MAX_BATCHES&&(batches(day)==0||left(day)<=8);}
    Screen screenQuote(UUID p,int tick){
        synchronized(s){
            if(!shift(tick))return null;
            int day=tick/24000,cash=s.global("utility_cash"),held=s.get(p,"scrap"),credits=e.credits(p);
            if(!eligible(day)||kit()||s.global("south_escrow")!=0||cash<RESERVE+SCREEN_PAY+LABOR||held<SCREEN_COST||credits>Integer.MAX_VALUE-SCREEN_PAY||
                 e.intro(p)!=ResidentEconomy.CLAIMED||(e.career(p)!=ResidentEconomy.Career.TRADER&&e.career(p)!=ResidentEconomy.Career.RECOVERY))return null;
            return new Screen(p,day,batches(day),cash,held,credits);
        }
    }
    boolean supply(UUID p,Screen q,int tick)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(screenQuote(p,tick)))return false;
            return s.transact(p,Map.of("scrap",q.held,"credits",q.credits),Map.of("scrap",q.held-SCREEN_COST,"credits",q.credits+SCREEN_PAY),
                Map.of("utility_cash",q.cash,"south_screen",0,"south_escrow",0,"south_ready",s.global("south_ready")),
                Map.of("utility_cash",q.cash-SCREEN_PAY-LABOR,"south_screen",1,"south_escrow",LABOR,"south_ready",tick+SETUP));
        }
    }
    Service serviceQuote(UUID p,int tick){
        synchronized(s){
            if(!shift(tick))return null;
            int day=tick/24000,ready=s.global("south_ready"),balance=e.credits(p);
            if(!eligible(day)||!kit()||s.global("south_escrow")!=LABOR||ready==0||tick<ready||e.intro(p)!=ResidentEconomy.CLAIMED||e.career(p)!=ResidentEconomy.Career.MECHANIC||balance>Integer.MAX_VALUE-LABOR||
                e.delivery(p)!=null||e.mechanic(p)!=null||e.kitchen(p)||e.chemicalBusy(p)||s.get(p,"surplus_token")!=0||s.get(p,"night_supply_token")!=0||s.get(p,"utility_waste_token")!=0||s.get(p,"water_project_custody")!=0||s.get(p,"cleanup_kind")!=0)return null;
            return new Service(p,day,batches(day),ready,balance);
        }
    }
    boolean service(UUID p,Service q,int tick)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(serviceQuote(p,tick)))return false;
            int used=used(q.day);
            return s.transact(p,Map.of("credits",q.credits),Map.of("credits",q.credits+LABOR),
                Map.of("south_screen",1,"south_escrow",LABOR,"south_ready",q.ready,"south_day",s.global("south_day"),"south_batches",s.global("south_batches"),"south_used",s.global("south_used")),
                Map.of("south_screen",0,"south_escrow",0,"south_ready",0,"south_day",q.day+1,"south_batches",q.cycle+1,"south_used",used));
        }
    }
    /** The own ledger is exhausted independently; the same bottle and raw
     * water type are used by the existing treatment service. */
    boolean draw(UUID p,int tick)throws IOException{
        synchronized(s){
            if(tick<0)return false;int day=tick/24000,remaining=left(day);
            if(remaining<=0||e.intro(p)!=ResidentEconomy.CLAIMED)return false;
            Map<String,Integer> b=new HashMap<>(),a=new HashMap<>();
            if(!e.extraExchange(p,Map.of("bottle",-1,"raw_water",1),b,a))return false;
            int used=used(day);
            return s.transact(p,b,a,Map.of("south_day",day+1,"south_used",used),Map.of("south_used",used+1));
        }
    }
    String status(int tick){
        int day=tick/24000;
        String stock=left(day)+"/"+capacity(day)+" extracciones · "+batches(day)+"/"+MAX_BATCHES+" tandas";
        if(!demand(day))return stock+" · espera presión U02 ("+u.drawClients(day)+"/"+CLIENTS+" residentes)";
        if(batches(day)==MAX_BATCHES)return stock+" · límite de la balsa";
        if(!shift(tick))return stock+" · mantenimiento 06–23";
        if(!eligible(day))return stock+" · consume la reserva antes de abrir otra";
        return stock+" · "+(kit()?(tick<s.global("south_ready")?"Rejilla en preparación":"Rejilla lista para mecánico"):s.global("utility_cash")<RESERVE+SCREEN_PAY+LABOR?"Presupuesto insuficiente":"Falta rejilla de 2 CH");
    }
}
