package dev.cyberspace.paper;

import java.io.IOException;
import java.util.*;
import dev.cyberspace.workshop.PaperDomainAccess;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;

/** Recurring two-profession public project. Purchased original inputs and
 * reserved assembly wages remain in municipal custody across restarts. */
final class IndustrialCooperation {
    static final int SUPPLY_PAY=30,ASSEMBLY_PAY=14,DELAY=120;
    enum Step { SUPPLY, ASSEMBLE }
    record Quote(UUID player,Step step,int serial,int districtDay){}
    private final ResidentStore s;private final ResidentEconomy e;
    IndustrialCooperation(ResidentStore s,ResidentEconomy e){this.s=s;this.e=e;}
    int serial(){return s.global("cooperation_serial");}
    boolean pending(){return s.global("cooperation_pending")==1;}
    private boolean open(){return s.global("story_stage")==DistrictCampaign.Stage.OPEN.ordinal();}
    private boolean room(){return e.workshopKits()+(e.rookCargo()?1:0)+s.global("mechanic_reserved")<6;}
    private boolean shift(int tick){int t=tick%24000;return t>=6000&&t<18000;}
    String status(int tick){
        if(!open())return "Requiere pacto colectivo";
        if(pending())return tick<s.global("cooperation_ready")?"Lote en traslado municipal":!room()?"Lote sellado · taller lleno":"Lote sellado · falta mecánico R2";
        if(s.global("cooperation_day")>tick/24000)return "Proyecto completado hoy";
        if(e.workshopKits()>=3||!room()||e.workshopCash()<SUPPLY_PAY+ASSEMBLY_PAY)return "Sin demanda o presupuesto";
        return "Faltan materiales · Drenaje Sur 12–17";
    }
    Quote quote(UUID p,Step step,int tick,int today){
        synchronized(s){
            if(step==null||tick<0||tick>Integer.MAX_VALUE-DELAY||today<0||today==Integer.MAX_VALUE||!open()||e.intro(p)!=ResidentEconomy.CLAIMED||
                !e.ordinaryAvailable(p,today)||s.get(p,"cooperation_person_day")>today)return null;
            int day=tick/24000;
            var career=e.career(p);
            if(step==Step.SUPPLY){
                if(pending()||serial()==Integer.MAX_VALUE||s.global("cooperation_day")>day||!UrbanServices.Kind.INDUSTRY.regular(tick)||
                    career!=RECOVERY&&career!=TRADER||e.workshopKits()>=3||!room()||e.workshopCash()<SUPPLY_PAY+ASSEMBLY_PAY||
                    s.get(p,"scrap")<2||s.get(p,"component")<1||e.credits(p)>Integer.MAX_VALUE-SUPPLY_PAY)return null;
                return new Quote(p,step,serial(),day);
            }
            if(!pending()||career!=MECHANIC||e.rank(p)<2||!shift(tick)||tick<s.global("cooperation_ready")||!room()||
                s.global("cooperation_wage")!=ASSEMBLY_PAY||s.global("cooperation_ch")!=2||s.global("cooperation_el")!=1||
                s.get(p,"cooperation_supplier_serial")==serial()||e.credits(p)>Integer.MAX_VALUE-ASSEMBLY_PAY)return null;
            return new Quote(p,step,serial(),day);
        }
    }
    boolean settle(UUID p,Quote expected,int tick,int today)throws IOException{
        synchronized(s){
            if(expected==null||!expected.equals(quote(p,expected.step,tick,today)))return false;
            int pay=expected.step==Step.SUPPLY?SUPPLY_PAY:ASSEMBLY_PAY;
            int old=s.get(p,"quota_day"),used=s.get(p,"ordinary"),balance=e.credits(p),xp=e.xp(p);
            Map<String,Integer> b=new HashMap<>(Map.of("credits",balance,"quota_day",old,"ordinary",used,"xp",xp,"cooperation_person_day",s.get(p,"cooperation_person_day")));
            Map<String,Integer> a=new HashMap<>(Map.of("credits",balance+pay,"quota_day",Math.max(old,today),"ordinary",(today>old?0:used)+1,"xp",PaperDomainAccess.jobXp(xp,65,1),"cooperation_person_day",today+1));
            e.recordJob(p,b,a);e.addProfession(p,today,expected.step==Step.SUPPLY?36:60,b,a);
            Map<String,Integer> wb=new HashMap<>(Map.of("cooperation_pending",pending()?1:0,"cooperation_serial",serial()));
            Map<String,Integer> wa=new HashMap<>();
            if(expected.step==Step.SUPPLY){
                int ch=s.get(p,"scrap"),el=s.get(p,"component"),cash=e.workshopCash();
                b.put("scrap",ch);b.put("component",el);a.put("scrap",ch-2);a.put("component",el-1);a.put("cooperation_supplier_serial",serial()+1);
                wb.put("workshop_budget",cash);wb.put("cooperation_wage",0);wb.put("cooperation_ch",0);wb.put("cooperation_el",0);
                wa.putAll(Map.of("workshop_budget",cash-SUPPLY_PAY-ASSEMBLY_PAY,"cooperation_pending",1,"cooperation_serial",serial()+1,
                    "cooperation_wage",ASSEMBLY_PAY,"cooperation_ch",2,"cooperation_el",1,"cooperation_ready",tick+DELAY));
            }else{
                int stock=e.workshopKits();
                wb.putAll(Map.of("cooperation_wage",ASSEMBLY_PAY,"cooperation_ch",2,"cooperation_el",1,"workshop_kits",stock,"cooperation_day",s.global("cooperation_day")));
                wa.putAll(Map.of("cooperation_pending",0,"cooperation_wage",0,"cooperation_ch",0,"cooperation_el",0,"cooperation_ready",0,"workshop_kits",stock+1,"cooperation_day",expected.districtDay+1));
            }
            return s.transact(p,b,a,wb,wa);
        }
    }
}
