package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;
import dev.cyberspace.workshop.PaperDomainAccess;

/** U02 local utilities, finite inputs and two exposed clean-beet plots. */
public final class UtilityService{
    private static final UUID SYSTEM=new UUID(0,0);
    private final ResidentStore s;private final ResidentEconomy e;
    public UtilityService(ResidentStore s,ResidentEconomy e)throws IOException{
        this.s=s;this.e=e;
        if(s.global("utility_version")==0&&!s.transact(SYSTEM,Map.of(),Map.of(),Map.of("utility_version",0),Map.of("utility_version",1,"cultivation_packs",4)))throw new IOException("Utility initialization");
        if(s.global("utility_version")!=1)throw new IOException("Utility schema");
    }
    public int count(UUID p,String key){return s.get(p,key);}
    public int training(UUID p){return s.get(p,"chemistry_training");}
    public int queuedGrade(){return s.global("filter_queued_grade");}
    public int fee(){return PaperDomainAccess.filterFee(s.global("filter_charges"));}
    public int packs(){return s.global("cultivation_packs");}
    static final int BASE_DRAWS=32, AUX_DRAWS=24, PUMP_TRIGGER=20,PUMP_PAY=40,PUMP_LABOR=10,PUMP_PARTS_TRIGGER=16,MAX_PUMP_CYCLES=4,SHARED_DEMAND_CLIENTS=14;
    static final int PUMP_REIMBURSE=2*ResidentEconomy.Material.SCRAP.bid()+ResidentEconomy.Material.COMPONENT.bid();
    /** Each maintenance cycle renews a fixed hydraulic reserve. Large
     * demand is observed through actual distinct claimed water users, never
     * a player count setting or a repeated click on an empty cistern. */
    public int pumpCycles(int day){
        if(day<0||day==Integer.MAX_VALUE||s.global("aux_pump_day")!=day+1)return 0;
        return Math.min(MAX_PUMP_CYCLES,Math.max(1,s.global("aux_pump_cycles"))); // legacy one-service ledger
    }
    public int drawCapacity(int day){return BASE_DRAWS+AUX_DRAWS*pumpCycles(day);}
    public int drawClients(int day){return day>=0&&day<Integer.MAX_VALUE&&s.global("draw_day")==day+1?s.global("draw_clients"):0;}
    private boolean cycleEligible(int day){int n=pumpCycles(day);return s.global("aux_pump_day")<=day+1&&n<MAX_PUMP_CYCLES&&(n==0||drawClients(day)>=SHARED_DEMAND_CLIENTS);}
    public int partsTrigger(int day){return PUMP_PARTS_TRIGGER+AUX_DRAWS*pumpCycles(day);}
    public int serviceTrigger(int day){return PUMP_TRIGGER+AUX_DRAWS*pumpCycles(day);}
    public int usedDraws(int day){return s.global("draw_day")==day+1?s.global("draw_count"):0;}
    public int left(int day){return Math.max(0,drawCapacity(day)-usedDraws(day));}
    /** A serviced auxiliary intake draws more stagnant water from the same
     * cistern, not treated water. Replacement seals/contacts are consumed,
     * and the municipal filtration account pays a single mechanic. */
    public record PumpQuote(UUID player,int districtDay,int cash,int draws,int scrap,int components,int credits,int pay,boolean paidJob,boolean publicKit,int cycle){}
    /** Purchase one complete original salvage kit and reserve the mechanic's
     * fee at once. The sealed kit persists until consumed; no cash refund loop. */
    public record PartsQuote(UUID player,int day,int cash,int scrap,int components,int credits,int cycle){}
    public boolean pumpKit(){return s.global("pump_parts_kit")==1;}
    public PartsQuote partsQuote(UUID p,int tick){
        synchronized(s){
            if(tick<0||tick%24000<6000||tick%24000>=23000)return null;
            int day=tick/24000,cash=s.global("utility_cash"),ch=s.get(p,"scrap"),el=s.get(p,"component"),balance=e.credits(p);
            if(!cycleEligible(day)||usedDraws(day)<partsTrigger(day)||pumpKit()||s.global("pump_parts_escrow")!=0||
                cash<PUMP_REIMBURSE+PUMP_LABOR||ch<2||el<1||balance>Integer.MAX_VALUE-PUMP_REIMBURSE||
                e.intro(p)!=ResidentEconomy.CLAIMED||(e.career(p)!=ResidentEconomy.Career.RECOVERY&&e.career(p)!=ResidentEconomy.Career.TRADER))return null;
            return new PartsQuote(p,day,cash,ch,el,balance,pumpCycles(day));
        }
    }
    public boolean supplyParts(UUID p,PartsQuote q,int tick)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(partsQuote(p,tick)))return false;
            return s.transact(p,Map.of("scrap",q.scrap,"component",q.components,"credits",q.credits),
                Map.of("scrap",q.scrap-2,"component",q.components-1,"credits",q.credits+PUMP_REIMBURSE),
                Map.of("utility_cash",q.cash,"pump_parts_kit",0,"pump_parts_escrow",0),
                Map.of("utility_cash",q.cash-PUMP_REIMBURSE-PUMP_LABOR,"pump_parts_kit",1,"pump_parts_escrow",PUMP_LABOR));
        }
    }
    public String pumpStatus(int tick){
        if(tick<0)return "Reloj no disponible";
        int day=tick/24000,hour=tick%24000;
        int cycles=pumpCycles(day);
        String capacity=left(day)+"/"+drawCapacity(day)+" extracciones · ciclo "+cycles+"/"+MAX_PUMP_CYCLES;
        if(cycles==MAX_PUMP_CYCLES)return capacity+" · límite hidráulico";
        if(hour<6000||hour>=23000)return capacity+" · mantenimiento 06–23";
        if(cycles>0&&drawClients(day)<SHARED_DEMAND_CLIENTS)return capacity+" · "+drawClients(day)+"/"+SHARED_DEMAND_CLIENTS+" usuarios reales para ampliar";
        if(usedDraws(day)<serviceTrigger(day))return capacity+" · próximo recambio "+usedDraws(day)+"/"+serviceTrigger(day);
        return capacity+" · "+(pumpKit()?"kit público sellado":s.global("utility_cash")<PUMP_REIMBURSE?"sin presupuesto":"faltan piezas o use piezas propias");
    }
    public PumpQuote pumpQuote(UUID p,int tick,int today){
        synchronized(s){
            if(tick<0||today<0||today==Integer.MAX_VALUE||tick%24000<6000||tick%24000>=23000)return null;
            int day=tick/24000,cash=s.global("utility_cash"),draws=usedDraws(day),ch=s.get(p,"scrap"),el=s.get(p,"component"),credits=e.credits(p);
            boolean publicKit=pumpKit();
            boolean paidJob=e.ordinaryAvailable(p,today)&&(publicKit||cash>=PUMP_PAY);
            int pay=publicKit?PUMP_LABOR:paidJob?PUMP_PAY:PUMP_REIMBURSE;
            // Material-only reimbursement keeps infrastructure viable across
            // multiple active district days within the same real UTC quota.
            // It cannot settle an ordinary job or provide progression.
            if(!cycleEligible(day)||draws<serviceTrigger(day)||(publicKit?s.global("pump_parts_escrow")!=PUMP_LABOR:cash<pay||ch<2||el<1)||credits>Integer.MAX_VALUE-pay||
                e.intro(p)!=ResidentEconomy.CLAIMED||e.career(p)!=ResidentEconomy.Career.MECHANIC||e.kitchen(p)||e.chemicalBusy(p)||
                e.delivery(p)!=null||e.mechanic(p)!=null||s.get(p,"night_supply_token")!=0||s.get(p,"utility_waste_token")!=0||s.get(p,"surplus_token")!=0)return null;
            return new PumpQuote(p,day,cash,draws,ch,el,credits,pay,paidJob,publicKit,pumpCycles(day));
        }
    }
    public boolean servicePump(UUID p,PumpQuote q,int tick,int today)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(pumpQuote(p,tick,today)))return false;
            Map<String,Integer> before=new HashMap<>(Map.of("credits",q.credits));
            Map<String,Integer> after=new HashMap<>(Map.of("credits",q.credits+q.pay));
            if(!q.publicKit){before.putAll(Map.of("scrap",q.scrap,"component",q.components));after.putAll(Map.of("scrap",q.scrap-2,"component",q.components-1));}
            if(q.paidJob){
                int old=s.get(p,"quota_day"),used=s.get(p,"ordinary"),xp=e.xp(p);
                before.putAll(Map.of("xp",xp,"quota_day",old,"ordinary",used));
                after.putAll(Map.of("xp",PaperDomainAccess.jobXp(xp,65,1),"quota_day",Math.max(old,today),"ordinary",(today>old?0:used)+1));
                e.recordJob(p,before,after);e.addProfession(p,today,48,before,after);
                DistrictCampaign.proof(s,e,p,ResidentEconomy.Career.MECHANIC,before,after);
            }
            Map<String,Integer> wb=new HashMap<>(Map.of("aux_pump_day",s.global("aux_pump_day"),"aux_pump_cycles",s.global("aux_pump_cycles"),"utility_cash",q.cash));
            Map<String,Integer> wa=new HashMap<>(Map.of("aux_pump_day",q.districtDay+1,"aux_pump_cycles",q.cycle+1,"utility_cash",q.publicKit?q.cash:q.cash-q.pay));
            if(q.publicKit){wb.putAll(Map.of("pump_parts_kit",1,"pump_parts_escrow",PUMP_LABOR));wa.putAll(Map.of("pump_parts_kit",0,"pump_parts_escrow",0));}
            return s.transact(p,before,after,wb,wa);
        }
    }
    PumpFreight freight(){return new PumpFreight(s,e,this);}
    SouthIntake south(){return new SouthIntake(s,e,this);}
    public UtilityWaste waste(){return new UtilityWaste(s,e);}
    /** U02 salvages a usable container from an original metal offcut. No free
     * bottle or extra stock; the applicant must not carry another vessel. */
    public record BottleQuote(UUID player,int scrap,int used){}
    public BottleQuote bottleQuote(UUID p){
        synchronized(s){
            int ch=s.get(p,"scrap"),used=e.used(p);
            if(e.intro(p)!=ResidentEconomy.CLAIMED||ch<1||s.get(p,"bottle")>0||s.get(p,"raw_water")>0||s.get(p,"clean_water")>0||used-e.slots(ch)+e.slots(ch-1)+1>e.capacity(p))return null;
            return new BottleQuote(p,ch,used);
        }
    }
    public boolean recycleBottle(UUID p,BottleQuote q)throws IOException{
        synchronized(s){return q!=null&&q.equals(bottleQuote(p))&&s.transact(p,Map.of("scrap",q.scrap,"bottle",0,"raw_water",0,"clean_water",0),Map.of("scrap",q.scrap-1,"bottle",1),Map.of(),Map.of());}
    }
    public int freshRaw(){return s.global("fresh_raw");}
    public int freshMeal(){return s.global("fresh_meal");}
    public boolean buyKit(UUID p,int stock,int balance)throws IOException{return buyKit(p,stock,balance,false);}
    public boolean buyKit(UUID p,int stock,int balance,boolean grain)throws IOException{
        synchronized(s){
            int funds=s.global("food_cash");
            if(stock!=packs()||balance!=e.credits(p)||stock<1||balance<2||funds>Integer.MAX_VALUE-2-PizzaKitchen.cashHeadroom(s))return false;
            Map<String,Integer> prev=new HashMap<>(Map.of("credits",balance)),next=new HashMap<>(Map.of("credits",balance-2));
            if(!e.extraExchange(p,Map.of("bottle",1,grain?"grain_seed":"seed",1),prev,next))return false;
            return s.transact(p,prev,next,Map.of("cultivation_packs",stock,"food_cash",funds),Map.of("cultivation_packs",stock-1,"food_cash",funds+2));
        }
    }
    public boolean draw(UUID p,int day)throws IOException{
        synchronized(s){
            int marker=s.global("draw_day"),used=s.global("draw_count");
            if(day<0||day==Integer.MAX_VALUE||marker>day+1||left(day)==0)return false;
            Map<String,Integer> prev=new HashMap<>(),next=new HashMap<>();
            if(!e.extraExchange(p,Map.of("bottle",-1,"raw_water",1),prev,next))return false;
            int clients=s.global("draw_clients"),seen=s.get(p,"draw_client_day");
            boolean first=e.intro(p)==ResidentEconomy.CLAIMED&&seen<day+1;
            if(first){prev.put("draw_client_day",seen);next.put("draw_client_day",day+1);}
            int distinct=(marker==day+1?clients:0)+(first?1:0);
            Map<String,Integer> wb=new HashMap<>(Map.of("draw_day",marker,"draw_count",used,"draw_clients",clients)),
                wa=new HashMap<>(Map.of("draw_day",day+1,"draw_count",(marker==day+1?used:0)+1,"draw_clients",distinct));
            int high=s.global("pump_high_demand_day");
            // Preserve yesterday's verified demand, including migration of
            // the prior daily counter, before the first new-day draw.
            int observed=distinct>=PumpFreight.CLIENTS?day+1:marker==day&&clients>=PumpFreight.CLIENTS?day:0;
            if(observed>high){wb.put("pump_high_demand_day",high);wa.put("pump_high_demand_day",observed);}
            return s.transact(p,prev,next,wb,wa);
        }
    }
    /** A registered, physically staffed filter shift. Only paid filtering by
     * a different account can earn a share of the existing fee. */
    static final int OPERATOR_DURATION=6000,OPERATOR_LIMIT=12,OPERATOR_SHARE=1;
    public record Operator(UUID player,int serial,int day,int start,int due,int served){}
    public Operator currentOperator(){
        synchronized(s){
            int serial=s.global("utility_operator_active");if(serial==0)return null;
            for(UUID p:s.accountsWith("utility_operator_token"))if(s.get(p,"utility_operator_token")==serial)
                return new Operator(p,serial,s.get(p,"utility_operator_day"),s.get(p,"utility_operator_start"),s.get(p,"utility_operator_due"),s.get(p,"utility_operator_served"));
            return null;
        }
    }
    public Operator operator(int tick){
        synchronized(s){var q=currentOperator();return q!=null&&tick>=q.start&&tick/24000==q.day&&tick<q.due&&q.served<OPERATOR_LIMIT?q:null;}
    }
    public boolean operatorEligible(UUID p,int tick){
        synchronized(s){
            return tick>=0&&tick<Integer.MAX_VALUE-24000&&s.global("utility_operator_active")==0&&s.global("utility_operator_serial")<Integer.MAX_VALUE&&
                e.intro(p)==ResidentEconomy.CLAIMED&&e.career(p)==ResidentEconomy.Career.CHEMIST&&(training(p)&1)!=0&&!e.chemicalBusy(p)&&
                s.get(p,"utility_operator_paid_day")<=tick/24000&&s.get(p,"utility_operator_token")==0;
        }
    }
    public boolean takeOperator(UUID p,int tick)throws IOException{
        synchronized(s){
            if(!operatorEligible(p,tick))return false;int serial=s.global("utility_operator_serial"),day=tick/24000;
            return s.transact(p,Map.of("utility_operator_token",0),Map.of("utility_operator_token",serial+1,"utility_operator_day",day,"utility_operator_start",tick,"utility_operator_due",Math.min(tick+OPERATOR_DURATION,(day+1)*24000),"utility_operator_served",0),
                Map.of("utility_operator_serial",serial,"utility_operator_active",0),Map.of("utility_operator_serial",serial+1,"utility_operator_active",serial+1));
        }
    }
    public boolean releaseOperator(UUID p,Operator q)throws IOException{
        synchronized(s){
            if(q==null||!p.equals(q.player)||!q.equals(currentOperator()))return false;
            return s.transact(p,Map.of("utility_operator_token",q.serial),Map.of("utility_operator_token",0,"utility_operator_day",0,"utility_operator_start",0,"utility_operator_due",0,"utility_operator_served",0),
                Map.of("utility_operator_active",q.serial),Map.of("utility_operator_active",0));
        }
    }
    public void expireOperator(int tick)throws IOException{
        synchronized(s){var q=currentOperator();if(q!=null&&operator(tick)==null&&!releaseOperator(q.player,q))throw new IOException("Filter operator expiry");}
    }
    public boolean filterWithOperator(UUID p,int expectedFee,Operator offered,int tick)throws IOException{
        synchronized(s){
            Operator actual=operator(tick);
            // The customer never pays more or loses access when an operator
            // disconnects or a displayed offer is no longer current.
            Operator pay=offered!=null&&offered.equals(actual)&&!p.equals(actual.player)&&s.global("utility_cash")>=UtilityWaste.RESERVE&&
                expectedFee>OPERATOR_SHARE&&e.credits(actual.player)<Integer.MAX_VALUE?actual:null;
            return filter(p,expectedFee,null,pay);
        }
    }
    /** Liquidity fallback, not free water: one original scrap worth 6 cr
     * is consumed as maintenance material instead of the normal cash fee.
     * Same raw bottle and filter cycle, two exchanges per active day. */
    static final int BARTER_LIMIT=2;
    public record BarterQuote(UUID player,int day,int fee,int balance,int scrap,int raw,int used){}
    public BarterQuote barterQuote(UUID p,int day){
        synchronized(s){
            if(day<0||day==Integer.MAX_VALUE||s.get(p,"filter_barter_day")>day+1)return null;
            int used=s.get(p,"filter_barter_day")==day+1?s.get(p,"filter_barter_count"):0;
            int balance=e.credits(p),scrap=s.get(p,"scrap"),raw=s.get(p,"raw_water"),cost=fee();
            if(e.intro(p)!=ResidentEconomy.CLAIMED||balance>=cost||scrap<1||raw<1||used>=BARTER_LIMIT||
                !e.extraExchange(p,Map.of("raw_water",-1,"clean_water",1),new HashMap<>(),new HashMap<>()))return null;
            return new BarterQuote(p,day,cost,balance,scrap,raw,used);
        }
    }
    public boolean filterBarter(UUID p,BarterQuote q,int day)throws IOException{
        synchronized(s){return q!=null&&q.equals(barterQuote(p,day))&&filter(p,q.fee,q,null);}
    }
    public boolean filter(UUID p,int expectedFee)throws IOException{return filter(p,expectedFee,null,null);}
    private boolean filter(UUID p,int expectedFee,BarterQuote barter,Operator operator)throws IOException{
        synchronized(s){
            int cost=fee(),cash=s.global("utility_cash"),balance=e.credits(p),charges=s.global("filter_charges"),demand=s.global("filter_demand");
            int queued=queuedGrade();if(expectedFee!=cost||barter==null&&(balance<cost||cash>Integer.MAX_VALUE-cost-s.global("utility_waste_escrow"))||queued>3||queued>0&&charges==0)return false;
            Map<String,Integer> prev=new HashMap<>(Map.of("credits",balance)),next=new HashMap<>(Map.of("credits",barter==null?balance-cost:balance));
            if(!e.extraExchange(p,Map.of("raw_water",-1,"clean_water",1),prev,next))return false;
            if(barter!=null){
                prev.putAll(Map.of("scrap",barter.scrap,"filter_barter_day",s.get(p,"filter_barter_day"),"filter_barter_count",s.get(p,"filter_barter_count")));
                next.putAll(Map.of("scrap",barter.scrap-1,"filter_barter_day",barter.day+1,"filter_barter_count",barter.used+1));
            }
            if(e.career(p)==ResidentEconomy.Career.CHEMIST){int t=training(p);prev.put("chemistry_training",t);next.put("chemistry_training",t|1);}
            boolean exchange=charges==1&&queued>0;
            Map<String,Integer> wb=new HashMap<>(Map.of("utility_cash",cash,"filter_charges",charges,"filter_demand",demand,"filter_queued_grade",queued));
            Map<String,Integer> wa=new HashMap<>(Map.of("utility_cash",barter==null?cash+cost-(operator==null?0:OPERATOR_SHARE):cash,"filter_charges",exchange?PaperDomainAccess.filterCharges(queued):Math.max(0,charges-1),
                    "filter_demand",exchange?0:PaperDomainAccess.filterDemand(charges,demand),"filter_queued_grade",exchange?0:queued));
            UtilityWaste.filtered(s,wb,wa);
            if(operator!=null){
                UUID worker=operator.player;int wage=e.credits(worker),marker=s.get(worker,"utility_operator_paid_day"),total=s.global("utility_operator_wages");
                wb.put("utility_operator_active",operator.serial);wb.put("utility_operator_wages",total);
                wa.put("utility_operator_wages",total>Integer.MAX_VALUE-OPERATOR_SHARE?Integer.MAX_VALUE:total+OPERATOR_SHARE);
                return s.transactPair(p,prev,next,worker,Map.of("credits",wage,"utility_operator_token",operator.serial,"utility_operator_served",operator.served,"utility_operator_paid_day",marker),
                    Map.of("credits",wage+OPERATOR_SHARE,"utility_operator_served",operator.served+1,"utility_operator_paid_day",operator.day+1),wb,wa);
            }
            return s.transact(p,prev,next,wb,wa);
        }
    }
    public boolean serum(UUID p,int day)throws IOException{
        synchronized(s){
            int training=training(p);
            if(e.career(p)!=ResidentEconomy.Career.CHEMIST||(training&1)==0)return false;
            Map<String,Integer> prev=new HashMap<>(Map.of("chemistry_training",training)),next=new HashMap<>(Map.of("chemistry_training",3));
            if(!e.extraExchange(p,Map.of("clean_water",-1,"rat_dung",-1,"serum",1),prev,next))return false;
            e.addProfession(p,day,16,prev,next);DistrictCampaign.proof(s,e,p,ResidentEconomy.Career.CHEMIST,prev,next);
            return s.transact(p,prev,next,Map.of(),Map.of());
        }
    }
    public record MediaQuote(UUID player,int grade,boolean retail,int held,int cash,int balance,int demand){}
    public MediaQuote mediaQuote(UUID p,int grade,boolean retail){
        synchronized(s){
            // The collective calibration must be installed before routine replacement begins.
            if(s.global("story_stage")<DistrictCampaign.Stage.PACT.ordinal()||grade<1||grade>3||queuedGrade()!=0)return null;
            String key="substrate_t3_g"+grade+(retail?"_retail":"");
            int held=s.get(p,key),cash=s.global("utility_cash"),balance=e.credits(p),demand=s.global("filter_demand");
            int pay=PaperDomainAccess.filterPrice(grade);
            if(held<1||balance>Integer.MAX_VALUE-pay||!PaperDomainAccess.filterMayBuy(s.global("filter_charges"),demand,cash,grade))return null;
            return new MediaQuote(p,grade,retail,held,cash,balance,demand);
        }
    }
    public boolean supplyMedia(UUID p,MediaQuote q,int day)throws IOException{
        synchronized(s){
            if(q==null||day<0||!q.equals(mediaQuote(p,q.grade,q.retail)))return false;
            String key="substrate_t3_g"+q.grade+(q.retail?"_retail":"");
            int pay=PaperDomainAccess.filterPrice(q.grade);
            Map<String,Integer> prev=new HashMap<>(Map.of(key,q.held,"credits",q.balance)),next=new HashMap<>(Map.of(key,q.held-1,"credits",q.balance+pay));
            if(!q.retail&&e.career(p)==ResidentEconomy.Career.TRADER)e.addProfessionTier(p,day,30,3,prev,next);
            return s.transact(p,prev,next,Map.of("utility_cash",q.cash,"filter_charges",0,"filter_demand",q.demand,"filter_queued_grade",0),
                Map.of("utility_cash",q.cash-pay,"filter_charges",PaperDomainAccess.filterCharges(q.grade),"filter_demand",0));
        }
    }
    public boolean serumBatch(UUID p,int tier,int grade,int day)throws IOException{
        synchronized(s){
            if(tier<2||tier>3||grade<1||grade>3||tier==2&&grade!=1||day<0||e.career(p)!=ResidentEconomy.Career.CHEMIST||
                !PaperDomainAccess.serumQualified(tier,grade,RulesBridge.level(e.xp(p)),e.rank(p),training(p)==3))return false;
            int doses=PaperDomainAccess.serumDoses(tier,grade),water=PaperDomainAccess.serumWater(tier),bottles=doses-water;
            String input=tier==2?"guano_clean":"substrate_t3_g"+grade;
            if(tier==3&&s.get(p,input+"_retail")>0)input+="_retail";
            Map<String,Integer> before=new HashMap<>(),after=new HashMap<>();
            if(!e.extraExchange(p,Map.of(input,-1,"clean_water",-water,"bottle",-bottles,"serum_t"+tier,doses),before,after))return false;
            e.addProfessionTier(p,day,tier==2?48:96,tier,before,after);
            DistrictCampaign.proof(s,e,p,ResidentEconomy.Career.CHEMIST,before,after);
            return s.transact(p,before,after,Map.of(),Map.of());
        }
    }
    private String plotKey(int i,String suffix){if(i<0||i>=6)throw new IllegalArgumentException("Plot");return "plot_"+i+"_"+suffix;}
    public record Plot(int serial,int ready,int grade,int yield,boolean grain,boolean raided){}
    public static boolean secure(int i){return i>=2&&i<4;}
    public static boolean annex(int i){return i>=4&&i<6;}
    public boolean authorized(UUID p,int i){if(annex(i))return e.intro(p)==ResidentEconomy.CLAIMED&&(e.career(p)==ResidentEconomy.Career.COOK||e.career(p)==ResidentEconomy.Career.CHEMIST);return !secure(i)||e.career(p)==ResidentEconomy.Career.CHEMIST&&training(p)==3&&e.rank(p)>=2;}
    public Plot plot(int i){int ready=s.global(plotKey(i,"ready"));return ready==0?null:new Plot(s.global(plotKey(i,"serial")),ready,s.global(plotKey(i,"grade")),Math.max(1,s.global(plotKey(i,"yield"))),s.global(plotKey(i,"grain"))==1,s.global(plotKey(i,"raided"))==1);}
    public boolean owns(UUID p,int i,Plot plot){return plot!=null&&s.get(p,plotKey(i,"owner"))==plot.serial;}
    public boolean plant(UUID p,int i,int tick,boolean serum,int roll)throws IOException{return plant(p,i,tick,serum?1:0,roll);}
    public boolean plant(UUID p,int i,int tick,int nutrient,int roll)throws IOException{return plant(p,i,tick,nutrient,roll,false);}
    public boolean plant(UUID p,int i,int tick,int nutrient,int roll,boolean grain)throws IOException{
        synchronized(s){
            if(plot(i)!=null||tick<0||tick>Integer.MAX_VALUE-9600||!authorized(p,i)||secure(i)&&(nutrient<1||nutrient>3)||roll<0||roll>=100||nutrient<0||nutrient>5)return false;
            int tier=nutrient==4?1:nutrient==5?2:nutrient;
            if(tier>=2&&RulesBridge.level(e.xp(p))<(tier==2?6:15))return false;
            int serial=s.global(plotKey(i,"serial"));if(serial==Integer.MAX_VALUE)return false;
            Map<String,Integer> prev=new HashMap<>(),next=new HashMap<>();
            Map<String,Integer> delta=new HashMap<>(Map.of(grain?"grain_seed":"seed",-1,"clean_water",-1,"bottle",nutrient>=1&&nutrient<=3?2:1));
            if(nutrient!=0)delta.put(switch(nutrient){case 1->"serum";case 2,3->"serum_t"+nutrient;case 4->"guano_dirty";case 5->"guano_clean";default->throw new IllegalArgumentException();},-1);
            if(!e.extraExchange(p,delta,prev,next))return false;
            int rank=training(p)==3&&e.career(p)==ResidentEconomy.Career.CHEMIST?e.rank(p):1;
            int grade=PaperDomainAccess.produceGrade(rank,tier,roll);
            int base=grain?(secure(i)?9600:6000):(secure(i)?7200:4800);
            var spec=new ProfessionalSpecialization(s,e);
            int growth=PaperDomainAccess.cropGrowth(spec.chemicalTicks(p,base),base,tier),yield=(secure(i)?5:3)+PaperDomainAccess.cropBonus(tier)+(secure(i)&&spec.has(p,ProfessionalSpecialization.Node.CHEMIST_BATCH)?1:0);
            yield=Math.min(10,yield);
            next.put(plotKey(i,"owner"),serial+1);
            return s.transact(p,prev,next,Map.of(plotKey(i,"ready"),0,plotKey(i,"serial"),serial),
                Map.of(plotKey(i,"ready"),tick+growth,plotKey(i,"started"),tick+1,plotKey(i,"serial"),serial+1,plotKey(i,"grade"),grade,plotKey(i,"yield"),yield,plotKey(i,"grain"),grain?1:0,plotKey(i,"raided"),0));
        }
    }
    public boolean harvest(UUID p,int i,Plot expected,int tick,int day)throws IOException{
        synchronized(s){
            Plot actual=plot(i);boolean owner=owns(p,i,actual);
            if(actual==null||!actual.equals(expected)||!authorized(p,i)||tick<actual.ready||!owner&&(long)tick<actual.ready+24000L)return false;
            Map<String,Integer> prev=new HashMap<>(),next=new HashMap<>();if(owner){prev.put(plotKey(i,"owner"),actual.serial);next.put(plotKey(i,"owner"),0);}
            if(!e.extraExchange(p,Map.of(actual.grain?"grain_seed":"seed",1,(actual.grain?(secure(i)?"fortified":"grain"):"beet")+actual.grade,actual.yield),prev,next))return false;
            if(owner){e.addPracticeTier(p,day,secure(i)?4:2,secure(i)?2:1,prev,next);if(e.career(p)==ResidentEconomy.Career.COOK)e.addProfessionTier(p,day,secure(i)?48:24,secure(i)?2:1,prev,next);if(secure(i))e.addProfessionTier(p,day,32,2,prev,next);}
            return s.transact(p,prev,next,Map.of(plotKey(i,"ready"),actual.ready,plotKey(i,"serial"),actual.serial,plotKey(i,"grade"),actual.grade),Map.of(plotKey(i,"ready"),0,plotKey(i,"started"),0,plotKey(i,"grade"),0,plotKey(i,"yield"),0,plotKey(i,"grain"),0,plotKey(i,"raided"),0));
        }
    }
    public int started(int i){Plot p=plot(i);if(p==null)return 0;int encoded=s.global(plotKey(i,"started"));return encoded>0?encoded-1:Math.max(0,p.ready-(p.grain?(secure(i)?9600:6000):(secure(i)?7200:4800)));}
    public static int cropAge(int started,int ready,int tick,int max){if(max<0||ready<=started)return max;return (int)Math.clamp(((long)tick-started)*(max+1)/(ready-started),0,max);}
    public boolean raid(int i,int tick)throws IOException{
        synchronized(s){
            if(i<0||i>=2)return false;Plot p=plot(i);
            if(p==null||p.raided||tick<p.ready||p.yield<=1)return false;
            return s.transact(SYSTEM,Map.of(),Map.of(),Map.of(plotKey(i,"serial"),p.serial,plotKey(i,"yield"),p.yield,plotKey(i,"raided"),0),
                Map.of(plotKey(i,"yield"),p.yield-1,plotKey(i,"raided"),1));
        }
    }
    /** Milling preserves quality; both ordinary grains in a batch share grade. */
    public boolean mill(UUID p,int grade,boolean fortified)throws IOException{
        synchronized(s){
            if(grade<1||grade>3)return false;
            Map<String,Integer> b=new HashMap<>(),a=new HashMap<>();
            if(!e.extraExchange(p,Map.of((fortified?"fortified":"grain")+grade,fortified?-1:-2,"flour"+grade,fortified?2:1),b,a))return false;
            return s.transact(p,b,a,Map.of(),Map.of());
        }
    }
    public record FlourQuote(UUID player,int grade,int quantity,int total,int held,int stock,int cash,int balance){}
    public FlourQuote flourQuote(UUID p,int grade,int quantity){
        synchronized(s){
            var spec=new ProfessionalSpecialization(s,e);
            if(grade<1||grade>3||quantity!=1&&(quantity!=3||!spec.has(p,ProfessionalSpecialization.Node.TRADER_BULK)))return null;
            int stock=s.global("flour_stock"),cash=s.global("food_cash"),held=s.get(p,"flour"+grade),balance=e.credits(p),total=quantity*(3+grade)+spec.traderMargin(p,quantity);
            if(held<quantity||stock+PizzaKitchen.reservedGoods(s)+quantity>12||cash<total||balance>Integer.MAX_VALUE-total)return null;
            return new FlourQuote(p,grade,quantity,total,held,stock,cash,balance);
        }
    }
    public boolean sellFlour(UUID p,FlourQuote q,int day)throws IOException{
        synchronized(s){
            if(q==null||day<0||!q.equals(flourQuote(p,q.grade,q.quantity)))return false;
            String key="flour"+q.grade;Map<String,Integer> b=new HashMap<>(Map.of(key,q.held,"credits",q.balance)),a=new HashMap<>(Map.of(key,q.held-q.quantity,"credits",q.balance+q.total));
            if(e.career(p)==ResidentEconomy.Career.TRADER)e.addProfession(p,day,4*q.quantity+new ProfessionalSpecialization(s,e).traderXp(p,q.quantity),b,a);
            return s.transact(p,b,a,Map.of("flour_stock",q.stock,"food_cash",q.cash),Map.of("flour_stock",q.stock+q.quantity,"food_cash",q.cash-q.total));
        }
    }
    public record Fresh(int grade,int held,int cash,int credits,int raw,int meals){}
    public Fresh quote(UUID p,int grade){
        if(grade<1||grade>3)return null;
        int held=count(p,"beet"+grade),cash=s.global("food_cash"),balance=e.credits(p),raw=freshRaw(),meals=freshMeal(),cost=3*PaperDomainAccess.freshBid(grade);
        if(held<3||s.global("rations")<12||raw+meals>=2||cash-cost<30||balance>Integer.MAX_VALUE-cost)return null;
        return new Fresh(grade,held,cash,balance,raw,meals);
    }
    public boolean sellFresh(UUID p,Fresh q)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(quote(p,q.grade)))return false;
            String key="beet"+q.grade;int cost=3*PaperDomainAccess.freshBid(q.grade);
            return s.transact(p,Map.of(key,q.held,"credits",q.credits),Map.of(key,q.held-3,"credits",q.credits+cost),
                Map.of("food_cash",q.cash,"fresh_raw",q.raw,"fresh_meal",q.meals),Map.of("food_cash",q.cash-cost,"fresh_raw",q.raw+1));
        }
    }
    public record FreshOrder(UUID player,int raw,int meals,int cash,int balance,int phase){}
    public FreshOrder freshOrder(UUID p,int tick,int day){
        synchronized(s){
            var spec=new ProfessionalSpecialization(s,e);
            int phase=tick/6000,raw=freshRaw(),meals=freshMeal(),cash=s.global("food_cash"),balance=e.credits(p);
            if(tick<0||day<0||day==Integer.MAX_VALUE||!spec.has(p,ProfessionalSpecialization.Node.COOK_PRECISION)||!e.ordinaryAvailable(p,day)||
                raw==0||meals>=2||s.global("rations")<16||s.global("kitchen_reserved")!=0||s.global("pizza_reserved")!=0||s.global("fresh_phase")>phase||cash<32||balance>Integer.MAX_VALUE-2)return null;
            return new FreshOrder(p,raw,meals,cash,balance,phase);
        }
    }
    public boolean finishFresh(UUID p,FreshOrder q,int tick,int day)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(freshOrder(p,tick,day)))return false;
            int old=s.get(p,"quota_day"),ordinary=s.get(p,"ordinary"),xp=e.xp(p);
            Map<String,Integer> before=new HashMap<>(Map.of("credits",q.balance,"quota_day",old,"ordinary",ordinary,"xp",xp)),
                after=new HashMap<>(Map.of("credits",q.balance+2,"quota_day",Math.max(old,day),"ordinary",(day>old?0:ordinary)+1,"xp",PaperDomainAccess.jobXp(xp,55,2)));
            e.recordJob(p,before,after);e.addProfessionTier(p,day,36+new ProfessionalSpecialization(s,e).cookXp(p,1),2,before,after);
            DistrictCampaign.proof(s,e,p,ResidentEconomy.Career.COOK,before,after);
            return s.transact(p,before,after,Map.of("fresh_raw",q.raw,"fresh_meal",q.meals,"food_cash",q.cash,"fresh_phase",s.global("fresh_phase")),
                Map.of("fresh_raw",q.raw-1,"fresh_meal",q.meals+1,"food_cash",q.cash-2,"fresh_phase",q.phase+1));
        }
    }
    public boolean prepareFresh(int tick)throws IOException{
        synchronized(s){
            int raw=freshRaw(),meals=freshMeal(),phase=tick/6000,marker=s.global("fresh_phase");
            if(raw==0||meals>=2||s.global("rations")<16||s.global("kitchen_reserved")!=0||s.global("pizza_reserved")!=0||marker>phase)return false;
            return s.transact(SYSTEM,Map.of(),Map.of(),Map.of("fresh_raw",raw,"fresh_meal",meals,"fresh_phase",marker),Map.of("fresh_raw",raw-1,"fresh_meal",meals+1,"fresh_phase",phase+1));
        }
    }
    public boolean restock(int day)throws IOException{
        synchronized(s){
            int marker=s.global("pack_import_day");if(day<0||marker>day)return false;
            int stock=packs(),cash=s.global("food_cash"),n=Math.min(2,Math.min(6-stock,Math.max(0,cash-30)));
            return s.transact(SYSTEM,Map.of(),Map.of(),Map.of("pack_import_day",marker,"cultivation_packs",stock,"food_cash",cash),
                Map.of("pack_import_day",day+1,"cultivation_packs",stock+n,"food_cash",cash-n));
        }
    }
    public boolean restockDue(int day){return s.global("pack_import_day")<=day;}
}
