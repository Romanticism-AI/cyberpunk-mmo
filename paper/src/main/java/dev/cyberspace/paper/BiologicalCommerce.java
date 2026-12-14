package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;
/** Separate premium food stock and chemical raw supply. No sale of uncollected corpses. */
public final class BiologicalCommerce {
    public enum Deal{
        BODY("Vender cadáver de murciélago",16,true,"bat_body","bat_bodies"),
        MEAT("Vender carne de murciélago",24,true,"bat_meat","bat_raw"),
        BUTCHER("Despiece profesional",0,true,"bat_body",""),
        MEAL("Consumir brocheta de murciélago",42,true,"","bat_meals"),
        MUTANT("Vender muestra mutante",60,false,"mutant_meat","mutant_samples");
        public final String label,held,stock;public final int price;public final boolean food;
        Deal(String label,int price,boolean food,String held,String stock){this.label=label;this.price=price;this.food=food;this.held=held;this.stock=stock;}
    }
    private final ResidentStore s;private final ResidentEconomy e;
    public BiologicalCommerce(ResidentStore s,ResidentEconomy e){this.s=s;this.e=e;}
    public int meals(){return s.global("bat_meals");}
    public int batStock(){return s.global("bat_bodies")+s.global("bat_raw")+meals();}
    public record Quote(UUID p,Deal deal,int held,int stock,int cash,int credits,int hunger){}
    private int hunger(UUID p){return s.get(p,"needs_init")==0?20:s.get(p,"hunger");}
    public Quote quote(UUID p,Deal d){
        synchronized(s){
            if(d==null)return null;
            int held=d.held.isEmpty()?0:s.get(p,d.held),stock=d.stock.isEmpty()?0:s.global(d.stock),cash=s.global(d.food?"food_cash":"chemical_cash"),balance=e.credits(p),hunger=hunger(p);
            if(d==Deal.BUTCHER){
                if(held<1||e.career(p)!=ResidentEconomy.Career.COOK||e.rank(p)<2||RulesBridge.level(e.xp(p))<6)return null;
                if(!e.extraExchange(p,Map.of("bat_body",-1,"bat_meat",1),new HashMap<>(),new HashMap<>()))return null;
            }else if(d==Deal.MEAL){
                if(stock<1||balance<d.price||hunger>=20||cash>Integer.MAX_VALUE-d.price-4*s.global("kitchen_reserved")-3*s.global("pizza_reserved"))return null;
            }else{
                if(held<1||cash<d.price||balance>Integer.MAX_VALUE-d.price)return null;
                if(d.food?batStock()>=4:stock>=2||Factions.score(s,p,Factions.Side.QUIMIOBARONES)<30||s.global("story_stage")!=4)return null;
            }
            return new Quote(p,d,held,stock,cash,balance,hunger);
        }
    }
    public boolean settle(UUID p,Quote q,int tick,int day)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(quote(p,q.deal))||tick<0||day<0)return false;
            Deal d=q.deal;int hour=tick%24000;
            if(hour<6000||hour>=(d.food?18000:12000))return false;
            Map<String,Integer> before=new HashMap<>(),after=new HashMap<>(),wb=new HashMap<>(),wa=new HashMap<>();
            if(d==Deal.BUTCHER){
                if(!e.extraExchange(p,Map.of("bat_body",-1,"bat_meat",1),before,after))return false;
                e.addProfessionTier(p,day,24+(new ProfessionalSpecialization(s,e).has(p,ProfessionalSpecialization.Node.COOK_SUPPLY)?8:0),2,before,after);
                e.addPracticeTier(p,day,5,2,before,after);
            }else{
                int sign=d==Deal.MEAL?-1:1;
                before.put("credits",q.credits);after.put("credits",q.credits+sign*d.price);
                String key=d.food?"food_cash":"chemical_cash";wb.put(key,q.cash);wa.put(key,q.cash-sign*d.price);
                wb.put(d.stock,q.stock);wa.put(d.stock,q.stock+sign);
                if(d==Deal.MEAL){
                    before.put("hunger",q.hunger);after.put("hunger",Math.min(20,q.hunger+10));
                    before.put("food_time",s.get(p,"food_time"));after.put("food_time",0);
                }else{
                    before.put(d.held,q.held);after.put(d.held,q.held-1);
                    if(e.career(p)==ResidentEconomy.Career.TRADER)e.addProfessionTier(p,day,18+new ProfessionalSpecialization(s,e).traderXp(p,1),d.food?2:3,before,after);
                    if(d==Deal.MUTANT)Factions.award(s,p,Factions.Side.QUIMIOBARONES,2,tick/24000,before,after);
                }
            }
            return s.transact(p,before,after,wb,wa);
        }
    }
    /** Samples are not interchangeable with cheap chemical raw input. One external
     * research order/day settles actual samples, preserving a modest margin. */
    public boolean exportSamples(int day)throws IOException{
        synchronized(s){
            int marker=s.global("sample_export_day"),stock=s.global("mutant_samples"),cash=s.global("chemical_cash");
            if(day<0||marker>day)return false;
            int n=stock>0&&cash<=Integer.MAX_VALUE-72-3*s.global("chemical_reserved")-TerritorialContracts.cashHeadroom(s,Factions.Side.QUIMIOBARONES)?1:0;
            return s.transact(new UUID(0,0),Map.of(),Map.of(),Map.of("sample_export_day",marker,"mutant_samples",stock,"chemical_cash",cash),
                Map.of("sample_export_day",day+1,"mutant_samples",stock-n,"chemical_cash",cash+72*n));
        }
    }
    public boolean process(int tick)throws IOException{
        synchronized(s){
            int phase=tick/6000,oldPhase=s.global("food_process_phase"),count=phase==oldPhase?s.global("food_process_count"):0;
            int bodies=s.global("bat_bodies"),raw=s.global("bat_raw"),meals=meals(),cash=s.global("food_cash"),due=s.global("food_process_due");
            if(tick<due||tick>Integer.MAX_VALUE-100||count>=8||s.global("kitchen_reserved")!=0||s.global("pizza_reserved")!=0||s.global("rations")<6||meals>=4||bodies==0&&(raw==0||cash==0))return false;
            boolean butcher=bodies>0;
            return s.transact(new UUID(0,0),Map.of(),Map.of(),Map.of("bat_bodies",bodies,"bat_raw",raw,"bat_meals",meals,"food_cash",cash,"food_process_due",due,"food_process_phase",oldPhase,"food_process_count",s.global("food_process_count")),
                Map.of("bat_bodies",bodies-(butcher?1:0),"bat_raw",raw+(butcher?1:-1),"bat_meals",meals+(butcher?0:1),"food_cash",cash-(butcher?0:1),"food_process_due",tick+100,"food_process_phase",phase,"food_process_count",count+1));
        }
    }
}
