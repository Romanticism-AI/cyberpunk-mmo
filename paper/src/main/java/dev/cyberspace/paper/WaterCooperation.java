package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;
import dev.cyberspace.workshop.PaperDomainAccess;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;
/** Real substrate, a single sealed shipment and three distinct professions.
 * No new potable water or infinite filtration charges. */
final class WaterCooperation {
    static final int COURIER_PAY=8,INSTALL_PAY=10,EXPIRY=48000;
    static final int[] DEPOT={139,65,128},INSPECTION=UrbanServices.Kind.WATER.pos();
    enum Step { SUPPLY,PICKUP,INSPECT,DELIVER,INSTALL }
    enum Phase { EMPTY,STORED,CARRYING,INSPECTED,DELIVERED }
    record Quote(UUID player,Step step,int serial,int grade,int day){}
    private static final UUID SYSTEM=new UUID(0,0);
    private final ResidentStore s;private final ResidentEconomy e;
    WaterCooperation(ResidentStore s,ResidentEconomy e){this.s=s;this.e=e;}
    Phase phase(){return Phase.values()[s.global("water_project_phase")];}
    int serial(){return s.global("water_project_serial");}
    int grade(){return s.global("water_project_grade");}
    private boolean open(){return s.global("story_stage")==DistrictCampaign.Stage.OPEN.ordinal();}
    private boolean shift(int tick){return tick%24000>=6000&&tick%24000<18000;}
    private boolean claimant(UUID p,int tick){return s.get(p,"water_project_custody")==serial()&&tick<s.global("water_project_due");}
    boolean hasCustody(UUID p,int tick){
        synchronized(s){return serial()>0&&(phase()==Phase.CARRYING||phase()==Phase.INSPECTED)&&claimant(p,tick);}
    }
    String status(int tick){
        if(!open())return "Requiere pacto colectivo";
        return switch(phase()){
            case EMPTY->s.global("filter_queued_grade")>0?"Repuesto G"+s.global("filter_queued_grade")+" instalado · espera cambio automático":s.global("water_project_day")>tick/24000?"Proyecto liquidado hoy":"Aduana Este · falta sustrato T3 original y demanda";
            case STORED->"Lote sellado en Aduana Este · Repartidor R2";
            case CARRYING->"En custodia · inspección en Las Agujas";
            case INSPECTED->"Sello verificado · entregar en U02";
            case DELIVERED->"U02 · Alquimista R3 acreditado · instalación sin perder cargas";
        };
    }
    Quote quote(UUID p,Step step,int requestedGrade,int tick,int today){
        synchronized(s){
            if(step==null||!open()||tick<0||tick>Integer.MAX_VALUE-EXPIRY||today<0||today==Integer.MAX_VALUE||e.intro(p)!=ResidentEconomy.CLAIMED)return null;
            var role=e.career(p);int funds=s.global("utility_cash"),g=grade();Phase phase=phase();
            if(step==Step.SUPPLY){
                int pay=PaperDomainAccess.filterPrice(requestedGrade);
                if(phase!=Phase.EMPTY||s.global("filter_queued_grade")!=0||serial()==Integer.MAX_VALUE||s.global("water_project_day")>tick/24000||!shift(tick)||requestedGrade<1||requestedGrade>3||
                    role!=RECOVERY&&role!=TRADER||e.rank(p)<3||!e.ordinaryAvailable(p,today)||s.get(p,"substrate_t3_g"+requestedGrade)<1||
                    funds<COURIER_PAY+INSTALL_PAY||!PaperDomainAccess.filterMayBuy(s.global("filter_charges"),s.global("filter_demand"),funds-COURIER_PAY-INSTALL_PAY,requestedGrade)||
                    e.credits(p)>Integer.MAX_VALUE-pay)return null;
                return new Quote(p,step,serial(),requestedGrade,tick/24000);
            }
            if(g<1||g>3||role==null||s.get(p,"water_project_supplier")==serial())return null;
            boolean logistics=role==LOGISTICS&&e.rank(p)>=2;
            boolean ok=switch(step){
                case PICKUP->phase==Phase.STORED&&shift(tick)&&logistics&&e.ordinaryAvailable(p,today);
                case INSPECT->phase==Phase.CARRYING&&logistics&&claimant(p,tick);
                case DELIVER->phase==Phase.INSPECTED&&logistics&&claimant(p,tick)&&e.ordinaryAvailable(p,today)&&e.credits(p)<=Integer.MAX_VALUE-COURIER_PAY&&s.global("water_project_wage")==COURIER_PAY+INSTALL_PAY;
                case INSTALL->phase==Phase.DELIVERED&&role==CHEMIST&&e.rank(p)>=3&&s.get(p,"chemistry_training")==3&&s.get(p,"water_project_courier")!=serial()&&
                    e.ordinaryAvailable(p,today)&&s.global("filter_queued_grade")==0&&s.global("water_project_wage")==INSTALL_PAY&&e.credits(p)<=Integer.MAX_VALUE-INSTALL_PAY;
                default->false;
            };
            return ok?new Quote(p,step,serial(),g,tick/24000):null;
        }
    }
    private void reward(UUID p,int day,int pay,int xp,Map<String,Integer>b,Map<String,Integer>a){
        int old=s.get(p,"quota_day"),used=s.get(p,"ordinary"),cash=e.credits(p);
        b.putAll(Map.of("credits",cash,"xp",e.xp(p),"quota_day",old,"ordinary",used));
        a.putAll(Map.of("credits",cash+pay,"xp",PaperDomainAccess.jobXp(e.xp(p),65,2),"quota_day",Math.max(old,day),"ordinary",(day>old?0:used)+1));
        e.recordJob(p,b,a);e.addProfessionTier(p,day,xp,3,b,a);
    }
    boolean settle(UUID p,Quote q,int tick,int day)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(quote(p,q.step,q.grade,tick,day)))return false;
            Map<String,Integer>b=new HashMap<>(),a=new HashMap<>(),wb=new HashMap<>(Map.of("water_project_phase",phase().ordinal(),"water_project_serial",serial())),wa=new HashMap<>();
            switch(q.step){
                case SUPPLY->{
                    String key="substrate_t3_g"+q.grade;int cash=s.global("utility_cash"),pay=PaperDomainAccess.filterPrice(q.grade);
                    if(!e.extraExchange(p,Map.of(key,-1),b,a))return false;reward(p,day,pay,60,b,a);a.put("water_project_supplier",serial()+1);
                    wb.put("utility_cash",cash);wb.put("water_project_wage",0);wa.putAll(Map.of("utility_cash",cash-pay-COURIER_PAY-INSTALL_PAY,"water_project_phase",Phase.STORED.ordinal(),"water_project_serial",serial()+1,"water_project_grade",q.grade,"water_project_wage",COURIER_PAY+INSTALL_PAY));
                }
                case PICKUP->{a.put("water_project_custody",serial());wa.putAll(Map.of("water_project_phase",Phase.CARRYING.ordinal(),"water_project_due",tick+EXPIRY));}
                case INSPECT->{b.put("water_project_custody",serial());wa.put("water_project_phase",Phase.INSPECTED.ordinal());}
                case DELIVER->{b.put("water_project_custody",serial());a.put("water_project_custody",0);a.put("water_project_courier",serial());reward(p,day,COURIER_PAY,72,b,a);wb.put("water_project_wage",COURIER_PAY+INSTALL_PAY);wa.putAll(Map.of("water_project_phase",Phase.DELIVERED.ordinal(),"water_project_due",0,"water_project_wage",INSTALL_PAY));}
                case INSTALL->{
                    reward(p,day,INSTALL_PAY,96,b,a);
                    int charges=s.global("filter_charges"),demand=s.global("filter_demand");
                    wb.putAll(Map.of("water_project_wage",INSTALL_PAY,"filter_charges",charges,"filter_demand",demand,"filter_queued_grade",0));
                    wa.putAll(Map.of("water_project_phase",0,"water_project_grade",0,"water_project_wage",0,"water_project_day",tick/24000+1,
                        "filter_charges",charges==0?PaperDomainAccess.filterCharges(q.grade):charges,
                        "filter_demand",charges==0?0:demand,"filter_queued_grade",charges==0?0:q.grade));
                }
            }
            return s.transact(p,b,a,wb,wa);
        }
    }
    void expire(int tick)throws IOException{
        synchronized(s){Phase phase=phase();int due=s.global("water_project_due");
            if((phase==Phase.CARRYING||phase==Phase.INSPECTED)&&tick>=due){
                // Invalidate all custody tokens for this shipment before a new pickup.
                // Exactly one old token can match; it must be cleared atomically with phase.
                for(UUID p:s.accountsWith("water_project_custody"))if(s.get(p,"water_project_custody")==serial()){
                    if(!s.transact(p,Map.of("water_project_custody",serial()),Map.of("water_project_custody",0),Map.of("water_project_phase",phase.ordinal(),"water_project_due",due),Map.of("water_project_phase",Phase.STORED.ordinal(),"water_project_due",0)))throw new IOException("Water custody");
                    return;
                }
                throw new IOException("Missing water courier");
            }
        }
    }
}
