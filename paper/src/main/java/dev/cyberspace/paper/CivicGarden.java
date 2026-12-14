package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;
import static dev.cyberspace.paper.ResidentRoutine.*;

/** Shared emergency crop and civilian meal routes. Every NPC arrival has an
 * actual ledger effect; no harvest or voucher income from merely spawning. */
public final class CivicGarden{
    private static final UUID SYSTEM=new UUID(0,0);
    public static final Point PLOT=new Point(59,65,78),GARDEN=new Point(59,65,77),MARKET=ROOK_MARKET,FOOD=new Point(54,65,78);
    public enum Task{IDLE,PICKUP,PLANT,HARVEST,DELIVER}
    public record Crop(int started,int ready,int yield){}
    private final ResidentStore s;private final ResidentEconomy e;
    public CivicGarden(ResidentStore s,ResidentEconomy e){this.s=s;this.e=e;}
    public int stock(){return s.global("civic_stock");}public int cargo(){return s.global("civic_cargo");}
    public int nutrient(){return s.global("civic_nutrient");}
    public Crop crop(){int ready=s.global("civic_ready");return ready==0?null:new Crop(s.global("civic_started"),ready,s.global("civic_yield"));}
    private boolean shift(int tick){return tick>=0&&tick%24000>=6000&&tick%24000<18000;}
    private boolean needsPlant(int tick){
        return shift(tick)&&tick<=Integer.MAX_VALUE-4800&&s.global("rations")<=8&&s.global("civic_day")<=tick/24000&&crop()==null&&cargo()==0&&stock()<=2&&s.global("cultivation_packs")>0&&s.global("drinking")>1;
    }
    private boolean wantsNutrient(int tick){
        return needsPlant(tick)&&s.global("rations")<=4&&s.global("protein")<=2&&stock()==0&&nutrient()==0&&s.global("civic_purchase_day")<=tick/24000&&s.global("food_cash")>=50;
    }
    public record Supply(UUID resident,int day,int held,int balance,int cash){}
    public Supply quote(UUID p,int tick){
        synchronized(s){
            int held=s.get(p,"guano_clean"),balance=e.credits(p),cash=s.global("food_cash");
            if(!wantsNutrient(tick)||held<1||balance>Integer.MAX_VALUE-20)return null;
            return new Supply(p,tick/24000,held,balance,cash);
        }
    }
    public boolean procure(UUID p,Supply q,int tick,int day)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(quote(p,tick)))return false;
            Map<String,Integer> b=new HashMap<>(Map.of("guano_clean",q.held,"credits",q.balance)),a=new HashMap<>(Map.of("guano_clean",q.held-1,"credits",q.balance+20));
            if(e.career(p)==ResidentEconomy.Career.TRADER)e.addProfessionTier(p,day,18,2,b,a);
            return s.transact(p,b,a,Map.of("civic_nutrient",0,"food_cash",q.cash,"civic_purchase_day",s.global("civic_purchase_day")),
                Map.of("civic_nutrient",1,"food_cash",q.cash-20,"civic_purchase_day",q.day+1));
        }
    }
    public Task task(int tick){
        if(!shift(tick))return Task.IDLE;
        if(cargo()>0)return Task.DELIVER;
        Crop c=crop();if(c!=null)return tick>=c.ready?Task.HARVEST:Task.IDLE;
        if(needsPlant(tick))return nutrient()==1?Task.PICKUP:Task.PLANT;
        return Task.IDLE;
    }
    public Plan plan(int tick){
        return switch(task(tick)){
            case PICKUP->new Plan(MARKET,"Recoger nutriente vecinal",false);
            case PLANT->new Plan(GARDEN,"Sembrar huerto vecinal",false);
            case HARVEST->new Plan(GARDEN,"Recoger cosecha vecinal",false);
            case DELIVER->new Plan(FOOD,"Transportar cosecha al comedor",false);
            case IDLE->null;
        };
    }
    public Point origin(){return cargo()>0?GARDEN:nutrient()==2?MARKET:Role.ADA.work;}
    public boolean act(Task expected,int tick)throws IOException{
        synchronized(s){
            if(expected==null||expected!=task(tick)||expected==Task.IDLE)return false;
            switch(expected){
                case PICKUP:return s.transact(SYSTEM,Map.of(),Map.of(),Map.of("civic_nutrient",1),Map.of("civic_nutrient",2));
                case PLANT:{
                    boolean enriched=nutrient()==2&&stock()==0;int packs=s.global("cultivation_packs"),water=s.global("drinking");
                    return s.transact(SYSTEM,Map.of(),Map.of(),Map.of("civic_ready",0,"civic_day",s.global("civic_day"),"civic_nutrient",nutrient(),"cultivation_packs",packs,"drinking",water),
                        Map.of("civic_started",tick,"civic_ready",tick+(enriched?4080:4800),"civic_yield",Math.min(4-stock(),enriched?4:DistrictCampaign.civicPolicy(s)?3:2),"civic_day",tick/24000+1,"civic_nutrient",enriched?0:nutrient(),"cultivation_packs",packs-1,"drinking",water-1));
                }
                case HARVEST:{
                    Crop c=crop();return c!=null&&s.transact(SYSTEM,Map.of(),Map.of(),Map.of("civic_ready",c.ready,"civic_yield",c.yield,"civic_cargo",0),
                        Map.of("civic_ready",0,"civic_started",0,"civic_yield",0,"civic_cargo",c.yield));
                }
                case DELIVER:{
                    int n=cargo(),stock=stock();return stock+n<=4&&s.transact(SYSTEM,Map.of(),Map.of(),Map.of("civic_cargo",n,"civic_stock",stock),Map.of("civic_cargo",0,"civic_stock",stock+n));
                }
                default:return false;
            }
        }
    }
    public record Relief(UUID resident,int day,int stock,int hunger,int balance){}
    public Relief relief(UUID p,int tick){
        synchronized(s){
            int day=tick/24000,hunger=s.get(p,"needs_init")==0?20:s.get(p,"hunger"),balance=e.credits(p);
            return tick<0||stock()==0||s.global("rations")>4||hunger>10||balance>=12||s.get(p,"relief_day")>day?null:new Relief(p,day,stock(),hunger,balance);
        }
    }
    public boolean serve(UUID p,Relief q,int tick)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(relief(p,tick)))return false;
            return s.transact(p,Map.of("hunger",q.hunger,"relief_day",s.get(p,"relief_day"),"food_time",s.get(p,"food_time")),Map.of("hunger",q.hunger+2,"relief_day",q.day+1,"food_time",0),Map.of("civic_stock",q.stock),Map.of("civic_stock",q.stock-1));
        }
    }
    private int citizen(Role role){return switch(role){case INES->0;case RUI->1;case NIKA->2;case DANTE->3;default->-1;};}
    private String mealKey(Role r){return "civic_meal_"+r.name();}
    /** Four scheduled civilian vouchers, each 5 cr only if a ration is actually sold.
     * Community harvest is reserved for poor players before optional NPC consumption. */
    public boolean mealDue(Role role,int tick){
        int n=citizen(role),t=tick%24000;
        return n>=0&&tick>=0&&t>=10800+400*n&&t<14800&&s.global(mealKey(role))<=tick/24000&&
            (s.global("rations")>8&&s.global("food_cash")<=Integer.MAX_VALUE-5-PizzaKitchen.cashHeadroom(s)||s.global("rations")==0&&stock()>1);
    }
    public Plan mealPlan(Role role,int tick){return mealDue(role,tick)?new Plan(FOOD,"Recoger ración vecinal",false):null;}
    public boolean citizenMeal(Role role,int tick)throws IOException{
        synchronized(s){
            if(!mealDue(role,tick))return false;
            String key=mealKey(role);int r=s.global("rations"),cash=s.global("food_cash"),waste=s.global("organic_waste"),stock=stock();
            boolean paid=r>8;
            return s.transact(SYSTEM,Map.of(),Map.of(),Map.of(key,s.global(key),"rations",r,"food_cash",cash,"organic_waste",waste,"civic_stock",stock),
                Map.of(key,tick/24000+1,"rations",r-(paid?1:0),"food_cash",cash+(paid?5:0),"organic_waste",Math.min(12,waste+1),"civic_stock",stock-(paid?0:1)));
        }
    }
}
