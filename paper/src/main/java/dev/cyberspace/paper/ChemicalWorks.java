package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;
import dev.cyberspace.workshop.PaperDomainAccess;

/** Fictional effort-cell factory, with finite raw inputs, calibration and actual wages. */
public final class ChemicalWorks {
    private static final UUID SYSTEM=new UUID(0,0);
    private final ResidentStore s;private final ResidentEconomy e;
    public ChemicalWorks(ResidentStore s,ResidentEconomy e)throws IOException{
        this.s=s;this.e=e;
        if(s.global("chemical_version")==0&&!s.transact(SYSTEM,Map.of(),Map.of(),Map.of("chemical_version",0),Map.of("chemical_version",1,"chemical_raw",4,"chemical_calibration",2)))throw new IOException("Chemical initialization");
        if(s.global("chemical_version")!=1)throw new IOException("Chemical schema");
    }
    public int raw(){return s.global("chemical_raw");}
    public int stock(){return s.global("chemical_cells");}
    public int calibration(){return s.global("chemical_calibration");}
    public boolean trained(UUID p){return e.career(p)==ResidentEconomy.Career.CHEMIST&&s.get(p,"chemical_favors")==3;}
    private boolean hours(int tick){return tick>=0&&tick%24000>=6000&&tick%24000<12000;}
    private int prepared(int tick){return s.global("chemical_day")==tick/24000+1?s.global("chemical_prepared"):0;}
    private boolean inputs(int tick,int limit){
        return raw()>=2&&stock()+TerritorialContracts.goodsReserved(s,Factions.Side.QUIMIOBARONES)<6&&prepared(tick)<limit&&s.global("chemical_day")<=tick/24000+1&&
            (calibration()>0||s.global("chemical_boards")>0&&s.global("chemical_casings")>0);
    }
    public record Job(int serial,int ready,int due){}
    public Job job(UUID p){return s.get(p,"chemical_phase")==0?null:new Job(s.get(p,"chemical_serial"),s.get(p,"chemical_ready"),s.get(p,"chemical_due"));}
    public boolean offer(UUID p,int tick,int today){
        return hours(tick)&&tick<=Integer.MAX_VALUE-2400&&trained(p)&&Factions.score(s,p,Factions.Side.QUIMIOBARONES)>-12&&
            e.ordinaryAvailable(p,today)&&s.global("chemical_reserved")==0&&s.global("chemical_job_day")<=tick/24000&&
            tick%24000<=11879&&s.global("chemical_cash")>=3&&inputs(tick,3);
    }
    public boolean reserve(UUID p,int tick,int today)throws IOException{
        synchronized(s){
            int serial=s.get(p,"chemical_serial"),cash=s.global("chemical_cash");
            if(!offer(p,tick,today)||serial==Integer.MAX_VALUE)return false;
            int due=Math.min(tick+2400,tick-tick%24000+12000);
            return s.transact(p,Map.of("chemical_phase",0,"chemical_serial",serial),Map.of("chemical_phase",1,"chemical_serial",serial+1,"chemical_ready",tick+120,"chemical_due",due),
                Map.of("chemical_reserved",0,"chemical_cash",cash),Map.of("chemical_reserved",1,"chemical_cash",cash-3));
        }
    }
    private void conversion(int tick,Map<String,Integer> before,Map<String,Integer> after){
        int charges=calibration(),boards=s.global("chemical_boards"),casings=s.global("chemical_casings");
        before.putAll(Map.of("chemical_raw",raw(),"chemical_cells",stock(),"chemical_calibration",charges,"chemical_boards",boards,"chemical_casings",casings,"chemical_day",s.global("chemical_day"),"chemical_prepared",s.global("chemical_prepared")));
        after.putAll(Map.of("chemical_raw",raw()-2,"chemical_cells",stock()+1,"chemical_calibration",charges==0?11:charges-1,"chemical_boards",boards-(charges==0?1:0),"chemical_casings",casings-(charges==0?1:0),"chemical_day",tick/24000+1,"chemical_prepared",prepared(tick)+1));
        if(charges==0)AdvancedRecovery.residue(s,false,1,before,after);
    }
    public boolean finish(UUID p,Job expected,int tick,int today)throws IOException{
        synchronized(s){
            Job j=job(p);int balance=e.credits(p),old=s.get(p,"quota_day"),ordinary=s.get(p,"ordinary"),xp=e.xp(p);
            if(j==null||!j.equals(expected)||!hours(tick)||tick<j.ready||tick>=j.due||!trained(p)||Factions.score(s,p,Factions.Side.QUIMIOBARONES)<=-12||
                e.remaining(p,today)==0||s.global("chemical_reserved")!=1||!inputs(tick,3)||balance>Integer.MAX_VALUE-3)return false;
            Map<String,Integer> prev=new HashMap<>(Map.of("chemical_phase",1,"chemical_serial",j.serial,"credits",balance,"quota_day",old,"ordinary",ordinary,"xp",xp));
            Map<String,Integer> next=new HashMap<>(Map.of("chemical_phase",0,"chemical_ready",0,"chemical_due",0,"credits",balance+3,"quota_day",Math.max(old,today),"ordinary",(today>old?0:ordinary)+1,"xp",PaperDomainAccess.jobXp(xp,75,1)));
            e.recordJob(p,prev,next);
            e.addProfession(p,today,40,prev,next);Factions.award(s,p,Factions.Side.QUIMIOBARONES,6,tick/24000,prev,next);
            DistrictCampaign.proof(s,e,p,ResidentEconomy.Career.CHEMIST,prev,next);
            Map<String,Integer> wb=new HashMap<>(Map.of("chemical_reserved",1,"chemical_job_day",s.global("chemical_job_day"))),wa=new HashMap<>(Map.of("chemical_reserved",0,"chemical_job_day",tick/24000+1));
            conversion(tick,wb,wa);return s.transact(p,prev,next,wb,wa);
        }
    }
    public boolean cancel(UUID p,Job expected)throws IOException{
        synchronized(s){
            Job j=job(p);int cash=s.global("chemical_cash");
            if(j==null||!j.equals(expected)||s.global("chemical_reserved")!=1||cash>Integer.MAX_VALUE-3)return false;
            return s.transact(p,Map.of("chemical_phase",1,"chemical_serial",j.serial),Map.of("chemical_phase",0,"chemical_ready",0,"chemical_due",0),
                Map.of("chemical_reserved",1,"chemical_cash",cash),Map.of("chemical_reserved",0,"chemical_cash",cash+3));
        }
    }
    public void expire(int tick)throws IOException{for(UUID p:s.accountsWith("chemical_phase")){Job j=job(p);if(j!=null&&tick>=j.due)cancel(p,j);}}
    public boolean prepare(int tick)throws IOException{
        synchronized(s){
            int due=s.global("chemical_auto_due");
            if(!hours(tick)||tick<due||tick>Integer.MAX_VALUE-120||s.global("chemical_reserved")!=0||!inputs(tick,2))return false;
            // One autonomous batch each half-hour of district time, after the opening window for apprentices.
            if(tick%24000<9000)return false;
            Map<String,Integer> wb=new HashMap<>(Map.of("chemical_auto_due",due)),wa=new HashMap<>(Map.of("chemical_auto_due",tick+120));
            conversion(tick,wb,wa);return s.transact(SYSTEM,Map.of(),Map.of(),wb,wa);
        }
    }
    public boolean night(int day)throws IOException{
        synchronized(s){
            int marker=s.global("chemical_import_day");if(day<0||marker>day)return false;
            int cash=s.global("chemical_cash"),raw=raw(),cells=stock(),reserved=s.global("chemical_reserved");
            // Bounded external demand for genuine finished products; no subsidy or free raw refill.
            int sold=Math.min(Math.min(2,Math.max(0,cells-1)),Math.max(0,Integer.MAX_VALUE-cash-3*reserved-TerritorialContracts.cashHeadroom(s,Factions.Side.QUIMIOBARONES))/12);
            int budget=cash+12*sold,n=Math.min(Math.max(0,4-raw),budget/3);
            return s.transact(SYSTEM,Map.of(),Map.of(),Map.of("chemical_import_day",marker,"chemical_cash",cash,"chemical_raw",raw,"chemical_cells",cells),
                Map.of("chemical_import_day",day+1,"chemical_cash",budget-3*n,"chemical_raw",raw+n,"chemical_cells",cells-sold));
        }
    }
}
