package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;
import dev.cyberspace.workshop.PaperDomainAccess;

/** Real flour/protein conversion, exact funded reservation, shared kitchen slot.
 * Pizza jobs are independent of raw meat purchases but not ordinary quota. */
public final class PizzaKitchen{
    private static final UUID SYSTEM=new UUID(0,0);
    private final ResidentStore s;private final ResidentEconomy e;
    public PizzaKitchen(ResidentStore s,ResidentEconomy e){this.s=s;this.e=e;}
    public int stock(){return s.global("pizza_stock");}
    public int flour(){return s.global("flour_stock");}
    public record Job(int serial,int ready,int due){}
    public Job job(UUID p){return s.get(p,"pizza_phase")==0?null:new Job(s.get(p,"pizza_serial"),s.get(p,"pizza_ready"),s.get(p,"pizza_due"));}
    public static int reservedGoods(ResidentStore s){return s.global("pizza_reserved")==1?s.global("pizza_goods"):0;}
    public static int cashHeadroom(ResidentStore s){return 4*s.global("kitchen_reserved")+3*s.global("pizza_reserved")+NightSupply.escrow(s);}
    private boolean inputs(){return stock()<4&&flour()>=1&&s.global("protein")>=2&&s.global("rations")>=12;}
    public boolean offer(UUID p,int tick,int day){
        return tick>=0&&tick<=Integer.MAX_VALUE-2400&&tick%24000>=6000&&tick%24000<18000&&new ProfessionalSpecialization(s,e).has(p,ProfessionalSpecialization.Node.COOK_SUPPLY)&&e.ordinaryAvailable(p,day)&&s.global("kitchen_reserved")==0&&s.global("pizza_reserved")==0&&s.global("kitchen_phase_done")<=tick/6000&&inputs()&&s.global("food_cash")>=3;
    }
    public boolean reserve(UUID p,int tick,int day)throws IOException{
        synchronized(s){
            if(!offer(p,tick,day))return false;
            int serial=s.get(p,"pizza_serial"),cash=s.global("food_cash"),duration=new ProfessionalSpecialization(s,e).cookTicks(p,100),due=Math.min(tick+2400,(tick/6000+1)*6000);
            if(serial==Integer.MAX_VALUE||due<=tick+duration)return false;
            // Reserve actual inputs and wage in the same commit. Capacity checks
            // account for outstanding ingredients until completion/cancellation.
            return s.transact(p,Map.of("pizza_phase",0,"pizza_serial",serial),Map.of("pizza_phase",1,"pizza_serial",serial+1,"pizza_ready",tick+duration,"pizza_due",due),
                Map.of("pizza_reserved",0,"pizza_goods",0,"food_cash",cash,"protein",s.global("protein"),"flour_stock",flour()),Map.of("pizza_reserved",1,"pizza_goods",1,"food_cash",cash-3,"protein",s.global("protein")-2,"flour_stock",flour()-1));
        }
    }
    public boolean finish(UUID p,Job q,int tick,int day)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(job(p))||tick<q.ready||tick>=q.due||e.remaining(p,day)==0||s.global("pizza_reserved")!=1||s.global("kitchen_reserved")!=0||stock()>=4||s.global("rations")<12||reservedGoods(s)==0&&!inputs()||s.global("kitchen_phase_done")>tick/6000||e.credits(p)>Integer.MAX_VALUE-3)return false;
            int old=s.get(p,"quota_day"),ordinary=s.get(p,"ordinary"),xp=e.xp(p),balance=e.credits(p),protein=s.global("protein"),waste=s.global("organic_waste"),goods=reservedGoods(s),take=1-goods;
            Map<String,Integer> before=new HashMap<>(Map.of("pizza_phase",1,"pizza_serial",q.serial,"credits",balance,"xp",xp,"quota_day",old,"ordinary",ordinary)),
                after=new HashMap<>(Map.of("pizza_phase",0,"pizza_ready",0,"pizza_due",0,"credits",balance+3,"xp",PaperDomainAccess.jobXp(xp,65,1),"quota_day",Math.max(old,day),"ordinary",(day>old?0:ordinary)+1));
            e.recordJob(p,before,after);e.addProfession(p,day,40+new ProfessionalSpecialization(s,e).cookXp(p,1),before,after);DistrictCampaign.proof(s,e,p,ResidentEconomy.Career.COOK,before,after);
            return s.transact(p,before,after,Map.of("pizza_reserved",1,"pizza_goods",goods,"flour_stock",flour(),"pizza_stock",stock(),"protein",protein,"kitchen_phase_done",s.global("kitchen_phase_done"),"organic_waste",waste),
                Map.of("pizza_reserved",0,"pizza_goods",0,"flour_stock",flour()-take,"pizza_stock",stock()+1,"protein",protein-2*take,"kitchen_phase_done",tick/6000+1,"organic_waste",Math.min(12,waste+1)));
        }
    }
    public boolean cancel(UUID p,Job q)throws IOException{
        synchronized(s){
            int cash=s.global("food_cash"),goods=reservedGoods(s),protein=s.global("protein"),flour=flour();
            if(q==null||!q.equals(job(p))||s.global("pizza_reserved")!=1||cash>Integer.MAX_VALUE-3||protein+2*goods>24||flour+goods>12)return false;
            return s.transact(p,Map.of("pizza_phase",1,"pizza_serial",q.serial),Map.of("pizza_phase",0,"pizza_ready",0,"pizza_due",0),Map.of("pizza_reserved",1,"pizza_goods",goods,"food_cash",cash,"protein",protein,"flour_stock",flour),Map.of("pizza_reserved",0,"pizza_goods",0,"food_cash",cash+3,"protein",protein+2*goods,"flour_stock",flour+goods));
        }
    }
    public void expire(int tick)throws IOException{for(UUID p:s.accountsWith("pizza_phase")){Job q=job(p);if(q!=null&&tick>=q.due)cancel(p,q);}}
    public record Meal(UUID p,int stock,int balance,int cash,int hunger){}
    public Meal quote(UUID p){
        synchronized(s){
            int stock=stock(),balance=e.credits(p),cash=s.global("food_cash"),hunger=s.get(p,"needs_init")==0?20:s.get(p,"hunger");
            return stock<1||balance<15||cash>Integer.MAX_VALUE-15-4*s.global("kitchen_reserved")-3*s.global("pizza_reserved")||hunger>=20?null:new Meal(p,stock,balance,cash,hunger);
        }
    }
    public boolean eat(UUID p,Meal q)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(quote(p)))return false;
            return s.transact(p,Map.of("credits",q.balance,"hunger",q.hunger,"food_time",s.get(p,"food_time")),Map.of("credits",q.balance-15,"hunger",Math.min(20,q.hunger+5),"food_time",0),
                Map.of("pizza_stock",q.stock,"food_cash",q.cash),Map.of("pizza_stock",q.stock-1,"food_cash",q.cash+15));
        }
    }
}
