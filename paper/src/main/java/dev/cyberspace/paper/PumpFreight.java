package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;

/** A funded procurement from Nela's actual purchased stock. The sealed kit
 * never becomes player inventory; it waits at the market on return/expiry.
 * Direct salvage and personal repair remain available while in transit. */
final class PumpFreight {
    static final int CH=2,EL=1,CH_TRIGGER=18,EL_TRIGGER=5,CLIENTS=26,MAX_DAILY=2,
        BROKER=5,COURIER=9,RESERVE=60,TRAVEL=600,TTL=3600;
    static final int VALUE=UtilityService.PUMP_REIMBURSE,TOTAL=VALUE+BROKER+COURIER+UtilityService.PUMP_LABOR;
    private final ResidentStore s;private final ResidentEconomy e;private final UtilityService u;
    PumpFreight(ResidentStore s,ResidentEconomy e,UtilityService u){this.s=s;this.e=e;this.u=u;}
    record Order(UUID player,int day,int round,int serial,int cash,int market,int ch,int el,int credits){}
    record Offer(UUID player,int day,int serial){}
    record Lot(int serial,int ready,int due){}
    private int phase(){return s.global("pump_freight_phase");}
    private int serial(){return s.global("pump_freight_serial");}
    int count(int day){return day>=0&&s.global("pump_freight_day")==day+1?s.global("pump_freight_count"):0;}
    boolean pending(){return phase()!=0;}
    private boolean escrowValid(){return s.global("pump_freight_escrow")==COURIER+UtilityService.PUMP_LABOR;}
    private boolean marketShift(int tick){return tick>=0&&tick<=Integer.MAX_VALUE-TTL&&tick%24000>=6000&&tick%24000<17400;}
    private boolean receiptShift(int tick){return tick>=0&&tick%24000>=6000&&tick%24000<23000;}
    boolean recentDemand(int day){return u.drawClients(day)>=CLIENTS||day>0&&(s.global("pump_high_demand_day")==day||s.global("pump_high_demand_day")==day+1);}
    private boolean demand(int day){return recentDemand(day)&&u.pumpCycles(day)<UtilityService.MAX_PUMP_CYCLES&&u.usedDraws(day)>=Math.max(8,u.partsTrigger(day)-8);}
    private boolean kitFree(){return !u.pumpKit()&&s.global("pump_parts_escrow")==0;}
    Order order(UUID p,int tick){
        synchronized(s){
            if(!marketShift(tick))return null;
            int day=tick/24000,ch=e.stock(ResidentEconomy.Material.SCRAP),el=e.stock(ResidentEconomy.Material.COMPONENT),cash=s.global("utility_cash"),market=e.treasury(),credits=e.credits(p);
            if(!demand(day)||!kitFree()||pending()||s.global("pump_freight_escrow")!=0||serial()>=Integer.MAX_VALUE-1||
                count(day)>=MAX_DAILY||s.global("pump_freight_day")>day+1||s.get(p,"pump_broker_day")>day||
                ch<CH_TRIGGER||el<EL_TRIGGER||cash<RESERVE+TOTAL||market>Integer.MAX_VALUE-VALUE-(e.rookCargo()?32:0)||
                credits>Integer.MAX_VALUE-BROKER||e.intro(p)!=ResidentEconomy.CLAIMED||e.career(p)!=ResidentEconomy.Career.TRADER)return null;
            return new Order(p,day,count(day),serial(),cash,market,ch,el,credits);
        }
    }
    boolean procure(UUID p,Order q,int tick)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(order(p,tick)))return false;
            return s.transact(p,Map.of("credits",q.credits),Map.of("credits",q.credits+BROKER,"pump_broker_day",q.day+1),
                Map.of("pump_freight_phase",0,"pump_freight_serial",q.serial,"pump_freight_escrow",0,"utility_cash",q.cash,"market_budget",q.market,"market_scrap",q.ch,"market_component",q.el),
                Map.of("pump_freight_phase",1,"pump_freight_serial",q.serial+1,"pump_freight_escrow",COURIER+UtilityService.PUMP_LABOR,
                    "utility_cash",q.cash-TOTAL,"market_budget",q.market+VALUE,"market_scrap",q.ch-CH,"market_component",q.el-EL,
                    "pump_freight_day",q.day+1,"pump_freight_count",q.round+1));
        }
    }
    boolean available(UUID p,int tick){
        return marketShift(tick)&&e.intro(p)==ResidentEconomy.CLAIMED&&e.career(p)==ResidentEconomy.Career.LOGISTICS&&
            s.get(p,"pump_freight_token")==0&&s.get(p,"pump_courier_day")<=tick/24000&&s.get(p,"fosa_dispatch_token")==0&&
            s.get(p,"night_supply_token")==0&&s.get(p,"surplus_token")==0&&s.get(p,"utility_waste_token")==0&&s.get(p,"water_project_custody")==0&&s.get(p,"cleanup_kind")==0&&
            !e.chemicalBusy(p)&&!e.kitchen(p)&&e.delivery(p)==null&&e.mechanic(p)==null&&e.credits(p)<=Integer.MAX_VALUE-COURIER;
    }
    Offer quote(UUID p,int tick){
        synchronized(s){return available(p,tick)&&phase()==1&&serial()<Integer.MAX_VALUE&&escrowValid()&&kitFree()&&u.pumpCycles(tick/24000)<UtilityService.MAX_PUMP_CYCLES?new Offer(p,tick/24000,serial()):null;}
    }
    boolean pickup(UUID p,Offer q,int tick)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(quote(p,tick)))return false;
            int next=q.serial+1;
            return s.transact(p,Map.of("pump_freight_token",0),Map.of("pump_freight_token",next),
                Map.of("pump_freight_phase",1,"pump_freight_serial",q.serial,"pump_freight_escrow",COURIER+UtilityService.PUMP_LABOR),
                Map.of("pump_freight_phase",2,"pump_freight_serial",next,"pump_freight_ready",tick+TRAVEL,"pump_freight_due",Math.min(tick+TTL,tick/24000*24000+23000)));
        }
    }
    Lot custody(UUID p){
        return phase()==2&&serial()>0&&s.get(p,"pump_freight_token")==serial()?new Lot(serial(),s.global("pump_freight_ready"),s.global("pump_freight_due")):null;
    }
    boolean deliver(UUID p,Lot q,int tick)throws IOException{
        synchronized(s){
            int balance=e.credits(p),day=tick/24000;
            if(q==null||!q.equals(custody(p))||!receiptShift(tick)||tick<q.ready||tick>=q.due||!escrowValid()||!kitFree()||
                s.get(p,"pump_courier_day")>day||e.intro(p)!=ResidentEconomy.CLAIMED||e.career(p)!=ResidentEconomy.Career.LOGISTICS||balance>Integer.MAX_VALUE-COURIER)return false;
            return s.transact(p,Map.of("pump_freight_token",q.serial,"credits",balance),Map.of("pump_freight_token",0,"credits",balance+COURIER,"pump_courier_day",day+1),
                Map.of("pump_freight_phase",2,"pump_freight_serial",q.serial,"pump_freight_escrow",COURIER+UtilityService.PUMP_LABOR,"pump_parts_kit",0,"pump_parts_escrow",0),
                Map.of("pump_freight_phase",0,"pump_freight_ready",0,"pump_freight_due",0,"pump_freight_escrow",0,"pump_parts_kit",1,"pump_parts_escrow",UtilityService.PUMP_LABOR));
        }
    }
    boolean release(UUID p,Lot q)throws IOException{
        synchronized(s){
            return q!=null&&q.equals(custody(p))&&escrowValid()&&s.transact(p,Map.of("pump_freight_token",q.serial),Map.of("pump_freight_token",0),
                Map.of("pump_freight_phase",2,"pump_freight_serial",q.serial),Map.of("pump_freight_phase",1,"pump_freight_ready",0,"pump_freight_due",0));
        }
    }
    void expire(int tick)throws IOException{
        if(phase()!=2||tick<s.global("pump_freight_due"))return;
        for(UUID p:s.accountsWith("pump_freight_token")){Lot q=custody(p);if(q!=null){if(!release(p,q))throw new IOException("Pump freight custody");return;}}
        throw new IOException("Pump freight owner missing");
    }
    String status(int tick){
        if(phase()==2)return "Kit hidráulico en tránsito · recepción U02";
        if(phase()==1)return kitFree()?"Kit sellado en Nela · espera repartidor":"Kit sellado · espera espacio en U02";
        if(!marketShift(tick))return "Mercado 06–17:24";
        int day=tick/24000;
        if(!demand(day))return "Espera demanda hidráulica real · "+u.drawClients(day)+"/"+CLIENTS+" residentes (o demanda verificada ayer) · preparar desde "+Math.max(8,u.partsTrigger(day)-8)+" extracciones";
        if(!kitFree())return "Kit público ya disponible";
        if(count(day)>=MAX_DAILY)return "Pedidos de hoy liquidados · "+count(day)+"/"+MAX_DAILY;
        if(e.stock(ResidentEconomy.Material.SCRAP)<CH_TRIGGER||e.stock(ResidentEconomy.Material.COMPONENT)<EL_TRIGGER)return "Sin excedente comercial CH/EL";
        return s.global("utility_cash")<RESERVE+TOTAL?"Reserva hidráulica protegida":"Preparar kit de 2 CH + 1 EL · "+BROKER+" cr";
    }
}
