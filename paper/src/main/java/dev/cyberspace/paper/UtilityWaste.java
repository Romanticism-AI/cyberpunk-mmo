package dev.cyberspace.paper;
import java.util.*;
import java.io.IOException;
/** Sealed by-product of actual U02 filtration. One funded disposal shift per
 * resident per active day, no wage creation or ordinary job/XP progression. */
final class UtilityWaste{
    static final int FILTERS=4,MAX_LOTS=12,PAY=8,SURPLUS_PAY=12,SURPLUS_THRESHOLD=120,RESERVE=60,MAX_CARRIERS=3,TRAVEL=600,TTL=6000;
    private static final UUID SYSTEM=new UUID(0,0);
    private final ResidentStore s;private final ResidentEconomy e;
    UtilityWaste(ResidentStore s,ResidentEconomy e){this.s=s;this.e=e;}
    int ready(){return s.global("utility_waste_ready");}
    int carriers(){return s.global("utility_waste_carriers");}
    /** Called inside the filtration transaction, never by a scheduler that
     * could manufacture residues without treating a bottle. Excess is ordinary
     * drainage, not extra player-payable loads. */
    static void filtered(ResidentStore s,Map<String,Integer> before,Map<String,Integer> after){
        int progress=s.global("utility_waste_progress"),ready=s.global("utility_waste_ready");
        boolean completion=progress+1>=FILTERS;
        before.put("utility_waste_progress",progress);
        after.put("utility_waste_progress",completion?0:progress+1);
        if(completion&&ready+s.global("utility_waste_carriers")<MAX_LOTS){
            before.put("utility_waste_ready",ready);after.put("utility_waste_ready",ready+1);
        }
    }
    record Offer(UUID player,int day,int ready,int cash,int carriers,int serial,int pay){}
    record Claim(int serial,int ready,int due,int day,int pay){}
    Claim claim(UUID p){
        int token=s.get(p,"utility_waste_token");
        int locked=s.get(p,"utility_waste_pay");
        return token==0?null:new Claim(token,s.get(p,"utility_waste_ready_at"),s.get(p,"utility_waste_due"),s.get(p,"utility_waste_day"),locked==0?PAY:locked);
    }
    int wage(){return s.global("utility_cash")>=SURPLUS_THRESHOLD?SURPLUS_PAY:PAY;}
    /** Validate actual escrow, including claims made before variable wages. */
    private boolean escrowMatches(int count,int escrow){
        int n=0,total=0;
        for(UUID p:s.accountsWith("utility_waste_token")){
            Claim c=claim(p);if(c==null||c.pay!=PAY&&c.pay!=SURPLUS_PAY)return false;
            n++;total+=c.pay;if(n>MAX_CARRIERS)return false;
        }
        return n==count&&total==escrow;
    }
    String status(UUID p,int tick){
        Claim c=claim(p);
        if(c!=null)return tick<c.ready?"En custodia · tránsito mínimo "+((c.ready-tick+19)/20)+" s":"Entregar en contenedor municipal";
        if(ready()==0)return "Sin residuos de filtración";
        if(s.global("utility_cash")<RESERVE+PAY)return "Reserva de mantenimiento protegida";
        if(carriers()>=MAX_CARRIERS)return "Todos los lotes de transporte ocupados";
        if(s.get(p,"utility_waste_paid_day")>tick/24000)return "Turno de transporte ya liquidado";
        return ready()+" lotes sellados · "+wage()+" cr por entrega";
    }
    Offer quote(UUID p,int tick){
        synchronized(s){
            if(tick<0||tick>Integer.MAX_VALUE-TTL||ready()<1||carriers()>=MAX_CARRIERS||
                s.global("utility_cash")<RESERVE+PAY||s.global("utility_waste_serial")==Integer.MAX_VALUE||
                e.intro(p)!=ResidentEconomy.CLAIMED||s.get(p,"utility_waste_paid_day")>tick/24000||claim(p)!=null||
                e.kitchen(p)||e.chemicalBusy(p)||e.mechanic(p)!=null||e.delivery(p)!=null||s.get(p,"pump_freight_token")!=0||s.get(p,"fosa_dispatch_token")!=0||s.get(p,"night_supply_token")!=0||s.get(p,"surplus_token")!=0||s.get(p,"water_project_custody")!=0||s.get(p,"cleanup_kind")!=0||e.credits(p)>Integer.MAX_VALUE-wage())return null;
            return new Offer(p,tick/24000,ready(),s.global("utility_cash"),carriers(),s.global("utility_waste_serial"),wage());
        }
    }
    boolean pickup(UUID p,Offer q,int tick)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(quote(p,tick)))return false;
            int escrow=s.global("utility_waste_escrow");
            if(!escrowMatches(q.carriers,escrow))throw new IOException("Waste escrow");
            return s.transact(p,Map.of("utility_waste_token",0),
                Map.of("utility_waste_token",q.serial+1,"utility_waste_ready_at",tick+TRAVEL,"utility_waste_due",tick+TTL,"utility_waste_day",q.day,"utility_waste_pay",q.pay),
                Map.of("utility_waste_ready",q.ready,"utility_waste_carriers",q.carriers,"utility_waste_serial",q.serial,"utility_cash",q.cash,"utility_waste_escrow",escrow),
                Map.of("utility_waste_ready",q.ready-1,"utility_waste_carriers",q.carriers+1,"utility_waste_serial",q.serial+1,"utility_cash",q.cash-q.pay,"utility_waste_escrow",escrow+q.pay));
        }
    }
    boolean deliver(UUID p,Claim q,int tick)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(claim(p))||tick<q.ready||tick>=q.due||e.credits(p)>Integer.MAX_VALUE-q.pay||s.get(p,"utility_waste_paid_day")>q.day)return false;
            int count=carriers(),escrow=s.global("utility_waste_escrow"),credits=e.credits(p);
            if(count<1||!escrowMatches(count,escrow))throw new IOException("Waste custody escrow");
            return s.transact(p,Map.of("utility_waste_token",q.serial,"credits",credits,"utility_waste_paid_day",s.get(p,"utility_waste_paid_day")),
                Map.of("utility_waste_token",0,"utility_waste_ready_at",0,"utility_waste_due",0,"utility_waste_day",0,"utility_waste_pay",0,"credits",credits+q.pay,"utility_waste_paid_day",q.day+1),
                Map.of("utility_waste_carriers",count,"utility_waste_escrow",escrow),Map.of("utility_waste_carriers",count-1,"utility_waste_escrow",escrow-q.pay));
        }
    }
    boolean release(UUID p,Claim q)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(claim(p)))return false;
            int count=carriers(),escrow=s.global("utility_waste_escrow"),cash=s.global("utility_cash"),stock=ready();
            if(count<1||!escrowMatches(count,escrow)||stock+count>MAX_LOTS||cash>Integer.MAX_VALUE-q.pay)throw new IOException("Waste refund invalid");
            return s.transact(p,Map.of("utility_waste_token",q.serial),
                Map.of("utility_waste_token",0,"utility_waste_ready_at",0,"utility_waste_due",0,"utility_waste_day",0,"utility_waste_pay",0),
                Map.of("utility_waste_carriers",count,"utility_waste_escrow",escrow,"utility_waste_ready",stock,"utility_cash",cash),
                Map.of("utility_waste_carriers",count-1,"utility_waste_escrow",escrow-q.pay,"utility_waste_ready",stock+1,"utility_cash",cash+q.pay));
        }
    }
    void expire(int tick)throws IOException{
        for(UUID p:s.accountsWith("utility_waste_token")){
            Claim c=claim(p);if(c!=null&&tick>=c.due&&!release(p,c))throw new IOException("Waste expiration");
        }
    }
}
