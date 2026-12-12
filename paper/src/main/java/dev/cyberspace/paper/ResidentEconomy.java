package dev.cyberspace.paper;

import dev.cyberspace.workshop.PaperDomainAccess;
import java.io.IOException;
import java.util.*;

/** All spendable quantities and balances have one owner: the atomic resident store.
 * Standard T1 only; bought and harvested lots are deliberately non-interchangeable. */
public final class ResidentEconomy {
    public enum Career {
        RECOVERY("Recolector",true), LOGISTICS("Repartidor",false), TRADER("Comerciante",true),
        COOK("Cocinero",false), MECHANIC("Mecánico",false), CHEMIST("Alquimista",false), RIPPERDOC("Matasanos",false);
        public final String label; public final boolean enabled;
        Career(String label,boolean enabled){this.label=label;this.enabled=enabled;}
    }
    public enum Material {
        SCRAP("scrap","Chatarra T1",false,30), COMPONENT("component","Componentes T1",true,15);
        public final String key,label;public final boolean electronic;public final int limit;
        Material(String key,String label,boolean electronic,int limit){this.key=key;this.label=label;this.electronic=electronic;this.limit=limit;}
        public int bid(){return PaperDomainAccess.bid(electronic);}
        public int ask(){return (bid()*155+99)/100;}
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
        int total=0;for(Material m:Material.values())total+=slots(count(p,m,false))+slots(count(p,m,true));return total;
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
            if(intro(p)!=ACTIVE||n<2||s>Material.SCRAP.limit-2||remaining(p,today)==0)return false;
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
            int qty=PaperDomainAccess.yieldT1(m.electronic,rank,roll);
            if(!fits(p,m,false,qty))return 0;
            Map<String,Integer> prev=new HashMap<>(),next=new HashMap<>();
            prev.put(m.key,n);next.put(m.key,n+qty);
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
                (held<quantity||stock>m.limit-quantity||cash<total||credits>Integer.MAX_VALUE-total))return null;
            return new Quote(m,buy,retail,quantity,total,stock,cash,held,credits);
        }
    }
    public boolean trade(UUID p,Quote q)throws IOException{
        synchronized(store){
            if(q==null||!q.equals(quote(p,q.material,q.buy,q.retail,q.quantity)))return false;
            String key=q.retail?q.material.bought():q.material.key;
            int sign=q.buy?1:-1;
            return store.transact(p,Map.of(key,q.holdings,"credits",q.credits),Map.of(key,q.holdings+sign*q.quantity,"credits",q.credits-sign*q.total),
                Map.of(q.material.market(),q.stock,"market_budget",q.cash),Map.of(q.material.market(),q.stock-sign*q.quantity,"market_budget",q.cash+sign*q.total));
        }
    }
    /** Demand-driven commercial order, distinct from routine retail. World-day gating remains disabled
      * until the active district clock is ported. A UTC day is NOT a substitute for it. */
    public record Procurement(Material material,int quantity,int total,int stock,int day,int cash,int held,int credits){}
    public Procurement procurement(UUID p,Material m,int realDay,int districtDay){
        synchronized(store){
            if(career(p)!=Career.TRADER||remaining(p,realDay)==0||districtDay<0)return null;
            int last=store.global("procure_"+m.key);
            if(last>districtDay)return null; // stored day + 1, so zero means never settled
            int stock=stock(m),qty=Math.min(m.electronic?2:3,(m.electronic?4:8)-stock);
            int cash=treasury(),held=count(p,m,false),credits=credits(p),total=qty*m.bid()+2;
            if(qty<=0||held<qty||cash<total||credits>Integer.MAX_VALUE-total)return null;
            return new Procurement(m,qty,total,stock,districtDay,cash,held,credits);
        }
    }
    public boolean procure(UUID p,Procurement q,int realDay,int districtDay)throws IOException{
        synchronized(store){
            if(q==null||!q.equals(procurement(p,q.material,realDay,districtDay)))return false;
            int old=store.get(p,"quota_day"),ordinary=store.get(p,"ordinary");
            Map<String,Integer> prev=new HashMap<>(Map.of(q.material.key,q.held,"credits",q.credits,"quota_day",old,"ordinary",ordinary));
            Map<String,Integer> next=new HashMap<>(Map.of(q.material.key,q.held-q.quantity,"credits",q.credits+q.total,"quota_day",day(p,realDay),"ordinary",(realDay>old?0:ordinary)+1));
            addProfession(p,realDay,Math.min(120,q.quantity*9),prev,next);
            String marker="procure_"+q.material.key;
            return store.transact(p,prev,next,Map.of(q.material.market(),q.stock,"market_budget",q.cash,marker,store.global(marker)),
                Map.of(q.material.market(),q.stock+q.quantity,"market_budget",q.cash-q.total,marker,districtDay+1));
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
