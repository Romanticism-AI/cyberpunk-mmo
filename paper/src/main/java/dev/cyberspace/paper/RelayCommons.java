package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;
import dev.cyberspace.workshop.PaperDomainAccess;
/** Shared municipal signal restoration. Real materials and cash, exclusive
 * courier custody, no remote settlement or generated inventory. */
final class RelayCommons {
    static final int SUPPLY_PAY=30,TEST_PAY=10,WINDOW=24000,POWER=48000,CUSTODY=1800;
    enum Site{
        EXCHANGE(106,65,38),SWITCH(120,65,40),ANTENNA(95,80,54),BOARD(106,65,54);
        final int x,y,z;Site(int x,int y,int z){this.x=x;this.y=y;this.z=z;}
        int[] pos(){return new int[]{x,y,z};}
    }
    record State(int serial,int due,int tested,int poweredUntil,int startedDay,int custodyDue){}
    private final ResidentStore s;private final ResidentEconomy e;private final DistrictCampaign campaign;
    RelayCommons(ResidentStore s,ResidentEconomy e,DistrictCampaign campaign){this.s=s;this.e=e;this.campaign=campaign;}
    State state(){return new State(s.global("relay_commons_serial"),s.global("relay_commons_due"),s.global("relay_commons_tested"),s.global("relay_commons_power"),s.global("relay_commons_day"),s.global("relay_commons_custody_due"));}
    boolean powered(int tick){return tick>=0&&state().poweredUntil>tick;}
    String status(int tick){State q=state();return powered(tick)?"Red activa · "+((q.poweredUntil-tick+19)/20)+" s activos":q.due>tick?(q.tested==0||q.custodyDue<=tick?"Repuestos instalados · prueba A disponible":"Prueba A completa · prueba B en custodia"):"Red fuera de servicio";}
    private boolean eligible(UUID p,ResidentEconomy.Career career,int day){return day>=0&&e.intro(p)==ResidentEconomy.CLAIMED&&e.career(p)==career&&e.rank(p)>=2&&e.ordinaryAvailable(p,day)&&campaign.stage().ordinal()>=DistrictCampaign.Stage.NETWORK.ordinal();}
    boolean canSupply(UUID p,int tick,int day){
        synchronized(s){
            State q=state();return eligible(p,ResidentEconomy.Career.MECHANIC,day)&&tick>=0&&tick<=Integer.MAX_VALUE-WINDOW&&q.serial<Integer.MAX_VALUE&&!powered(tick)&&q.due<=tick&&q.startedDay<=tick/24000&&e.treasury()>=SUPPLY_PAY&&e.credits(p)<=Integer.MAX_VALUE-SUPPLY_PAY&&s.get(p,"scrap")>=1&&s.get(p,"component")>=1;
        }
    }
    boolean hasCustody(UUID p,int tick){
        synchronized(s){State q=state();return q.serial>0&&q.tested==1&&tick<q.due&&tick<q.custodyDue&&s.get(p,"relay_commons_custody")==q.serial&&s.get(p,"relay_commons_token")==q.custodyDue;}
    }
    boolean canTest(UUID p,Site site,int tick,int day){
        synchronized(s){
            State q=state();if(!eligible(p,ResidentEconomy.Career.LOGISTICS,day)||tick<0||tick>=q.due||tick>Integer.MAX_VALUE-POWER)return false;
            if(site==Site.SWITCH)return q.tested==0||q.custodyDue<=tick;
            return site==Site.ANTENNA&&hasCustody(p,tick)&&e.treasury()>=TEST_PAY&&e.credits(p)<=Integer.MAX_VALUE-TEST_PAY;
        }
    }
    boolean supply(UUID p,State expected,int tick,int day)throws IOException{
        synchronized(s){
            State q=state();int cash=e.treasury(),balance=e.credits(p),ch=s.get(p,"scrap"),el=s.get(p,"component");
            if(!q.equals(expected)||!canSupply(p,tick,day))return false;
            Map<String,Integer>b=new HashMap<>(Map.of("scrap",ch,"component",el)),a=new HashMap<>(Map.of("scrap",ch-1,"component",el-1));
            pay(p,day,SUPPLY_PAY,48,b,a);
            DistrictCampaign.proof(s,e,p,ResidentEconomy.Career.MECHANIC,b,a);
            return s.transact(p,b,a,Map.of("relay_commons_serial",q.serial,"relay_commons_due",q.due,"relay_commons_tested",q.tested,"market_budget",cash),Map.of("relay_commons_serial",q.serial+1,"relay_commons_due",tick+WINDOW,"relay_commons_tested",0,"relay_commons_day",tick/24000+1,"relay_commons_custody_due",0,"market_budget",cash-SUPPLY_PAY));
        }
    }
    boolean test(UUID p,Site site,State expected,int tick,int day)throws IOException{
        synchronized(s){
            State q=state();if(!q.equals(expected)||!canTest(p,site,tick,day))return false;
            int custody=s.get(p,"relay_commons_custody");
            if(site==Site.SWITCH&&(q.tested==0||q.custodyDue<=tick)){
                int due=Math.min(q.due,tick+CUSTODY);
                return s.transact(p,Map.of("relay_commons_custody",custody),Map.of("relay_commons_custody",q.serial,"relay_commons_token",due),Map.of("relay_commons_serial",q.serial,"relay_commons_tested",q.tested,"relay_commons_custody_due",q.custodyDue),Map.of("relay_commons_tested",1,"relay_commons_custody_due",due));
            }
            if(site!=Site.ANTENNA||q.tested!=1||custody!=q.serial||tick>=q.custodyDue||s.get(p,"relay_commons_token")!=q.custodyDue)return false;
            int cash=e.treasury(),balance=e.credits(p);if(cash<TEST_PAY||balance>Integer.MAX_VALUE-TEST_PAY)return false;
            Map<String,Integer>b=new HashMap<>(Map.of("relay_commons_custody",custody)),a=new HashMap<>(Map.of("relay_commons_custody",0));
            pay(p,day,TEST_PAY,48,b,a);DistrictCampaign.proof(s,e,p,ResidentEconomy.Career.LOGISTICS,b,a);
            return s.transact(p,b,a,Map.of("relay_commons_serial",q.serial,"relay_commons_tested",1,"relay_commons_due",q.due,"market_budget",cash),Map.of("relay_commons_tested",2,"relay_commons_due",0,"relay_commons_power",tick+POWER,"relay_commons_custody_due",0,"market_budget",cash-TEST_PAY));
        }
    }
    private void pay(UUID p,int day,int amount,int profession,Map<String,Integer>b,Map<String,Integer>a){
        int old=s.get(p,"quota_day"),used=s.get(p,"ordinary"),xp=e.xp(p),balance=e.credits(p);
        b.putAll(Map.of("credits",balance,"xp",xp,"quota_day",old,"ordinary",used));
        a.putAll(Map.of("credits",balance+amount,"xp",PaperDomainAccess.jobXp(xp,65,2),"quota_day",Math.max(day,old),"ordinary",(day>old?0:used)+1));
        e.recordJob(p,b,a);e.addProfessionTier(p,day,profession,2,b,a);
    }
}
