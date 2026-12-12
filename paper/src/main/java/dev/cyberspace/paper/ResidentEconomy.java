package dev.cyberspace.paper;

import dev.cyberspace.workshop.PaperDomainAccess;
import java.io.IOException;
import java.util.*;

/** All spendable quantities and balances have one owner: the atomic resident store.
 * Standard T1 only; bought and harvested lots are deliberately non-interchangeable. */
public final class ResidentEconomy {
    public enum Career {
        RECOVERY("Recolector",true), LOGISTICS("Repartidor",true), TRADER("Comerciante",true),
        COOK("Cocinero",false), MECHANIC("Mecánico",false), CHEMIST("Alquimista",false), RIPPERDOC("Matasanos",false);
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
    public int stock(Material m){return store.global(m.market());}
    public int treasury(){return store.global("market_budget");}
    public int capacity(UUID p){return intro(p)==CLAIMED?18:9;}
    private int slots(int n){return n/STACK+(n%STACK==0?0:1);}
    public int used(UUID p){
        int total=store.get(p,"wrench_owned")>0?1:0;for(Material m:Material.values())total+=slots(count(p,m,false))+slots(count(p,m,true));return total;
    }
    private boolean fits(UUID p,Material m,boolean bought,int add){
        int before=count(p,m,bought);return before<=Integer.MAX_VALUE-add&&used(p)-slots(before)+slots(before+add)<=capacity(p);
    }
    public int remaining(UUID p,int today){return Math.max(0,3-(today>store.get(p,"quota_day")?0:store.get(p,"ordinary")));}
    private int day(UUID p,int today){return Math.max(today,store.get(p,"quota_day"));}
    public boolean start(UUID p)throws IOException{
        synchronized(store){return intro(p)==NEW&&store.transact(p,Map.of("intro",0),Map.of("intro",ACTIVE),Map.of(),Map.of());}
    }
    public boolean favor(UUID p,int today)throws IOException{
        synchronized(store){
            int n=count(p,Material.SCRAP,false),s=stock(Material.SCRAP);
            if(delivery(p)!=null||intro(p)!=ACTIVE||n<2||s+store.global("cargo_reserved")>Material.SCRAP.limit-2||remaining(p,today)==0)return false;
            int old=store.get(p,"quota_day"),ordinary=store.get(p,"ordinary");
            return store.transact(p,Map.of("intro",ACTIVE,"scrap",n,"xp",xp(p),"quota_day",old,"ordinary",ordinary),
                Map.of("intro",READY,"scrap",n-2,"xp",PaperDomainAccess.welcomeXp(xp(p)),"quota_day",day(p,today),"ordinary",(today>old?0:ordinary)+1),
                Map.of("market_scrap",s),Map.of("market_scrap",s+2));
        }
    }
    public boolean claim(UUID p)throws IOException{
        synchronized(store){return intro(p)==READY&&used(p)<9&&store.transact(p,Map.of("intro",store.get(p,"intro")),Map.of("intro",CLAIMED),Map.of(),Map.of());}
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
            if(career(p)==Career.RECOVERY)addProfession(p,today,m.electronic?12:10,prev,next);
            return store.transactTimed(p,prev,next,Map.of(),Map.of(),"node."+node,before,
                Math.addExact(now,m.electronic?180_000L:90_000L))?qty:0;
        }
    }
    private void addProfession(UUID p,int today,int nominal,Map<String,Integer> prev,Map<String,Integer> next){
        int xp=professionalXp(p),earned=store.get(p,"profession_today"),day=store.get(p,"profession_day");
        int[] progress=PaperDomainAccess.professional(xp,earned,day,today,nominal);
        prev.put("profession_xp",xp);prev.put("profession_today",earned);prev.put("profession_day",day);
        next.put("profession_xp",progress[0]);next.put("profession_today",progress[1]);next.put("profession_day",progress[2]);
    }
    public record Quote(Material material,boolean buy,boolean retail,int quantity,int total,int stock,int cash,int holdings,int credits){}
    public Quote quote(UUID p,Material m,boolean buy,boolean retail,int quantity){
        synchronized(store){
            if(m==null||(quantity!=1&&quantity!=3)||buy&&!retail)return null;
            int stock=stock(m),cash=treasury(),held=count(p,m,retail),credits=credits(p),total=quantity*(buy?m.ask():m.bid());
            if(buy?(stock<quantity||credits<total||cash>Integer.MAX_VALUE-total||!fits(p,m,true,quantity)):
                (held<quantity||stock+(m==Material.SCRAP?store.global("cargo_reserved"):0)>m.limit-quantity||cash<total||credits>Integer.MAX_VALUE-total))return null;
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
            if(!q.buy&&!q.retail&&career(p)==Career.TRADER)addProfession(p,(int)Math.floorDiv(System.currentTimeMillis(),86_400_000L),Math.min(10,q.quantity*3)*3,prev,next);
            return store.transact(p,prev,next,
                Map.of(q.material.market(),q.stock,"market_budget",q.cash),Map.of(q.material.market(),q.stock-sign*q.quantity,"market_budget",q.cash+sign*q.total));
        }
    }
    /** Demand-driven commercial order, distinct from routine retail. World-day gating remains disabled
      * until the active district clock is ported. A UTC day is NOT a substitute for it. */
    public record Procurement(Material material,int quantity,int total,int stock,int day,int cash,int held,int credits){}
    public Procurement procurement(UUID p,Material m,int realDay,int districtDay){
        synchronized(store){
            if(delivery(p)!=null||career(p)!=Career.TRADER||remaining(p,realDay)==0||districtDay<0)return null;
            int last=store.global("procure_"+m.key);
            if(last>districtDay)return null; // stored day + 1, so zero means never settled
            int stock=stock(m),qty=Math.min(m.electronic?2:3,(m.electronic?4:8)-stock);
            int cash=treasury(),held=count(p,m,false),credits=credits(p),total=qty*m.bid()+2;
            if(qty<=0||stock+(m==Material.SCRAP?store.global("cargo_reserved"):0)>m.limit-qty||held<qty||cash<total||credits>Integer.MAX_VALUE-total)return null;
            return new Procurement(m,qty,total,stock,districtDay,cash,held,credits);
        }
    }
    public boolean procure(UUID p,Procurement q,int realDay,int districtDay)throws IOException{
        synchronized(store){
            if(q==null||!q.equals(procurement(p,q.material,realDay,districtDay)))return false;
            int old=store.get(p,"quota_day"),ordinary=store.get(p,"ordinary");
            Map<String,Integer> prev=new HashMap<>(Map.of(q.material.key,q.held,"credits",q.credits,"quota_day",old,"ordinary",ordinary));
            Map<String,Integer> next=new HashMap<>(Map.of(q.material.key,q.held-q.quantity,"credits",q.credits+q.total,"quota_day",day(p,realDay),"ordinary",(realDay>old?0:ordinary)+1));
            addProfession(p,realDay,Math.min(120,q.quantity*12),prev,next);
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
    public int workshopStock(){return store.global("workshop_scrap");}
    public int workshopCash(){return store.global("workshop_budget");}
    public record Delivery(int phase,int quantity,int deadline,int serial){}
    public Delivery delivery(UUID p){
        int phase=store.get(p,"cargo_phase");
        return phase==0?null:new Delivery(phase,store.get(p,"cargo_qty"),store.get(p,"cargo_due"),store.get(p,"cargo_serial"));
    }
    public int deliveryOffer(UUID p,int day){
        synchronized(store){
            if(delivery(p)!=null||remaining(p,day)==0)return 0;
            int cap=career(p)==Career.LOGISTICS?(rank(p)>=5?6:rank(p)>=3?5:4):2;
            int n=Math.max(0,Math.min(cap,Math.min(stock(Material.SCRAP),8-workshopStock()-store.global("cargo_reserved"))));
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
            if(s+d.quantity>Material.SCRAP.limit||reserved<d.quantity||cash>Integer.MAX_VALUE-(20+11*d.quantity))throw new IOException("Cargo conservation failure");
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
            if(stock+n>12||reserved<n||merchant>Integer.MAX_VALUE-6*n||credits>Integer.MAX_VALUE-wage)return false;
            int old=store.get(p,"quota_day"),ordinary=store.get(p,"ordinary");
            Map<String,Integer> prev=new HashMap<>(Map.of("cargo_phase",2,"cargo_serial",d.serial,"credits",credits,"quota_day",old,"ordinary",ordinary,"xp",xp(p)));
            Map<String,Integer> next=new HashMap<>(Map.of("cargo_phase",0,"cargo_qty",0,"cargo_due",0,"credits",credits+wage,
                "quota_day",day(p,day),"ordinary",(day>old?0:ordinary)+1,"xp",PaperDomainAccess.jobXp(xp(p),n>=4?110:60,n>=4?2:1)));
            if(intro(p)==ACTIVE){prev.put("intro",ACTIVE);next.put("intro",READY);}
            if(career(p)==Career.LOGISTICS)addProfession(p,day,Math.min(120,20*n),prev,next);
            return store.transact(p,prev,next,Map.of("workshop_scrap",stock,"cargo_reserved",reserved,"market_budget",merchant),
                Map.of("workshop_scrap",stock+n,"cargo_reserved",reserved-n,"market_budget",merchant+6*n));
        }
    }
    public void expire(int tick)throws IOException{
        for(UUID p:store.accountsWith("cargo_phase")){
            Delivery d=delivery(p);if(d!=null&&tick>=d.deadline)cancelDelivery(p,d);
        }
    }
    /** Bounded external commerce: only actual inventory is exported, never free cash. */
    public boolean export(int districtDay)throws IOException{
        synchronized(store){
            if(districtDay<0||districtDay==Integer.MAX_VALUE||store.global("export_day")>districtDay)return false;
            int cash=treasury(),s=stock(Material.SCRAP),e=stock(Material.COMPONENT);
            int n=Math.min(4,Math.max(0,e-2)),m=Math.min(8,Math.min(Math.max(0,s-4),(120-n*18)/6));
            int value=n*18+m*6;
            if(value<=0||cash>Integer.MAX_VALUE-value)return false;
            return store.transact(SYSTEM,Map.of(),Map.of(),Map.of("market_budget",cash,"market_scrap",s,"market_component",e,"export_day",store.global("export_day")),
                Map.of("market_budget",cash+value,"market_scrap",s-m,"market_component",e-n,"export_day",districtDay+1));
        }
    }
}
