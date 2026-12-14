package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;

/** Independent C02 emergency fund. No inventory wipe, no resurrection rewards,
 * no free food or implant recharge. Death and service payments are durable. */
public final class TraumaService{
    private static final UUID SYSTEM=new UUID(0,0);
    public static final int PLAN_PRICE=30,PLAN_DAYS=3,RESCUE=18,MAX_DEBT=36,TREAT=12,GRACE=100;
    private final ResidentStore s;private final ResidentEconomy e;
    public TraumaService(ResidentStore s,ResidentEconomy e)throws IOException{
        this.s=s;this.e=e;
        if(s.global("trauma_version")==0&&!s.transact(SYSTEM,Map.of(),Map.of(),Map.of("trauma_version",0),Map.of("trauma_version",1,"trauma_cash",80,"trauma_kits",4)))throw new IOException("Trauma init");
        if(s.global("trauma_version")!=1)throw new IOException("Trauma schema");
    }
    public int cash(){return s.global("trauma_cash");}public int kits(){return s.global("trauma_kits");}
    public int debt(UUID p){return s.get(p,"trauma_debt");}public int deaths(UUID p){return s.get(p,"trauma_deaths");}
    public boolean covered(UUID p,int day){return day>=0&&s.get(p,"trauma_coverage_until")>day&&s.get(p,"trauma_claims")==1;}
    public boolean injured(UUID p,int tick){return tick<s.get(p,"trauma_injury_until");}
    public boolean grace(UUID p,int tick){return tick<s.get(p,"trauma_grace_until");}
    public int injuryUntil(UUID p){return s.get(p,"trauma_injury_until");}
    public int coverageUntil(UUID p){return s.get(p,"trauma_coverage_until");}
    public int pending(UUID p){return s.get(p,"trauma_pending");}
    public int arrivalHealth(UUID p){return s.get(p,"trauma_arrival_hp");}
    public enum Deal{PLAN,CARE,DEBT}
    public record Quote(UUID player,Deal deal,int day,int price,int balance,int funds,int kits,int debt,int until,int claims,int injury){}
    public Quote quote(UUID p,Deal deal,int tick,boolean needsCare){
        synchronized(s){
            if(deal==null||tick<0||pending(p)!=0||e.intro(p)==ResidentEconomy.NEW)return null;
            int day=tick/24000,balance=e.credits(p),funds=cash(),stock=kits(),debt=debt(p),until=coverageUntil(p),claims=s.get(p,"trauma_claims"),injury=injuryUntil(p);
            int price=switch(deal){case PLAN->PLAN_PRICE;case CARE->TREAT;case DEBT->Math.min(12,debt);};
            if(price==0||balance<price||funds>Integer.MAX_VALUE-price||deal==Deal.PLAN&&(covered(p,day)||debt>0)||deal==Deal.CARE&&(!needsCare&&!injured(p,tick)||stock==0))return null;
            return new Quote(p,deal,day,price,balance,funds,stock,debt,until,claims,injury);
        }
    }
    public boolean settle(UUID p,Quote q,int tick,boolean needsCare)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(quote(p,q.deal,tick,needsCare)))return false;
            Map<String,Integer> b=new HashMap<>(Map.of("credits",q.balance)),a=new HashMap<>(Map.of("credits",q.balance-q.price));
            Map<String,Integer> wb=new HashMap<>(Map.of("trauma_cash",q.funds)),wa=new HashMap<>(Map.of("trauma_cash",q.funds+q.price));
            switch(q.deal){
                case PLAN->{b.put("trauma_coverage_until",q.until);b.put("trauma_claims",q.claims);a.put("trauma_coverage_until",q.day+PLAN_DAYS);a.put("trauma_claims",1);}
                case CARE->{b.put("trauma_injury_until",q.injury);a.put("trauma_injury_until",0);wb.put("trauma_kits",q.kits);wa.put("trauma_kits",q.kits-1);}
                case DEBT->{b.put("trauma_debt",q.debt);a.put("trauma_debt",q.debt-q.price);}
            }
            return s.transact(p,b,a,wb,wa);
        }
    }
    public boolean death(UUID p,int tick)throws IOException{
        synchronized(s){
            if(tick<0||tick>Integer.MAX_VALUE-2400||pending(p)!=0||deaths(p)==Integer.MAX_VALUE)return false;
            int day=tick/24000,stock=kits(),funds=cash(),balance=e.credits(p),debt=debt(p),serial=deaths(p)+1;
            boolean insured=covered(p,day)&&stock>0;
            int paid=insured?0:Math.min(RESCUE,Math.min(balance,Integer.MAX_VALUE-funds));
            Map<String,Integer> b=new HashMap<>(Map.of("trauma_pending",0,"trauma_deaths",serial-1,"credits",balance,"trauma_debt",debt)),
                a=new HashMap<>(Map.of("trauma_pending",serial,"trauma_deaths",serial,"credits",balance-paid,"trauma_debt",Math.min(MAX_DEBT,Math.min(MAX_DEBT,debt)+(insured?0:RESCUE-paid)),"trauma_arrival_hp",insured?12:8,"trauma_injury_until",tick+(insured?600:2400),"trauma_grace_until",0));
            if(insured){b.put("trauma_claims",1);a.put("trauma_claims",0);}
            // An expired pulse cannot be extended by dying. Shared cooldown stays.
            a.put("implant_pulse_until",0);a.put("tech_charge_ready",0);a.put("reload_pending",0);
            return s.transact(p,b,a,Map.of("trauma_cash",funds,"trauma_kits",stock),Map.of("trauma_cash",funds+paid,"trauma_kits",stock-(insured?1:0)));
        }
    }
    public boolean arrive(UUID p,int serial,int tick)throws IOException{
        synchronized(s){
            if(serial<=0||pending(p)!=serial||tick<0||tick>Integer.MAX_VALUE-GRACE)return false;
            return s.transact(p,Map.of("trauma_pending",serial),Map.of("trauma_pending",0,"trauma_grace_until",tick+GRACE,"trauma_arrival_hp",0),Map.of(),Map.of());
        }
    }
    public boolean restock(int day)throws IOException{
        synchronized(s){
            int marker=s.global("trauma_import_day");if(day<0||day==Integer.MAX_VALUE||marker>day)return false;
            int funds=cash(),stock=kits(),n=Math.min(2,Math.min(Math.max(0,4-stock),funds/6));
            return s.transact(SYSTEM,Map.of(),Map.of(),Map.of("trauma_import_day",marker,"trauma_cash",funds,"trauma_kits",stock),Map.of("trauma_import_day",day+1,"trauma_cash",funds-6*n,"trauma_kits",stock+n));
        }
    }
}
