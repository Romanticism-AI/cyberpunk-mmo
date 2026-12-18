package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;
import dev.cyberspace.workshop.PaperDomainAccess;

/** Finite food supply and player survival, in the same atomic ledger as all other services. */
public final class Canteen {
    private static final UUID SYSTEM=new UUID(0,0);
    private final ResidentStore s;
    private final ResidentEconomy e;
    public Canteen(ResidentStore store,ResidentEconomy economy)throws IOException{
        s=store;e=economy;
        if(s.global("food_version")==0&&!s.transact(SYSTEM,Map.of(),Map.of(),Map.of("food_version",0),
                Map.of("food_version",1,"food_cash",100,"rations",20,"protein",4,"drinking",4)))
            throw new IOException("Food initialization");
        if(s.global("food_version")!=1)throw new IOException("Food schema");
    }
    NightLocker locker(){return new NightLocker(s,e);}
    FosaDispatch dispatch(){return new FosaDispatch(s,e);}
    public int cash(){return s.global("food_cash");}
    public int rations(){return s.global("rations");}
    public int protein(){return s.global("protein");}
    public int waterStock(){return s.global("drinking");}
    public int nightRations(){return s.global("night_rations");}
    public int nightWater(){return s.global("night_drinking");}
    public int nightProtein(){return s.global("night_protein");}
    int rationsAt(int tick){return nightShift(tick)?nightRations():rations();}
    int proteinAt(int tick){return nightShift(tick)?nightProtein():protein();}
    private boolean batchFits(int tick){return nightShift(tick)?nightRations()+NightSupply.incomingRations(s)+2<=NightSupply.RATION_CAP:rations()<=28;}
    public record Needs(int thirst,int hunger,int exertion,int foodTime){}
    public Needs needs(UUID p){
        if(s.get(p,"needs_init")==0)return new Needs(20,20,0,0);
        return new Needs(s.get(p,"thirst"),s.get(p,"hunger"),s.get(p,"exertion"),s.get(p,"food_time"));
    }
    private Map<String,Integer> expected(UUID p,Needs n){
        return s.get(p,"needs_init")==0?Map.of("needs_init",0):Map.of("needs_init",1,"thirst",n.thirst,"hunger",n.hunger,"exertion",n.exertion,"food_time",n.foodTime);
    }
    private Map<String,Integer> fields(Needs n){return Map.of("needs_init",1,"thirst",n.thirst,"hunger",n.hunger,"exertion",n.exertion,"food_time",n.foodTime);}
    /** Caller batches online seconds. Offline time and deaths do not refill meters. */
    public record Elapsed(int seconds,int sprintSeconds){
        public Elapsed{if(seconds<=0||seconds>60||sprintSeconds<0||sprintSeconds>seconds)throw new IllegalArgumentException();}
    }
    public void advance(UUID p,int seconds,int sprintSeconds)throws IOException{
        advanceAll(Map.of(p,new Elapsed(seconds,sprintSeconds)));
    }
    /** One atomic snapshot for each bounded group instead of one fsync per resident. */
    public void advanceAll(Map<UUID,Elapsed> elapsed)throws IOException{
        if(elapsed.isEmpty())return;
        if(elapsed.size()>400)throw new IllegalArgumentException("Needs batch size");
        synchronized(s){
            Map<UUID,Map<String,Integer>> before=new HashMap<>(),after=new HashMap<>();
            for(var row:elapsed.entrySet()){
                UUID p=row.getKey();Elapsed time=row.getValue();Needs old=needs(p);
                int x=old.exertion+time.seconds+2*time.sprintSeconds,t=old.foodTime+time.seconds+time.sprintSeconds;
                Needs next=new Needs(Math.max(0,old.thirst-x/45),Math.max(0,old.hunger-t/120),x%45,t%120);
                before.put(p,expected(p,old));after.put(p,fields(next));
            }
            if(!s.transactGroup(before,after,Map.of(),Map.of()))throw new IOException("Needs conflict");
        }
    }
    static final int RATION_NUTRITION=4, RELIEF_NUTRITION=2, FRESH_NUTRITION=10;
    static final int PACKED_PRICE=6, PACKED_LIMIT=2, WALK_IN_RESERVE=2;
    static final String PACKED_KEY="packed_ration";
    public enum Purchase{RATION,WATER,RELIEF,FRESH}
    public record Quote(Purchase type,int credits,int cash,int rations,int water,int fresh,Needs needs,int day,boolean food,boolean drink,boolean returnBottle,boolean night){}
    public Quote quote(UUID p,Purchase type,int day){return quoteAt(p,type,day,false);}
    private Quote quoteAt(UUID p,Purchase type,int day,boolean night){
        synchronized(s){
            Needs n=needs(p);int balance=e.credits(p),cash=cash(),r=night?nightRations():rations(),w=night?nightWater():waterStock(),fresh=night?0:s.global("fresh_meal");
            if(type==null||day<0||day==Integer.MAX_VALUE)return null;
            if(type==Purchase.RATION&&(n.hunger==20||r<1||balance<5||cash>Integer.MAX_VALUE-5-PizzaKitchen.cashHeadroom(s)))return null;
            if(type==Purchase.WATER&&(n.thirst==20||w<1||balance<7||cash>Integer.MAX_VALUE-7-PizzaKitchen.cashHeadroom(s)))return null;
            boolean food=type==Purchase.RATION||type==Purchase.FRESH||type==Purchase.RELIEF&&n.hunger<20&&r>0;
            boolean drink=type==Purchase.WATER||type==Purchase.RELIEF&&n.thirst<20&&w>0;
            if(type==Purchase.RELIEF&&(!food&&!drink||balance>=12||PaperDomainAccess.level(e.xp(p))>4||s.get(p,"relief_day")>day))return null;
            if(type==Purchase.FRESH&&(n.hunger==20||fresh<1||balance<27||cash>Integer.MAX_VALUE-27-PizzaKitchen.cashHeadroom(s)))return null;
            // Imported potable water is a sealed unit. Its empty container
            // can enter the reuse loop, only if the resident has room.
            return new Quote(type,balance,cash,r,w,fresh,n,day,food,drink,drink&&e.fitsExtra(p,"bottle",1),night);
        }
    }
    public boolean consume(UUID p,Quote q,int day)throws IOException{return consumeAt(p,q,day,false);}
    private boolean consumeAt(UUID p,Quote q,int day,boolean night)throws IOException{
        synchronized(s){
            if(q==null||q.night!=night)return false;
            Quote current=quoteAt(p,q.type,day,night);
            if(current==null||q.credits!=current.credits||q.cash!=current.cash||q.rations!=current.rations||q.water!=current.water||q.fresh!=current.fresh||q.day!=current.day||
                q.needs.thirst!=current.needs.thirst||q.needs.hunger!=current.needs.hunger||
                q.food!=current.food||q.drink!=current.drink||q.returnBottle!=current.returnBottle)return false;
            Needs n=current.needs;
            int cost=switch(q.type){case RATION->5;case WATER->7;case RELIEF->0;case FRESH->27;};
            boolean food=q.food,drink=q.drink;
            boolean fresh=q.type==Purchase.FRESH;
            Needs next=new Needs(drink?Math.min(20,n.thirst+(q.type==Purchase.RELIEF?6:8)):n.thirst,food?Math.min(20,n.hunger+(fresh?FRESH_NUTRITION:q.type==Purchase.RELIEF?RELIEF_NUTRITION:RATION_NUTRITION)):n.hunger,drink?0:n.exertion,food?0:n.foodTime);
            Map<String,Integer> prev=new HashMap<>(expected(p,n)),after=new HashMap<>(fields(next));
            prev.put("credits",q.credits);after.put("credits",q.credits-cost);
            if(q.returnBottle&&!e.extraExchange(p,Map.of("bottle",1),prev,after))return false;
            if(q.type==Purchase.RELIEF){prev.put("relief_day",s.get(p,"relief_day"));after.put("relief_day",day+1);}
            String rk=night?"night_rations":"rations",wk=night?"night_drinking":"drinking";
            Map<String,Integer> wb=new HashMap<>(Map.of("food_cash",q.cash,rk,q.rations,wk,q.water));
            Map<String,Integer> wa=new HashMap<>(Map.of("food_cash",q.cash+cost,rk,q.rations-(food&&!fresh?1:0),wk,q.water-(drink?1:0)));
            if(!night){wb.put("fresh_meal",q.fresh);wa.put("fresh_meal",q.fresh-(fresh?1:0));}
            return s.transact(p,prev,after,wb,wa);
        }
    }
    /** Public kitchens buy real carried finished food only when their own
     * shelves are low. Payout is equal to walk-in price and below packed
     * retail; a buy/resell cycle necessarily loses money. */
    static final int RATION_SUPPLY_PAY=10,RATION_SUPPLY_RESERVE=30,FOOD_BARTER_LIMIT=2;
    public record RationSupply(UUID player,boolean night,int day,int held,int stock,int credits,int cash){}
    public RationSupply rationSupply(UUID p,int tick,boolean night){
        synchronized(s){
            if(tick<0||night!=nightShift(tick)||(!night&&(tick%24000<6000||tick%24000>=18000)))return null;
            var role=e.career(p);int held=s.get(p,PACKED_KEY),stock=rationsAt(tick),balance=e.credits(p),cash=cash();
            if(e.intro(p)!=ResidentEconomy.CLAIMED||(role!=ResidentEconomy.Career.COOK&&role!=ResidentEconomy.Career.TRADER)||held<2||
                stock>(night?4:8)||!batchFits(tick)||cash<RATION_SUPPLY_RESERVE+RATION_SUPPLY_PAY||balance>Integer.MAX_VALUE-RATION_SUPPLY_PAY)return null;
            return new RationSupply(p,night,tick/24000,held,stock,balance,cash);
        }
    }
    public boolean supplyRations(UUID p,RationSupply q,int tick,boolean night)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(rationSupply(p,tick,night)))return false;
            String key=night?"night_rations":"rations";
            return s.transact(p,Map.of(PACKED_KEY,q.held,"credits",q.credits),Map.of(PACKED_KEY,q.held-2,"credits",q.credits+RATION_SUPPLY_PAY),
                Map.of(key,q.stock,"food_cash",q.cash),Map.of(key,q.stock+2,"food_cash",q.cash-RATION_SUPPLY_PAY));
        }
    }
    /** Bounded payment in original scrap, never a free ration. The scrap
     * bid is 6 cr while a walk-in serving costs 5 cr. */
    public record MealBarter(UUID player,boolean night,int day,int balance,int scrap,int stock,int used,Needs needs){}
    public MealBarter mealBarter(UUID p,int tick,boolean night){
        synchronized(s){
            if(tick<0||night!=nightShift(tick)||(!night&&(tick%24000<6000||tick%24000>=18000)))return null;
            int day=tick/24000,marker=s.get(p,"meal_barter_day"),used=marker==day+1?s.get(p,"meal_barter_count"):0;
            int balance=e.credits(p),scrap=s.get(p,"scrap"),stock=rationsAt(tick);Needs n=needs(p);
            if(marker>day+1||used>=FOOD_BARTER_LIMIT||e.intro(p)!=ResidentEconomy.CLAIMED||balance>=5||scrap==0||stock==0||n.hunger==20)return null;
            return new MealBarter(p,night,day,balance,scrap,stock,used,n);
        }
    }
    public boolean barterMeal(UUID p,MealBarter q,int tick,boolean night)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(mealBarter(p,tick,night)))return false;
            Map<String,Integer> b=new HashMap<>(expected(p,q.needs)),a=new HashMap<>(fields(new Needs(q.needs.thirst,Math.min(20,q.needs.hunger+RATION_NUTRITION),q.needs.exertion,0)));
            b.putAll(Map.of("scrap",q.scrap,"credits",q.balance,"meal_barter_day",s.get(p,"meal_barter_day"),"meal_barter_count",s.get(p,"meal_barter_count")));
            a.putAll(Map.of("scrap",q.scrap-1,"meal_barter_day",q.day+1,"meal_barter_count",q.used+1));
            String key=night?"night_rations":"rations";
            return s.transact(p,b,a,Map.of(key,q.stock),Map.of(key,q.stock-1));
        }
    }
    /** A paid, portable serving from real counter stock. Two direct takeaways per
     * backpack; the last two servings remain available for on-site consumption.
     * The quoted account, site and district day cannot be substituted. */
    public record PackedQuote(UUID player,boolean night,int districtDay,int balance,int cash,int stock,int held){}
    public PackedQuote packedQuote(UUID p,int tick,boolean night){
        synchronized(s){
            if(tick<0||night!=nightShift(tick)||(!night&&(tick%24000<6000||tick%24000>=18000)))return null;
            int held=s.get(p,PACKED_KEY),balance=e.credits(p),cash=cash(),stock=night?nightRations():rations();
            if(held>=PACKED_LIMIT||stock<=WALK_IN_RESERVE||balance<PACKED_PRICE||cash>Integer.MAX_VALUE-PACKED_PRICE-PizzaKitchen.cashHeadroom(s)||!e.fitsExtra(p,PACKED_KEY,1))return null;
            return new PackedQuote(p,night,tick/24000,balance,cash,stock,held);
        }
    }
    public boolean pack(UUID p,PackedQuote q,int tick,boolean night)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(packedQuote(p,tick,night)))return false;
            Map<String,Integer> before=new HashMap<>(Map.of("credits",q.balance)),after=new HashMap<>(Map.of("credits",q.balance-PACKED_PRICE));
            if(!e.extraExchange(p,Map.of(PACKED_KEY,1),before,after))return false;
            String key=night?"night_rations":"rations";
            return s.transact(p,before,after,Map.of("food_cash",q.cash,key,q.stock),Map.of("food_cash",q.cash+PACKED_PRICE,key,q.stock-1));
        }
    }
    public boolean eatPacked(UUID p)throws IOException{
        synchronized(s){
            Needs n=needs(p);if(n.hunger==20)return false;
            Map<String,Integer> before=new HashMap<>(expected(p,n)),after=new HashMap<>();
            if(!e.extraExchange(p,Map.of(PACKED_KEY,-1),before,after))return false;
            after.putAll(fields(new Needs(n.thirst,Math.min(20,n.hunger+RATION_NUTRITION),n.exertion,0)));
            return s.transact(p,before,after,Map.of(),Map.of());
        }
    }
    /** Private prep bench: two actual original carcasses, a paid sanitation/
     * heat service, two carried rations. No municipal food stock, wages,
     * XP or ordinary quota. Local bench cooldown limits station occupancy. */
    static final int PRIVATE_FEE=2,PRIVATE_REST=600;
    public record PrivateQuote(UUID player,boolean night,int districtDay,int held,int packed,int credits,int cash,int next,int grade,int produceHeld,int quantity,boolean annex){}
    private static String privateMarker(boolean night,boolean annex){if(annex)return "annex_private_prep_next";return night?"night_private_prep_next":"central_private_prep_next";}
    public String privateStatus(int tick,boolean night){
        if(tick<0||night!=nightShift(tick)||(!night&&(tick%24000<6000||tick%24000>=18000)))return "Mesa cerrada";
        return tick<s.global(privateMarker(night,false))?"Mesa en limpieza · "+((s.global(privateMarker(night,false))-tick+19)/20)+" s":"Mesa disponible";
    }
    public PrivateQuote privateQuote(UUID p,int tick,boolean night){return privateQuote(p,tick,night,0,false);}
    /** A blended recipe links actual grower output to protein preparation.
     * Same shared bench and price; lowest available grade is consumed first. */
    public PrivateQuote mixedQuote(UUID p,int tick,boolean night){
        synchronized(s){for(int grade=1;grade<=3;grade++){var q=privateQuote(p,tick,night,grade,false);if(q!=null)return q;}return null;}
    }
    private static Map<String,Integer> privateIngredients(int grade){
        return grade==0?Map.of("rat_body",-2,PACKED_KEY,2):Map.of("rat_body",-2,"beet"+grade,-2,PACKED_KEY,4);
    }
    static boolean annexShift(int tick){return tick>=0&&tick%24000>=6000&&tick%24000<18000;}
    static final int[] ANNEX_BENCH={-10,65,59},ANNEX_APPROACH={-10,65,58};
    public String annexStatus(int tick){
        if(!annexShift(tick))return "Mesa cerrada · 06–18";
        int next=s.global(privateMarker(false,true));
        return tick<next?"Mesa en limpieza · "+((next-tick+19)/20)+" s":"Mesa disponible";
    }
    public PrivateQuote annexQuote(UUID p,int tick){return privateQuote(p,tick,false,0,true);}
    public PrivateQuote annexMixedQuote(UUID p,int tick){
        synchronized(s){for(int grade=1;grade<=3;grade++){var q=privateQuote(p,tick,false,grade,true);if(q!=null)return q;}return null;}
    }
    private PrivateQuote privateQuote(UUID p,int tick,boolean night,int grade,boolean annex){
        synchronized(s){
            if(tick<0||tick>Integer.MAX_VALUE-PRIVATE_REST||(annex?!annexShift(tick):night!=nightShift(tick)||(!night&&(tick%24000<6000||tick%24000>=18000))))return null;
            int held=s.get(p,"rat_body"),packed=s.get(p,PACKED_KEY),balance=e.credits(p),cash=cash(),next=s.global(privateMarker(night,annex));
            if(tick<next||held<2||balance<PRIVATE_FEE||cash>Integer.MAX_VALUE-PRIVATE_FEE-PizzaKitchen.cashHeadroom(s)||
                e.intro(p)!=ResidentEconomy.CLAIMED||e.career(p)!=ResidentEconomy.Career.COOK||e.kitchen(p)||
                !e.extraExchange(p,privateIngredients(grade),new HashMap<>(),new HashMap<>()))return null;
            return new PrivateQuote(p,night,tick/24000,held,packed,balance,cash,next,grade,grade==0?0:s.get(p,"beet"+grade),grade==0?2:4,annex);
        }
    }
    public boolean preparePrivate(UUID p,PrivateQuote q,int tick,boolean night)throws IOException{return preparePrivate(p,q,tick,night,false);}
    public boolean prepareAnnex(UUID p,PrivateQuote q,int tick)throws IOException{return preparePrivate(p,q,tick,false,true);}
    private boolean preparePrivate(UUID p,PrivateQuote q,int tick,boolean night,boolean annex)throws IOException{
        synchronized(s){
            if(q==null||q.grade<0||q.grade>3||!q.equals(privateQuote(p,tick,night,q.grade,annex)))return false;
            Map<String,Integer> before=new HashMap<>(Map.of("credits",q.credits)),after=new HashMap<>(Map.of("credits",q.credits-PRIVATE_FEE));
            if(!e.extraExchange(p,privateIngredients(q.grade),before,after))return false;
            String marker=privateMarker(night,annex);
            return s.transact(p,before,after,Map.of("food_cash",q.cash,marker,q.next),
                Map.of("food_cash",q.cash+PRIVATE_FEE,marker,tick+PRIVATE_REST));
        }
    }
    /** Bottle exchange and survival state commit together, no native item cloning. */
    public record Drink(boolean consumed,boolean sick,boolean poison){}
    public Drink drinkBottle(UUID p,boolean dirty,int illnessRoll,int poisonRoll)throws IOException{
        if(illnessRoll<0||illnessRoll>=100||poisonRoll<0||poisonRoll>=100)throw new IllegalArgumentException();
        synchronized(s){
            Needs n=needs(p);if(n.thirst==20)return new Drink(false,false,false);
            Map<String,Integer> prev=new HashMap<>(expected(p,n)),next=new HashMap<>();
            String waterKey=dirty?"raw_water":"clean_water";
            if(!e.extraExchange(p,Map.of(waterKey,-1,"bottle",1),prev,next)){
                // A full pack must not make carried water undrinkable. Discard
                // the empty container when it cannot occupy a ledger slot.
                prev=new HashMap<>(expected(p,n));next=new HashMap<>();
                if(!e.extraExchange(p,Map.of(waterKey,-1),prev,next))return new Drink(false,false,false);
            }
            boolean sick=dirty&&illnessRoll<65,poison=dirty&&poisonRoll<25;
            next.putAll(fields(new Needs(Math.max(0,Math.min(20,n.thirst+(dirty?(sick?-1:3):8))),Math.max(0,n.hunger-(sick?2:0)),0,n.foodTime)));
            boolean done=s.transact(p,prev,next,Map.of(),Map.of());
            return new Drink(done,done&&sick,done&&poison);
        }
    }
    /** One clean harvested vegetable is edible without a staffed vendor.
     * Grade changes its commercial value, not the basic nutrition. */
    public boolean eatProduce(UUID p,int grade)throws IOException{
        synchronized(s){
            if(grade<1||grade>3)return false;
            Needs n=needs(p);if(n.hunger==20)return false;
            String key="beet"+grade;
            Map<String,Integer> before=new HashMap<>(expected(p,n)),after=new HashMap<>();
            if(!e.extraExchange(p,Map.of(key,-1),before,after))return false;
            after.putAll(fields(new Needs(n.thirst,Math.min(20,n.hunger+2),n.exertion,0)));
            return s.transact(p,before,after,Map.of(),Map.of());
        }
    }
    public record Kitchen(int serial,int ready,int due){}
    public Kitchen job(UUID p){return s.get(p,"kitchen_phase")==0?null:new Kitchen(s.get(p,"kitchen_serial"),s.get(p,"kitchen_ready"),s.get(p,"kitchen_due"));}
    static final int CRITICAL_RATIONS=8, MAX_BATCHES=3, BATCH_REST=600;
    int batches(int tick){return s.global("ration_batch_phase")==tick/6000+1?s.global("ration_batch_count"):0;}
    boolean surge(UUID p,int tick){
        return e.intro(p)==ResidentEconomy.CLAIMED&&e.career(p)==ResidentEconomy.Career.COOK&&rationsAt(tick)<=CRITICAL_RATIONS&&
            batches(tick)>0&&batches(tick)<MAX_BATCHES&&tick>=s.global("ration_batch_next");
    }
    static boolean nightShift(int tick){return tick>=0&&UrbanServices.Kind.FOOD.regular(tick);}
    public Quote nightQuote(UUID p,Purchase type,int tick){
        if(!nightShift(tick)||type==Purchase.FRESH)return null;
        return quoteAt(p,type,tick/24000,true);
    }
    public boolean consumeNight(UUID p,Quote q,int tick)throws IOException{
        synchronized(s){return q!=null&&nightQuote(p,q.type,tick)!=null&&consumeAt(p,q,tick/24000,true);}
    }
    public boolean offer(UUID p,int day,int tick){
        boolean night=nightShift(tick),shift=tick>=0&&tick%24000>=6000&&tick%24000<18000;
        return tick>=0&&tick<=Integer.MAX_VALUE-2400&&(shift||night&&nightRations()<=CRITICAL_RATIONS&&e.intro(p)==ResidentEconomy.CLAIMED&&e.career(p)==ResidentEconomy.Career.COOK)&&e.ordinaryAvailable(p,day)&&(e.intro(p)!=ResidentEconomy.CLAIMED||e.career(p)==ResidentEconomy.Career.COOK)
            &&s.global("kitchen_reserved")==0&&s.global("pizza_reserved")==0&&(s.global("kitchen_phase_done")<=tick/6000||surge(p,tick))&&rationsAt(tick)<=18&&batchFits(tick)&&proteinAt(tick)>=2&&cash()>=4;
    }
    public boolean reserve(UUID p,int day,int tick)throws IOException{
        synchronized(s){
            if(!offer(p,day,tick))return false;
            String pk=nightShift(tick)?"night_protein":"protein";
            int serial=s.get(p,"kitchen_serial"),protein=s.global(pk),cash=cash(),due=Math.min(tick+2400,(tick/6000+1)*6000);
            if(nightShift(tick))due=Math.min(due,tick/24000*24000+UrbanServices.Kind.FOOD.end);
            int duration=new ProfessionalSpecialization(s,e).cookTicks(p,100);
            if(serial==Integer.MAX_VALUE||due<=tick+duration)return false;
            return s.transact(p,Map.of("kitchen_phase",0,"kitchen_serial",serial),Map.of("kitchen_phase",1,"kitchen_serial",serial+1,"kitchen_ready",tick+duration,"kitchen_due",due),
                Map.of("kitchen_reserved",0,pk,protein,"food_cash",cash),Map.of("kitchen_reserved",1,pk,protein-2,"food_cash",cash-4));
        }
    }
    public boolean finish(UUID p,Kitchen j,int day,int tick)throws IOException{
        synchronized(s){
            if(j==null||!j.equals(job(p))||tick<j.ready||tick>=j.due||e.remaining(p,day)==0||!batchFits(tick)||s.global("kitchen_reserved")!=1||e.credits(p)>Integer.MAX_VALUE-4||
                batches(tick)>=MAX_BATCHES||s.global("kitchen_phase_done")>tick/6000&&!surge(p,tick))return false;
            int old=s.get(p,"quota_day"),ordinary=s.get(p,"ordinary"),xp=e.xp(p),balance=e.credits(p),r=rationsAt(tick);
            String rk=nightShift(tick)?"night_rations":"rations";
            Map<String,Integer> prev=new HashMap<>(Map.of("kitchen_phase",1,"kitchen_serial",j.serial,"credits",balance,"xp",xp,"quota_day",old,"ordinary",ordinary));
            Map<String,Integer> next=new HashMap<>(Map.of("kitchen_phase",0,"kitchen_ready",0,"kitchen_due",0,"credits",balance+4,"xp",PaperDomainAccess.jobXp(xp,55,1),"quota_day",Math.max(old,day),"ordinary",(day>old?0:ordinary)+1));
            e.recordJob(p,prev,next);
            if(e.intro(p)==ResidentEconomy.ACTIVE){prev.put("intro",1);next.put("intro",2);}
            if(e.career(p)==ResidentEconomy.Career.COOK){
                int px=e.professionalXp(p),earned=s.get(p,"profession_today"),pd=s.get(p,"profession_day");
                int[] v=PaperDomainAccess.professional(px,earned,pd,day,36+new ProfessionalSpecialization(s,e).cookXp(p,2));
                prev.put("profession_xp",px);prev.put("profession_today",earned);prev.put("profession_day",pd);
                next.put("profession_xp",v[0]);next.put("profession_today",v[1]);next.put("profession_day",v[2]);
                DistrictCampaign.proof(s,e,p,ResidentEconomy.Career.COOK,prev,next);
            }
            return s.transact(p,prev,next,Map.of("kitchen_reserved",1,rk,r,"kitchen_phase_done",s.global("kitchen_phase_done"),"organic_waste",s.global("organic_waste"),
                    "ration_batch_phase",s.global("ration_batch_phase"),"ration_batch_count",s.global("ration_batch_count"),"ration_batch_next",s.global("ration_batch_next")),
                Map.of("kitchen_reserved",0,rk,r+2,"kitchen_phase_done",tick/6000+1,"organic_waste",Math.min(12,s.global("organic_waste")+1),
                    "ration_batch_phase",tick/6000+1,"ration_batch_count",batches(tick)+1,"ration_batch_next",tick+BATCH_REST));
        }
    }
    public boolean cancel(UUID p,Kitchen j)throws IOException{
        synchronized(s){
            if(j==null||!j.equals(job(p)))return false;
            String pk=nightShift(j.ready())?"night_protein":"protein";
            int cash=cash(),protein=s.global(pk);
            if(protein>(nightShift(j.ready())?10:22)||cash>Integer.MAX_VALUE-4||s.global("kitchen_reserved")!=1)throw new IOException("Kitchen escrow");
            return s.transact(p,Map.of("kitchen_phase",1,"kitchen_serial",j.serial),Map.of("kitchen_phase",0,"kitchen_ready",0,"kitchen_due",0),
                Map.of("kitchen_reserved",1,pk,protein,"food_cash",cash),Map.of("kitchen_reserved",0,pk,protein+2,"food_cash",cash+4));
        }
    }
    /** Late-shift civilian safety net, using the same escrow and production cap.
     * A staffed counter invokes this; no offline or player-owned payout. */
    boolean civilianCookDue(int tick){
        synchronized(s){
            if(tick<0||tick>Integer.MAX_VALUE-24000)return false;
            boolean night=nightShift(tick);int hour=tick%24000,site=night?2:1;
            int end=tick/24000*24000+(night?23000:18000),ready=s.global("civilian_kitchen_ready");
            if(ready!=0)return s.global("civilian_kitchen_site")==site&&tick>=ready&&tick<s.global("civilian_kitchen_due")&&batchFits(tick);
            String marker=night?"civilian_night_cook_day":"civilian_central_cook_day";
            return hour>=(night?22000:16800)&&tick+100<end&&s.global(marker)<=tick/24000&&rationsAt(tick)<=4&&batchFits(tick)&&proteinAt(tick)>=2&&cash()>=4&&
                s.global("kitchen_reserved")==0&&s.global("pizza_reserved")==0&&batches(tick)<MAX_BATCHES&&
                (s.global("kitchen_phase_done")<=tick/6000||batches(tick)>0&&tick>=s.global("ration_batch_next"));
        }
    }
    boolean civilianCook(int tick)throws IOException{
        synchronized(s){
            if(!civilianCookDue(tick))return false;
            boolean night=nightShift(tick);int site=night?2:1;
            int end=tick/24000*24000+(night?23000:18000),ready=s.global("civilian_kitchen_ready");
            String pk=night?"night_protein":"protein",rk=night?"night_rations":"rations";
            String marker=night?"civilian_night_cook_day":"civilian_central_cook_day";
            if(ready!=0){
                if(s.global("civilian_kitchen_site")!=site||tick<ready||tick>=s.global("civilian_kitchen_due")||!batchFits(tick))return false;
                int r=rationsAt(tick),waste=s.global("organic_waste");
                Map<String,Integer> before=new HashMap<>(Map.of("kitchen_reserved",1,"civilian_kitchen_ready",ready,"civilian_kitchen_site",site,rk,r,marker,s.global(marker),"organic_waste",waste));
                Map<String,Integer> after=new HashMap<>(Map.of("kitchen_reserved",0,"civilian_kitchen_ready",0,"civilian_kitchen_site",0,"civilian_kitchen_due",0,rk,r+2,marker,tick/24000+1,"organic_waste",Math.min(12,waste+1),"kitchen_phase_done",tick/6000+1,"ration_batch_phase",tick/6000+1));
                after.put("ration_batch_count",batches(tick)+1);after.put("ration_batch_next",tick+BATCH_REST);
                return s.transact(SYSTEM,Map.of(),Map.of(),before,after);
            }
            return s.transact(SYSTEM,Map.of(),Map.of(),Map.of("kitchen_reserved",0,"civilian_kitchen_ready",0,pk,proteinAt(tick),"food_cash",cash()),
                Map.of("kitchen_reserved",1,"civilian_kitchen_ready",tick+100,"civilian_kitchen_site",site,"civilian_kitchen_due",end,pk,proteinAt(tick)-2,"food_cash",cash()-4));
        }
    }
    private void expireCivilian(int tick)throws IOException{
        synchronized(s){
            int ready=s.global("civilian_kitchen_ready"),due=s.global("civilian_kitchen_due"),site=s.global("civilian_kitchen_site");
            if(ready==0||tick<due)return;
            String pk=site==2?"night_protein":"protein";int raw=s.global(pk),cash=cash();
            if(raw>(site==2?10:22)||cash>Integer.MAX_VALUE-4||
                !s.transact(SYSTEM,Map.of(),Map.of(),Map.of("kitchen_reserved",1,"civilian_kitchen_ready",ready,pk,raw,"food_cash",cash),
                    Map.of("kitchen_reserved",0,"civilian_kitchen_ready",0,"civilian_kitchen_site",0,"civilian_kitchen_due",0,pk,raw+2,"food_cash",cash+4)))
                throw new IOException("Civilian kitchen escrow");
        }
    }
    public void expire(int tick)throws IOException{expireCivilian(tick);for(UUID p:s.accountsWith("kitchen_phase")){Kitchen j=job(p);if(j!=null&&tick>=j.due)cancel(p,j);}}
    /** External food allocation and paid raw imports. No free finished meals. */
    public boolean restock(int day)throws IOException{
        synchronized(s){
            int marker=s.global("food_import_day");if(day<0||marker>day)return false;
            int cash=cash(),water=waterStock(),protein=protein(),reserved=s.global("kitchen_reserved");
            boolean civic=DistrictCampaign.civicPolicy(s);
            int budget=cash+Math.min(civic?40:30,Math.max(0,(civic?120:100)-cash-PizzaKitchen.cashHeadroom(s)));
            int w=Math.min(4,Math.min(Math.max(0,8-water),budget/3));budget-=3*w;
            int raw=Math.min(Math.max(0,4-protein-2*PizzaKitchen.reservedGoods(s)-s.global("rat_pantry")-s.global("raw_meat")),Math.min(Math.max(0,24-protein-2*reserved-2*PizzaKitchen.reservedGoods(s)),budget/2));budget-=2*raw;
            return s.transact(SYSTEM,Map.of(),Map.of(),Map.of("food_import_day",marker,"food_cash",cash,"drinking",water,"protein",protein),
                Map.of("food_import_day",day+1,"food_cash",budget,"drinking",water+w,"protein",protein+raw));
        }
    }
    public boolean restockDue(int day){return s.global("food_import_day")<=day;}
}
