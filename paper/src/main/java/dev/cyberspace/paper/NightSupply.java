package dev.cyberspace.paper;
import java.util.*;
import java.io.IOException;
import dev.cyberspace.workshop.PaperDomainAccess;
/** A sealed municipal lot. Goods leave central stock at dispatch, never
 * become player-owned items, and survive expiry in the dispatch queue. */
final class NightSupply{
    static final int PAY=6,RATION_CAP=12,WATER_CAP=4,WINDOW=11000;
    private final ResidentStore s;private final ResidentEconomy e;
    NightSupply(ResidentStore s,ResidentEconomy e){this.s=s;this.e=e;}
    record Lot(int serial,int rations,int water,int deadline){}
    record Offer(UUID player,int serial,int rations,int water,int districtDay){}
    private int serial(){return s.global("night_supply_serial");}
    private int r(){return s.global("night_supply_rations");}
    private int w(){return s.global("night_supply_water");}
    private int phase(){return s.global("night_supply_phase");}
    Lot custody(UUID p){return phase()==2&&serial()>0&&s.get(p,"night_supply_token")==serial()?new Lot(serial(),r(),w(),s.global("night_supply_due")):null;}
    static int escrow(ResidentStore s){return s.global("night_supply_phase")==0?0:PAY;}
    private boolean eligible(UUID p,int day){return e.intro(p)==ResidentEconomy.CLAIMED&&e.career(p)==ResidentEconomy.Career.LOGISTICS&&e.ordinaryAvailable(p,day);}
    Offer quote(UUID p,int tick,int day){
        synchronized(s){
            if(tick<0||tick>Integer.MAX_VALUE-WINDOW||tick%24000<12000||tick%24000>=18000||!eligible(p,day)||phase()==2||serial()==Integer.MAX_VALUE)return null;
            int a=phase()==1?r():Math.min(4,Math.min(Math.max(0,s.global("rations")-8),Math.max(0,8-s.global("night_rations"))));
            int b=phase()==1?w():Math.min(2,Math.min(Math.max(0,s.global("drinking")-2),Math.max(0,WATER_CAP-s.global("night_drinking"))));
            if(phase()==0&&(s.global("night_supply_day")>tick/24000||s.global("food_cash")<PAY)||a+b==0)return null;
            return new Offer(p,serial(),a,b,tick/24000);
        }
    }
    boolean pickup(UUID p,Offer q,int tick,int day)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(quote(p,tick,day)))return false;
            int a=q.rations,b=q.water,old=serial(),next=old+1;
            Map<String,Integer> wb=new HashMap<>(Map.of("night_supply_phase",phase(),"night_supply_serial",old,"night_supply_rations",r(),"night_supply_water",w()));
            Map<String,Integer> wa=new HashMap<>(Map.of("night_supply_phase",2,"night_supply_serial",next,"night_supply_rations",a,"night_supply_water",b,"night_supply_due",tick/24000*24000+23000));
            if(phase()==0){int cash=s.global("food_cash"),rations=s.global("rations"),water=s.global("drinking");
                wb.putAll(Map.of("food_cash",cash,"rations",rations,"drinking",water));
                wa.putAll(Map.of("food_cash",cash-PAY,"rations",rations-a,"drinking",water-b));}
            return s.transact(p,Map.of("night_supply_token",0),Map.of("night_supply_token",next),wb,wa);
        }
    }
    boolean deliver(UUID p,Lot q,int tick,int day)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(custody(p))||tick>=q.deadline||!Canteen.nightShift(tick)||e.intro(p)!=ResidentEconomy.CLAIMED||e.career(p)!=ResidentEconomy.Career.LOGISTICS||e.remaining(p,day)==0||e.credits(p)>Integer.MAX_VALUE-PAY)return false;
            int nr=s.global("night_rations"),nw=s.global("night_drinking");
            if(nr+q.rations>RATION_CAP||nw+q.water>WATER_CAP)return false;
            int old=s.get(p,"quota_day"),used=s.get(p,"ordinary"),balance=e.credits(p);
            Map<String,Integer> before=new HashMap<>(Map.of("night_supply_token",q.serial,"credits",balance,"quota_day",old,"ordinary",used,"xp",e.xp(p)));
            Map<String,Integer> after=new HashMap<>(Map.of("night_supply_token",0,"credits",balance+PAY,"quota_day",Math.max(old,day),"ordinary",(day>old?0:used)+1,"xp",PaperDomainAccess.jobXp(e.xp(p),65,1)));
            e.recordJob(p,before,after);e.addProfession(p,day,36,before,after);DistrictCampaign.proof(s,e,p,ResidentEconomy.Career.LOGISTICS,before,after);
            return s.transact(p,before,after,Map.of("night_supply_phase",2,"night_supply_serial",q.serial,"night_rations",nr,"night_drinking",nw),
                Map.of("night_supply_phase",0,"night_supply_rations",0,"night_supply_water",0,"night_supply_due",0,"night_supply_day",tick/24000+1,"night_rations",nr+q.rations,"night_drinking",nw+q.water));
        }
    }
    boolean release(UUID p,Lot q)throws IOException{
        synchronized(s){return q!=null&&q.equals(custody(p))&&s.transact(p,Map.of("night_supply_token",q.serial),Map.of("night_supply_token",0),Map.of("night_supply_phase",2,"night_supply_serial",q.serial),Map.of("night_supply_phase",1,"night_supply_due",0));}
    }
    void expire(int tick)throws IOException{
        if(phase()!=2||tick<s.global("night_supply_due"))return;
        for(UUID p:s.accountsWith("night_supply_token")){Lot lot=custody(p);if(lot!=null){if(!release(p,lot))throw new IOException("Night supply custody");return;}}
        throw new IOException("Night supply owner missing");
    }
    String status(int tick){return switch(phase()){case 1->"Lote sellado en depósito · espera repartidor";case 2->"Lote en tránsito · entrega 18–23";default->s.global("night_supply_day")>tick/24000?"Reparto liquidado hoy":"Recogida 12–18 · excedente real del comedor";};}
}
