package dev.cyberspace.paper;
import java.util.*;
import java.io.IOException;
/** A bounded outside scrap invoice. Existing market inventory enters custody;
 * only a completed delivery brings external payment. Separate reserve from
 * workshop deliveries prevents cancellation overflow or duplicate exports. */
final class SurplusFreight{
    static final int TRIGGER=22,SECOND_TRIGGER=26,MAX_INVOICES=2,LOT=8,WAGE=12,SECOND_WAGE=18,TRAVEL=900,TTL=9000;
    private final ResidentStore s;private final ResidentEconomy e;
    SurplusFreight(ResidentStore s,ResidentEconomy e){this.s=s;this.e=e;}
    record Offer(UUID player,int day,int stock,int serial,int round){int wage(){return round==0?WAGE:SECOND_WAGE;}}
    record Lot(int serial,int ready,int due,int day,int wage){}
    Lot custody(UUID p){
        int token=s.get(p,"surplus_token");
        return token==0?null:new Lot(token,s.get(p,"surplus_ready"),s.get(p,"surplus_due"),s.get(p,"surplus_day"),s.get(p,"surplus_wage")==0?WAGE:s.get(p,"surplus_wage"));
    }
    int reserved(){return s.global("surplus_reserved");}
    int completed(int day){return s.global("surplus_done")==day+1?Math.max(1,s.global("surplus_done_count")):0;}
    private boolean legacyCompleted(int day){return s.global("surplus_done")==day+1&&s.global("surplus_done_count")==0;}
    private int trigger(int day){return completed(day)==0?TRIGGER:SECOND_TRIGGER;}
    String status(int tick){
        int day=tick/24000,hour=tick%24000;
        if(reserved()>0)return "Lote de exportación en custodia";
        int done=completed(day);
        if(done>=MAX_INVOICES||legacyCompleted(day))return "Facturas liquidadas hoy · "+done+"/"+MAX_INVOICES;
        if(hour<6000||hour>=15600)return "Recogida 06–15:36";
        return e.stock(ResidentEconomy.Material.SCRAP)<trigger(day)?"Sin saturación del mercado · "+e.stock(ResidentEconomy.Material.SCRAP)+"/"+trigger(day)+" CH":"Factura "+(done+1)+"/"+MAX_INVOICES+" · "+LOT+" CH · "+(done==0?WAGE:SECOND_WAGE)+" cr de flete";
    }
    Offer quote(UUID p,int tick){
        synchronized(s){
            int stock=e.stock(ResidentEconomy.Material.SCRAP),serial=s.global("surplus_serial"),day=tick/24000;
            if(tick<0||tick>Integer.MAX_VALUE-TTL||tick%24000<6000||tick%24000>=15600||stock<trigger(day)||reserved()!=0||
                serial==Integer.MAX_VALUE||s.global("surplus_done")>day+1||legacyCompleted(day)||completed(day)>=MAX_INVOICES||s.get(p,"surplus_paid_day")>day||e.intro(p)!=ResidentEconomy.CLAIMED||e.career(p)!=ResidentEconomy.Career.LOGISTICS||
                custody(p)!=null||e.delivery(p)!=null||e.mechanic(p)!=null||e.kitchen(p)||e.chemicalBusy(p)||s.get(p,"pump_freight_token")!=0||s.get(p,"fosa_dispatch_token")!=0||s.get(p,"night_supply_token")!=0||s.get(p,"utility_waste_token")!=0||s.get(p,"water_project_custody")!=0||s.get(p,"cleanup_kind")!=0||e.treasury()>Integer.MAX_VALUE-LOT*ResidentEconomy.Material.SCRAP.bid()-(e.rookCargo()?32:0)||
                e.credits(p)>Integer.MAX_VALUE-(completed(day)==0?WAGE:SECOND_WAGE))return null;
            return new Offer(p,day,stock,serial,completed(day));
        }
    }
    boolean pickup(UUID p,Offer q,int tick)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(quote(p,tick)))return false;
            int due=Math.min(tick+TTL,tick/24000*24000+18000);
            return s.transact(p,Map.of("surplus_token",0),Map.of("surplus_token",q.serial+1,"surplus_ready",tick+TRAVEL,"surplus_due",due,"surplus_day",q.day,"surplus_wage",q.wage()),
                Map.of("market_scrap",q.stock,"surplus_reserved",0,"surplus_serial",q.serial),
                Map.of("market_scrap",q.stock-LOT,"surplus_reserved",LOT,"surplus_serial",q.serial+1));
        }
    }
    boolean deliver(UUID p,Lot q,int tick)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(custody(p))||tick<q.ready||tick>=q.due||reserved()!=LOT||s.global("surplus_serial")!=q.serial||s.get(p,"surplus_paid_day")>q.day||completed(q.day)>=MAX_INVOICES||q.wage!=WAGE&&q.wage!=SECOND_WAGE||q.wage==SECOND_WAGE&&completed(q.day)!=1)return false;
            int earnings=LOT*ResidentEconomy.Material.SCRAP.bid(),cash=e.treasury(),credits=e.credits(p);
            if(cash>Integer.MAX_VALUE-earnings-(e.rookCargo()?32:0)||credits>Integer.MAX_VALUE-q.wage)return false;
            return s.transact(p,Map.of("surplus_token",q.serial,"credits",credits),
                Map.of("surplus_token",0,"surplus_ready",0,"surplus_due",0,"surplus_day",0,"surplus_wage",0,"credits",credits+q.wage,"surplus_paid_day",q.day+1),
                Map.of("surplus_reserved",LOT,"market_budget",cash,"surplus_done",s.global("surplus_done"),"surplus_done_count",s.global("surplus_done_count")),
                Map.of("surplus_reserved",0,"market_budget",cash+earnings,"surplus_done",q.day+1,"surplus_done_count",completed(q.day)+1));
        }
    }
    boolean release(UUID p,Lot q)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(custody(p)))return false;
            int stock=e.stock(ResidentEconomy.Material.SCRAP);
            if(reserved()!=LOT||s.global("surplus_serial")!=q.serial||stock+LOT+s.global("cargo_reserved")>ResidentEconomy.Material.SCRAP.limit)throw new IOException("Export stock custody");
            return s.transact(p,Map.of("surplus_token",q.serial),Map.of("surplus_token",0,"surplus_ready",0,"surplus_due",0,"surplus_day",0,"surplus_wage",0),
                Map.of("surplus_reserved",LOT,"market_scrap",stock),Map.of("surplus_reserved",0,"market_scrap",stock+LOT));
        }
    }
    void expire(int tick)throws IOException{
        for(UUID p:s.accountsWith("surplus_token")){Lot lot=custody(p);if(lot!=null&&tick>=lot.due&&!release(p,lot))throw new IOException("Export expiry");}
    }
}
