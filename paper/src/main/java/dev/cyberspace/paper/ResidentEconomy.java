package dev.cyberspace.paper;

import dev.cyberspace.workshop.PaperDomainAccess;
import java.io.IOException;
import java.util.*;

/** All spendable quantities and balances have one owner: the atomic resident store.
 * Standard T1 only; bought and harvested lots are deliberately non-interchangeable. */
public final class ResidentEconomy {
    public enum Career {
        RECOVERY("Recolector",true), LOGISTICS("Repartidor",true), TRADER("Comerciante",true),
        COOK("Cocinero",true), MECHANIC("Mecánico",true), CHEMIST("Alquimista",true), RIPPERDOC("Matasanos",true);
        public final String label; public final boolean enabled;
        Career(String label,boolean enabled){this.label=label;this.enabled=enabled;}
    }
    public enum Material {
        SCRAP("scrap","Chatarra T1",false,30), COMPONENT("component","Componentes T1",true,15);
        public final String key,label;public final boolean electronic;public final int limit;
        Material(String key,String label,boolean electronic,int limit){this.key=key;this.label=label;this.electronic=electronic;this.limit=limit;}
        public int bid(){return PaperDomainAccess.bid(electronic);}
        public int ask(){return electronic?28:10;}
        public String bought(){return key+"_retail";}
        public String market(){return "market_"+key;}
    }
    public static final int NEW=0,ACTIVE=1,READY=2,CLAIMED=3;
    private static final UUID SYSTEM=new UUID(0,0);
    private static final int STACK=64;
    static final List<String> EXTRA=java.util.stream.Stream.concat(java.util.stream.Stream.of("rat_body","rat_dung","bottle","raw_water","clean_water","serum","seed","beet1","beet2","beet3","grain_seed","grain1","grain2","grain3","fortified1","fortified2","fortified3","flour1","flour2","flour3","effort_cell","kinetic_charge","pulse_cell","bat_body","bat_meat","guano_dirty","guano_clean","mutant_meat","serum_t2","serum_t3","packed_ration"),java.util.stream.Stream.concat(AdvancedRecovery.resourceKeys().stream(),AdvancedMarket.retailKeys().stream())).toList();
    private final ResidentStore store;
    public ResidentEconomy(ResidentStore store)throws IOException {
        this.store=Objects.requireNonNull(store);
        synchronized(store){
            if(store.global("economy_version")==0){
                int scrap=store.global("market_scrap");
                // Old migration builds may have donated scrap but never initialized a treasury.
                if(scrap>Material.SCRAP.limit)throw new IOException("Previous stock exceeds canonical cap");
                if(!store.transact(SYSTEM,Map.of(),Map.of(),Map.of("economy_version",0),
                    Map.of("economy_version",1,"market_budget",400,"market_scrap",Math.min(Material.SCRAP.limit,6+scrap),"market_component",3)))
                    throw new IOException("Economy initialization conflict");
            }
            if(store.global("workshop_version")==0){
                if(!store.transact(SYSTEM,Map.of(),Map.of(),Map.of("workshop_version",0),
                    Map.of("workshop_version",1,"workshop_scrap",4,"workshop_budget",600)))
                    throw new IOException("Workshop initialization conflict");
            }
            if(store.global("industry_version")==0){
                if(!store.transact(SYSTEM,Map.of(),Map.of(),Map.of("industry_version",0),
                    Map.of("industry_version",1,"workshop_component",2,"market_kits",2)))
                    throw new IOException("Industry initialization conflict");
            }
            if(store.global("economy_version")!=1)throw new IOException("Unknown economy version");
        }
    }
    public int intro(UUID p){return Math.max(store.get(p,"intro"),store.get(p,"welcome")==1?READY:NEW);}
    public Career career(UUID p){int n=store.get(p,"career");return n>=1&&n<=Career.values().length?Career.values()[n-1]:null;}
    public int xp(UUID p){return store.get(p,"xp");}
    public int credits(UUID p){return store.get(p,"credits");}
    public int professionalXp(UUID p){return store.get(p,"profession_xp");}
    public int rank(UUID p){return PaperDomainAccess.rank(professionalXp(p));}
    public int count(UUID p,Material m,boolean bought){return store.get(p,bought?m.bought():m.key);}
    public SurplusFreight surplus(){return new SurplusFreight(store,this);}
    public int stock(Material m){return store.global(m.market());}
    public int treasury(){return store.global("market_budget");}
    public int capacity(UUID p){return intro(p)==CLAIMED?18:9;}
    int slots(int n){return n/STACK+(n%STACK==0?0:1);}
    public int used(UUID p){
        int total=store.get(p,"wrench_owned")>0?1:0;for(Material m:Material.values())total+=slots(count(p,m,false))+slots(count(p,m,true));
        for(String key:EXTRA)total+=slots(store.get(p,key));for(var w:StreetEquipment.AVAILABLE)total+=slots(store.get(p,StreetEquipment.key(w)));for(var tool:AdvancedRecovery.Tool.values())total+=slots(store.get(p,tool.key()));return total;
    }
    private boolean fits(UUID p,Material m,boolean bought,int add){
        int before=count(p,m,bought);return before<=Integer.MAX_VALUE-add&&used(p)-slots(before)+slots(before+add)<=capacity(p);
    }
    boolean extraExchange(UUID p,Map<String,Integer> delta,Map<String,Integer> prev,Map<String,Integer> next){
        int occupied=used(p);
        for(var row:delta.entrySet()){
            String key=row.getKey();if(!EXTRA.contains(key))throw new IllegalArgumentException("Inventory key");
            int before=store.get(p,key);long after=(long)before+row.getValue();
            if(after<0||after>Integer.MAX_VALUE)return false;
            occupied+=slots((int)after)-slots(before);prev.put(key,before);next.put(key,(int)after);
        }
        return occupied<=capacity(p);
    }
    boolean fitsExtra(UUID p,String key,int amount){
        int before=store.get(p,key);return amount>0&&before<=Integer.MAX_VALUE-amount&&used(p)-slots(before)+slots(before+amount)<=capacity(p);
    }
    void addPractice(UUID p,int today,int nominal,Map<String,Integer> prev,Map<String,Integer> next){addPracticeTier(p,today,nominal,1,prev,next);}
    void addPracticeTier(UUID p,int today,int nominal,int tier,Map<String,Integer> prev,Map<String,Integer> next){
        int xp=xp(p),pd=store.get(p,"practice_day"),prior=store.get(p,"practice");
        int[] v=PaperDomainAccess.practiceTier(xp,today>pd?0:prior,nominal,tier);
        prev.put("xp",xp);prev.put("practice_day",pd);prev.put("practice",prior);
        next.put("xp",v[0]);next.put("practice_day",Math.max(today,pd));next.put("practice",v[1]);
    }
    public int completedJobs(UUID p){return store.get(p,"completed_jobs");}
    void recordJob(UUID p,Map<String,Integer> prev,Map<String,Integer> next){
        int n=completedJobs(p);prev.put("completed_jobs",n);next.put("completed_jobs",Math.min(10000,n+1));
    }
    public int remaining(UUID p,int today){return Math.max(0,3-(today>store.get(p,"quota_day")?0:store.get(p,"ordinary")));}
    private int day(UUID p,int today){return Math.max(today,store.get(p,"quota_day"));}
    public boolean start(UUID p)throws IOException{
        synchronized(store){return intro(p)==NEW&&store.transact(p,Map.of("intro",0),Map.of("intro",ACTIVE),Map.of(),Map.of());}
    }
    public boolean favor(UUID p,int today)throws IOException{
        synchronized(store){
            int n=count(p,Material.SCRAP,false),s=stock(Material.SCRAP);
            if(chemicalBusy(p)||kitchen(p)||delivery(p)!=null||mechanic(p)!=null||intro(p)!=ACTIVE||n<2||remaining(p,today)==0)return false;
            int old=store.get(p,"quota_day"),ordinary=store.get(p,"ordinary");
            Map<String,Integer> prev=new HashMap<>(Map.of("intro",ACTIVE,"scrap",n,"xp",xp(p),"quota_day",old,"ordinary",ordinary)),next=new HashMap<>(Map.of("intro",READY,"scrap",n-2,"xp",PaperDomainAccess.welcomeXp(xp(p)),"quota_day",day(p,today),"ordinary",(today>old?0:ordinary)+1));
            recordJob(p,prev,next);
            // The onboarding favor is civic work, not a market sale. Overflow is consumed by public repairs.
            int reserved=store.global("cargo_reserved"),accepted=Math.min(2,Math.max(0,12-s-reserved-store.global("surplus_reserved")));
            int repairs=store.global("welcome_repair");
            return store.transact(p,prev,next,
                Map.of("market_scrap",s,"cargo_reserved",reserved,"welcome_repair",repairs),
                Map.of("market_scrap",s+accepted,"welcome_repair",Math.addExact(repairs,2-accepted)));
        }
    }
    public boolean claim(UUID p)throws IOException{
        synchronized(store){return intro(p)==READY&&store.transact(p,Map.of("intro",store.get(p,"intro")),Map.of("intro",CLAIMED),Map.of(),Map.of());}
    }
    public boolean choose(UUID p,Career c)throws IOException{
        synchronized(store){return c!=null&&c.enabled&&intro(p)==CLAIMED&&career(p)==null&&store.transact(p,Map.of("career",0),Map.of("career",c.ordinal()+1),Map.of(),Map.of());}
    }
    public long due(String node){return store.timestamp("node."+node);}
    public int recover(UUID p,Material m,String node,long now,int roll,int today)throws IOException{
        synchronized(store){
            if(now<0||today<0||roll<0||roll>=100)return 0;
            long before=due(node);
            if(now<before)return 0;
            int n=count(p,m,false),rank=career(p)==Career.RECOVERY?rank(p):1;
            boolean tool=wrenchEquipped(p);
            if(m.electronic&&!tool)return 0;
            int qty=PaperDomainAccess.yieldT1(m.electronic,rank,tool?1:0,roll);
            if(!fits(p,m,false,qty))return 0;
            Map<String,Integer> prev=new HashMap<>(),next=new HashMap<>();
            prev.put(m.key,n);next.put(m.key,n+qty);
            if(tool){int dur=wrenchDurability(p);prev.put("wrench_dur",dur);next.put("wrench_dur",dur-1);}
            int xp=xp(p),practiceDay=store.get(p,"practice_day"),practice=store.get(p,"practice");
            int actualDay=Math.max(today,practiceDay);
            int[] practiceNext=PaperDomainAccess.practice(xp,today>practiceDay?0:practice,2);
            prev.put("xp",xp);prev.put("practice_day",practiceDay);prev.put("practice",practice);
            next.put("xp",practiceNext[0]);next.put("practice_day",actualDay);next.put("practice",practiceNext[1]);
            if(career(p)==Career.RECOVERY){addProfession(p,today,(m.electronic?12:10)+new ProfessionalSpecialization(store,this).recoveryXp(p),prev,next);DistrictCampaign.proof(store,this,p,Career.RECOVERY,prev,next);}
            return store.transactTimed(p,prev,next,Map.of(),Map.of(),"node."+node,before,
                Math.addExact(now,m.electronic?180_000L:90_000L))?qty:0;
        }
    }
    void addProfession(UUID p,int today,int nominal,Map<String,Integer> prev,Map<String,Integer> next){addProfessionTier(p,today,nominal,1,prev,next);}
    void addProfessionTier(UUID p,int today,int nominal,int tier,Map<String,Integer> prev,Map<String,Integer> next){
        int xp=professionalXp(p),earned=store.get(p,"profession_today"),day=store.get(p,"profession_day");
        int[] progress=PaperDomainAccess.professionalTier(xp,earned,day,today,nominal,tier);
        prev.put("profession_xp",xp);prev.put("profession_today",earned);prev.put("profession_day",day);
        next.put("profession_xp",progress[0]);next.put("profession_today",progress[1]);next.put("profession_day",progress[2]);
    }
    public record Quote(Material material,boolean buy,boolean retail,int quantity,int total,int stock,int cash,int holdings,int credits){}
    public Quote quote(UUID p,Material m,boolean buy,boolean retail,int quantity){
        synchronized(store){
            if(m==null||(quantity!=1&&quantity!=3)||buy&&!retail)return null;
            int stock=stock(m),cash=treasury(),held=count(p,m,retail),credits=credits(p),total=quantity*(buy?m.ask():m.bid());
            if(buy?(stock<quantity||credits<total||cash>Integer.MAX_VALUE-total-(rookCargo()?32:0)||!fits(p,m,true,quantity)):
                (held<quantity||stock+(m==Material.SCRAP?store.global("cargo_reserved")+store.global("surplus_reserved"):0)>m.limit-quantity||cash<total||credits>Integer.MAX_VALUE-total))return null;
            return new Quote(m,buy,retail,quantity,total,stock,cash,held,credits);
        }
    }
    public boolean trade(UUID p,Quote q)throws IOException{
        synchronized(store){
            if(q==null||!q.equals(quote(p,q.material,q.buy,q.retail,q.quantity)))return false;
            String key=q.retail?q.material.bought():q.material.key;
            int sign=q.buy?1:-1;
            Map<String,Integer> prev=new HashMap<>(Map.of(key,q.holdings,"credits",q.credits));
            Map<String,Integer> next=new HashMap<>(Map.of(key,q.holdings+sign*q.quantity,"credits",q.credits-sign*q.total));
            if(!q.buy&&!q.retail&&career(p)==Career.TRADER){addProfession(p,(int)Math.floorDiv(System.currentTimeMillis(),86_400_000L),Math.min(10,q.quantity*3)*3+new ProfessionalSpecialization(store,this).traderXp(p,q.quantity),prev,next);DistrictCampaign.proof(store,this,p,Career.TRADER,prev,next);}
            return store.transact(p,prev,next,
                Map.of(q.material.market(),q.stock,"market_budget",q.cash),Map.of(q.material.market(),q.stock-sign*q.quantity,"market_budget",q.cash+sign*q.total));
        }
    }
    /** Demand-driven commercial order, distinct from routine retail. World-day gating remains disabled
      * until the active district clock is ported. A UTC day is NOT a substitute for it. */
    public record Procurement(Material material,int quantity,int total,int stock,int day,int cash,int held,int credits){}
    public Procurement procurement(UUID p,Material m,int realDay,int districtDay){
        synchronized(store){
            if(!ordinaryAvailable(p,realDay)||career(p)!=Career.TRADER||districtDay<0)return null;
            int last=store.global("procure_"+m.key);
            if(last>districtDay)return null; // stored day + 1, so zero means never settled
            int stock=stock(m),qty=Math.min(m.electronic?2:3,(m.electronic?4:8)-stock);
            int cash=treasury(),held=count(p,m,false),credits=credits(p),total=qty*m.bid()+2+new ProfessionalSpecialization(store,this).traderMargin(p,qty);
            if(qty<=0||stock+(m==Material.SCRAP?store.global("cargo_reserved")+store.global("surplus_reserved"):0)>m.limit-qty||held<qty||cash<total||credits>Integer.MAX_VALUE-total)return null;
            return new Procurement(m,qty,total,stock,districtDay,cash,held,credits);
        }
    }
    public boolean procure(UUID p,Procurement q,int realDay,int districtDay)throws IOException{
        synchronized(store){
            if(q==null||!q.equals(procurement(p,q.material,realDay,districtDay)))return false;
            int old=store.get(p,"quota_day"),ordinary=store.get(p,"ordinary");
            Map<String,Integer> prev=new HashMap<>(Map.of(q.material.key,q.held,"credits",q.credits,"quota_day",old,"ordinary",ordinary));
            Map<String,Integer> next=new HashMap<>(Map.of(q.material.key,q.held-q.quantity,"credits",q.credits+q.total,"quota_day",day(p,realDay),"ordinary",(realDay>old?0:ordinary)+1));
            recordJob(p,prev,next);
            addProfession(p,realDay,Math.min(120,q.quantity*12+new ProfessionalSpecialization(store,this).traderXp(p,q.quantity)),prev,next);DistrictCampaign.proof(store,this,p,Career.TRADER,prev,next);
            prev.put("xp",xp(p));next.put("xp",PaperDomainAccess.jobXp(xp(p),45+5*q.quantity,1));
            String marker="procure_"+q.material.key;
            return store.transact(p,prev,next,Map.of(q.material.market(),q.stock,"market_budget",q.cash,marker,store.global(marker)),
                Map.of(q.material.market(),q.stock+q.quantity,"market_budget",q.cash-q.total,marker,districtDay+1));
        }
    }
    public int wrenchDurability(UUID p){return store.get(p,"wrench_dur");}
    public boolean wrenchOwned(UUID p){return store.get(p,"wrench_owned")==1;}
    public boolean wrenchEquipped(UUID p){return wrenchOwned(p)&&store.get(p,"wrench_equip")==1&&wrenchDurability(p)>0;}
    public boolean craftWrench(UUID p)throws IOException{
        synchronized(store){
            int original=count(p,Material.SCRAP,false),retail=count(p,Material.SCRAP,true);
            if(wrenchOwned(p)||original+retail<2)return false;
            int take=Math.min(original,2),rest=2-take;
            int after=used(p)-slots(original)-slots(retail)+slots(original-take)+slots(retail-rest)+1;
            if(after>capacity(p))return false;
            return store.transact(p,Map.of("wrench_owned",0,"scrap",original,"scrap_retail",retail),
                Map.of("wrench_owned",1,"wrench_dur",80,"wrench_equip",1,"scrap",original-take,"scrap_retail",retail-rest),Map.of(),Map.of());
        }
    }
    public boolean toggleWrench(UUID p)throws IOException{
        synchronized(store){
            int old=store.get(p,"wrench_equip");
            return wrenchOwned(p)&&wrenchDurability(p)>0&&store.transact(p,Map.of("wrench_equip",old),Map.of("wrench_equip",1-old),Map.of(),Map.of());
        }
    }
    public boolean repairWrench(UUID p)throws IOException{
        synchronized(store){
            int d=wrenchDurability(p),s=count(p,Material.SCRAP,false),r=count(p,Material.SCRAP,true);
            if(!wrenchOwned(p)||d>60||s+r<1)return false;
            String key=s>0?"scrap":"scrap_retail";int n=s>0?s:r;
            return store.transact(p,Map.of(key,n,"wrench_dur",d),Map.of(key,n-1,"wrench_dur",Math.min(80,d+40)),Map.of(),Map.of());
        }
    }
    public boolean kitchen(UUID p){return store.get(p,"kitchen_phase")!=0||store.get(p,"pizza_phase")!=0;}
    public boolean chemicalBusy(UUID p){return store.get(p,"chemical_phase")!=0;}
    public boolean ordinaryAvailable(UUID p,int day){return store.get(p,"pump_freight_token")==0&&store.get(p,"fosa_dispatch_token")==0&&store.get(p,"night_supply_token")==0&&store.get(p,"utility_waste_token")==0&&store.get(p,"surplus_token")==0&&!chemicalBusy(p)&&!kitchen(p)&&delivery(p)==null&&mechanic(p)==null&&remaining(p,day)>0;}
    public int workshopStock(){return store.global("workshop_scrap");}
    public int workshopCash(){return store.global("workshop_budget");}
    public record Delivery(int phase,int quantity,int deadline,int serial){}
    public Delivery delivery(UUID p){
        int phase=store.get(p,"cargo_phase");
        return phase==0?null:new Delivery(phase,store.get(p,"cargo_qty"),store.get(p,"cargo_due"),store.get(p,"cargo_serial"));
    }
    public int deliveryOffer(UUID p,int day){
        synchronized(store){
            if(!ordinaryAvailable(p,day))return 0;
            int cap=career(p)==Career.LOGISTICS?Math.min(8,(rank(p)>=5?6:rank(p)>=3?5:4)+new ProfessionalSpecialization(store,this).cargoBonus(p)):2;
            int n=Math.max(0,Math.min(cap,Math.min(stock(Material.SCRAP),8-workshopStock()-store.global("cargo_reserved")-2*store.global("mechanic_reserved"))));
            while(n>0&&workshopCash()<20+11*n)n--;
            return n;
        }
    }
    public boolean reserveDelivery(UUID p,int expected,int day,int tick)throws IOException{
        synchronized(store){
            int n=deliveryOffer(p,day);
            if(n==0||n!=expected||tick<0||tick>Integer.MAX_VALUE-48000)return false;
            int reserved=store.global("cargo_reserved"),s=stock(Material.SCRAP),cash=workshopCash(),serial=store.get(p,"cargo_serial");
            if(serial==Integer.MAX_VALUE)return false;
            return store.transact(p,Map.of("cargo_phase",0,"cargo_serial",serial),
                Map.of("cargo_phase",1,"cargo_qty",n,"cargo_due",tick+24000,"cargo_serial",serial+1),
                Map.of("market_scrap",s,"workshop_budget",cash,"cargo_reserved",reserved),
                Map.of("market_scrap",s-n,"workshop_budget",cash-(20+11*n),"cargo_reserved",reserved+n));
        }
    }
    public boolean pickup(UUID p,Delivery expected,int tick)throws IOException{
        synchronized(store){
            Delivery d=delivery(p);
            if(d==null||!d.equals(expected)||d.phase!=1||tick>=d.deadline||tick>Integer.MAX_VALUE-48000)return false;
            return store.transact(p,Map.of("cargo_phase",1,"cargo_serial",d.serial,"cargo_due",d.deadline),
                Map.of("cargo_phase",2,"cargo_due",tick+48000),Map.of(),Map.of());
        }
    }
    public boolean cancelDelivery(UUID p,Delivery expected)throws IOException{
        synchronized(store){
            Delivery d=delivery(p);
            if(d==null||!d.equals(expected))return false;
            int s=stock(Material.SCRAP),cash=workshopCash(),reserved=store.global("cargo_reserved");
            if(s+reserved+store.global("surplus_reserved")>Material.SCRAP.limit||reserved<d.quantity||cash>Integer.MAX_VALUE-(20+11*d.quantity))throw new IOException("Cargo conservation failure");
            return store.transact(p,Map.of("cargo_phase",d.phase,"cargo_serial",d.serial),Map.of("cargo_phase",0,"cargo_qty",0,"cargo_due",0),
                Map.of("market_scrap",s,"workshop_budget",cash,"cargo_reserved",reserved),
                Map.of("market_scrap",s+d.quantity,"workshop_budget",cash+20+11*d.quantity,"cargo_reserved",reserved-d.quantity));
        }
    }
    public boolean deliver(UUID p,Delivery expected,int day,int tick)throws IOException{
        synchronized(store){
            Delivery d=delivery(p);
            if(d==null||!d.equals(expected)||d.phase!=2||tick>=d.deadline||remaining(p,day)==0)return false;
            int n=d.quantity,stock=workshopStock(),reserved=store.global("cargo_reserved"),merchant=treasury(),credits=credits(p),wage=20+5*n;
            if(stock+n+2*store.global("mechanic_reserved")>12||reserved<n||merchant>Integer.MAX_VALUE-6*n-(rookCargo()?32:0)||credits>Integer.MAX_VALUE-wage)return false;
            int old=store.get(p,"quota_day"),ordinary=store.get(p,"ordinary");
            Map<String,Integer> prev=new HashMap<>(Map.of("cargo_phase",2,"cargo_serial",d.serial,"credits",credits,"quota_day",old,"ordinary",ordinary,"xp",xp(p)));
            Map<String,Integer> next=new HashMap<>(Map.of("cargo_phase",0,"cargo_qty",0,"cargo_due",0,"credits",credits+wage,
                "quota_day",day(p,day),"ordinary",(day>old?0:ordinary)+1,"xp",PaperDomainAccess.jobXp(xp(p),n>=4?110:60,n>=4?2:1)));
            if(intro(p)==ACTIVE){prev.put("intro",ACTIVE);next.put("intro",READY);}
            recordJob(p,prev,next);
            if(career(p)==Career.LOGISTICS){addProfessionTier(p,day,Math.min(136,20*n+new ProfessionalSpecialization(store,this).logisticsXp(p)),n>=4?2:1,prev,next);DistrictCampaign.proof(store,this,p,Career.LOGISTICS,prev,next);}
            return store.transact(p,prev,next,Map.of("workshop_scrap",stock,"cargo_reserved",reserved,"market_budget",merchant),
                Map.of("workshop_scrap",stock+n,"cargo_reserved",reserved-n,"market_budget",merchant+6*n));
        }
    }
    public void expire(int tick)throws IOException{
        for(UUID p:store.accountsWith("cargo_phase")){
            Delivery d=delivery(p);if(d!=null&&tick>=d.deadline)cancelDelivery(p,d);
        }
        for(UUID p:store.accountsWith("mechanic_phase")){Mechanic m=mechanic(p);if(m!=null&&tick>=m.deadline)cancelMechanic(p,m);}
    }
    public int workshopComponents(){return store.global("workshop_component");}
    public int workshopKits(){return store.global("workshop_kits");}
    public int marketKits(){return store.global("market_kits");}
    public record Mechanic(int serial,int ready,int deadline){}
    public Mechanic mechanic(UUID p){
        return store.get(p,"mechanic_phase")==0?null:new Mechanic(store.get(p,"mechanic_serial"),store.get(p,"mechanic_ready"),store.get(p,"mechanic_due"));
    }
    public boolean mechanicOffer(UUID p,int day,int tick){
        synchronized(store){
            return tick>=0&&tick<=Integer.MAX_VALUE-24000&&ordinaryAvailable(p,day)&&
                (career(p)==Career.MECHANIC||intro(p)!=CLAIMED)&&
                store.global("mechanic_reserved")==0&&store.global("gear_reserved")==0&&store.global("mechanic_day")<=tick/24000&&
                workshopStock()>=2&&workshopComponents()>=1&&workshopKits()+(rookCargo()?1:0)<6&&workshopCash()>=14;
        }
    }
    public boolean reserveMechanic(UUID p,int day,int tick)throws IOException{
        synchronized(store){
            if(!mechanicOffer(p,day,tick))return false;
            int serial=store.get(p,"mechanic_serial"),s=workshopStock(),el=workshopComponents(),cash=workshopCash();
            if(serial==Integer.MAX_VALUE)return false;
            return store.transact(p,Map.of("mechanic_phase",0,"mechanic_serial",serial),
                Map.of("mechanic_phase",1,"mechanic_serial",serial+1,"mechanic_ready",tick+new ProfessionalSpecialization(store,this).mechanicTicks(p,new ResidentTalents(store,this).fabrication(p,80)),"mechanic_due",tick+24000,"mechanic_check_step",0,"mechanic_check_hits",0),
                Map.of("mechanic_reserved",0,"workshop_scrap",s,"workshop_component",el,"workshop_budget",cash),
                Map.of("mechanic_reserved",1,"workshop_scrap",s-2,"workshop_component",el-1,"workshop_budget",cash-14));
        }
    }
    public int inspectionStep(UUID p){return store.get(p,"mechanic_check_step");}
    public int inspectionHits(UUID p){return store.get(p,"mechanic_check_hits");}
    public MechanicInspection.Question inspection(UUID p,int tick){
        synchronized(store){Mechanic job=mechanic(p);int step=inspectionStep(p);
            return job==null||career(p)!=Career.MECHANIC||tick<job.ready||tick>=job.deadline||step>=3||store.global("mechanic_reserved")!=1?null:MechanicInspection.question(p,job.serial,step);}
    }
    public boolean inspect(UUID p,MechanicInspection.Question expected,MechanicInspection.Action action,int tick)throws IOException{
        synchronized(store){if(expected==null||!expected.equals(inspection(p,tick))||!expected.options().contains(action))return false;
            int hits=inspectionHits(p);return store.transact(p,Map.of("mechanic_phase",1,"mechanic_serial",expected.serial(),"mechanic_check_step",expected.stage(),"mechanic_check_hits",hits),
                Map.of("mechanic_check_step",expected.stage()+1,"mechanic_check_hits",hits+(action==expected.fault().correct?1:0)),Map.of(),Map.of());}
    }
    public boolean completeMechanic(UUID p,Mechanic expected,int day,int tick)throws IOException{
        synchronized(store){
            Mechanic job=mechanic(p);
            if(job==null||!job.equals(expected)||tick<job.ready||tick>=job.deadline||remaining(p,day)==0)return false;
            int kits=workshopKits(),balance=credits(p);
            if(kits+(rookCargo()?1:0)>=6||balance>Integer.MAX_VALUE-14||store.global("mechanic_reserved")!=1)return false;
            int old=store.get(p,"quota_day"),ordinary=store.get(p,"ordinary");
            Map<String,Integer> prev=new HashMap<>(Map.of("mechanic_phase",1,"mechanic_serial",job.serial,"credits",balance,"xp",xp(p),"quota_day",old,"ordinary",ordinary));
            Map<String,Integer> next=new HashMap<>(Map.of("mechanic_phase",0,"mechanic_ready",0,"mechanic_due",0,"credits",balance+14,"xp",PaperDomainAccess.jobXp(xp(p),65,1),"quota_day",day(p,day),"ordinary",(day>old?0:ordinary)+1));
            if(intro(p)==ACTIVE){prev.put("intro",ACTIVE);next.put("intro",READY);}
            recordJob(p,prev,next);
            int checks=inspectionStep(p),hits=inspectionHits(p);
            prev.put("mechanic_check_step",checks);prev.put("mechanic_check_hits",hits);
            next.put("mechanic_check_step",0);next.put("mechanic_check_hits",0);
            next.put("mechanic_last_checked",checks);next.put("mechanic_last_precision",hits);
            if(career(p)==Career.MECHANIC){addProfession(p,day,60+new ProfessionalSpecialization(store,this).mechanicXp(p)+MechanicInspection.bonus(hits),prev,next);DistrictCampaign.proof(store,this,p,Career.MECHANIC,prev,next);}
            return store.transact(p,prev,next,Map.of("mechanic_reserved",1,"workshop_kits",kits,"mechanic_day",store.global("mechanic_day")),
                Map.of("mechanic_reserved",0,"workshop_kits",kits+1,"mechanic_day",tick/24000+1));
        }
    }
    public boolean cancelMechanic(UUID p,Mechanic expected)throws IOException{
        synchronized(store){
            Mechanic job=mechanic(p);
            if(job==null||!job.equals(expected))return false;
            int s=workshopStock(),el=workshopComponents(),cash=workshopCash();
            if(s>10||el>5||cash>Integer.MAX_VALUE-14||store.global("mechanic_reserved")!=1)throw new IOException("Mechanic escrow invalid");
            return store.transact(p,Map.of("mechanic_phase",1,"mechanic_serial",job.serial),Map.of("mechanic_phase",0,"mechanic_ready",0,"mechanic_due",0,"mechanic_check_step",0,"mechanic_check_hits",0),
                Map.of("mechanic_reserved",1,"workshop_scrap",s,"workshop_component",el,"workshop_budget",cash),
                Map.of("mechanic_reserved",0,"workshop_scrap",s+2,"workshop_component",el+1,"workshop_budget",cash+14));
        }
    }
    public boolean sellWorkshopComponent(UUID p,int expectedStock,int expectedCash,int expectedHolding)throws IOException{
        synchronized(store){
            int el=workshopComponents(),cash=workshopCash(),holding=count(p,Material.COMPONENT,false),balance=credits(p);
            if(el!=expectedStock||cash!=expectedCash||holding!=expectedHolding||el>=2||holding<1||cash<18||balance>Integer.MAX_VALUE-18)return false;
            return store.transact(p,Map.of("component",holding,"credits",balance),Map.of("component",holding-1,"credits",balance+18),
                Map.of("workshop_component",el,"workshop_budget",cash),Map.of("workshop_component",el+1,"workshop_budget",cash-18));
        }
    }
    // Transitional abstract transfer: moves conserved output and real cash; never fabricates kits.
    public boolean rookCargo(){return store.global("rook_kit")==1;}
    public boolean reserveRookKit(int day)throws IOException{
        synchronized(store){
            if(rookCargo()||!transferDue(day)||day<0||day==Integer.MAX_VALUE)return false;
            int kits=workshopKits(),cash=treasury();
            return store.transact(SYSTEM,Map.of(),Map.of(),Map.of("rook_kit",0,"workshop_kits",kits,"market_budget",cash,"rook_day",store.global("rook_day")),
                Map.of("rook_kit",1,"workshop_kits",kits-1,"market_budget",cash-32,"rook_day",day+1));
        }
    }
    public boolean deliverRookKit(int day)throws IOException{
        synchronized(store){
            int market=marketKits(),funds=store.global("workshop_service_funds");
            if(!rookCargo()||day<0||day==Integer.MAX_VALUE||market>=10||funds>Integer.MAX_VALUE-32)return false;
            return store.transact(SYSTEM,Map.of(),Map.of(),Map.of("rook_kit",1,"market_kits",market,"workshop_service_funds",funds,"kit_transfer_day",store.global("kit_transfer_day"),"rook_day",store.global("rook_day")),
                Map.of("rook_kit",0,"market_kits",market+1,"workshop_service_funds",funds+32,"kit_transfer_day",day+1,"rook_day",0));
        }
    }
    public boolean returnRookKit()throws IOException{
        synchronized(store){
            int kits=workshopKits(),cash=treasury();
            if(!rookCargo())return false;
            if(kits>=6||cash>Integer.MAX_VALUE-32)throw new IOException("Rook escrow invalid");
            return store.transact(SYSTEM,Map.of(),Map.of(),Map.of("rook_kit",1,"workshop_kits",kits,"market_budget",cash,"rook_day",store.global("rook_day")),
                Map.of("rook_kit",0,"workshop_kits",kits+1,"market_budget",cash+32,"rook_day",0));
        }
    }
    public boolean nightDue(int day){return store.global("export_day")<=day;}
    public boolean transferDue(int day){return !rookCargo()&&store.global("kit_transfer_day")<=day&&workshopKits()>0&&marketKits()<10&&treasury()>=32;}
    /** Bounded external commerce: only actual inventory is exported, never free cash. */
    public boolean export(int districtDay)throws IOException{
        synchronized(store){
            if(districtDay<0||districtDay==Integer.MAX_VALUE||store.global("export_day")>districtDay)return false;
            int cash=treasury(),s=stock(Material.SCRAP),e=stock(Material.COMPONENT),kits=marketKits(),work=workshopCash();
            int allowance=Math.min(120,Math.max(0,Integer.MAX_VALUE-cash-(rookCargo()?32:0)));
            int k=Math.min(4,Math.min(Math.max(0,kits-1),allowance/32));
            int n=Math.min(4,Math.min(Math.max(0,e-2),(allowance-k*32)/18));
            int m=Math.min(8,Math.min(Math.max(0,s-4),(allowance-k*32-n*18)/6));
            int value=k*32+n*18+m*6;
            // Canonical bounded outside allocation. Preserve room for pending escrow refunds.
            int escrow=0;for(UUID p:store.accountsWith("cargo_phase")){Delivery d=delivery(p);if(d!=null)escrow+=20+11*d.quantity;}
            escrow+=14*store.global("mechanic_reserved");
            int topup=Math.min(120,Math.max(0,600-work-escrow));
            Map<String,Integer> wb=new HashMap<>(Map.of("market_budget",cash,"market_scrap",s,"market_component",e,"market_kits",kits,"workshop_budget",work,"export_day",store.global("export_day"))),
                wa=new HashMap<>(Map.of("market_budget",cash+value,"market_scrap",s-m,"market_component",e-n,"market_kits",kits-k,"workshop_budget",work+topup,"export_day",districtDay+1));
            AdvancedRecovery.residue(store,false,k,wb,wa);
            int residue=store.global("electronic_residue")+n;wb.put("electronic_residue",store.global("electronic_residue"));wa.put("electronic_residue",residue%4);
            AdvancedRecovery.residue(store,true,residue/4,wb,wa);
            return store.transact(SYSTEM,Map.of(),Map.of(),wb,wa);
        }
    }
}
