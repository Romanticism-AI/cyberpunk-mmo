package dev.cyberspace.paper;

import dev.cyberspace.workshop.PaperDomainAccess;
import java.io.IOException;
import java.util.*;

/** Mara brokers genuine sustained shortages, independent of the three ordinary jobs.
 * Reservation gives exclusive custody of an offer, not guaranteed payment if demand disappears. */
public final class PriorityContracts {
    private static final UUID SYSTEM=new UUID(0,0);
    static final int GRACE=6000, DURATION=24000;
    public enum Kind {
        WATER(UrbanServices.Kind.WATER,28,4),
        INDUSTRY(UrbanServices.Kind.INDUSTRY,48,3),
        FOOD(UrbanServices.Kind.FOOD,24,4);
        public final UrbanServices.Kind site;public final int pay,quantity;
        Kind(UrbanServices.Kind site,int pay,int quantity){this.site=site;this.pay=pay;this.quantity=quantity;}
        public String inputs(){return switch(this){case WATER->"4 aguas tratadas";case INDUSTRY->"3 CH + 1 EL originales T1";case FOOD->"4 cuerpos de rata";};}
        String prefix(){return "priority_"+name().toLowerCase(Locale.ROOT)+"_";}
        String budget(){return this==INDUSTRY?"workshop_budget":"food_cash";}
    }
    private final ResidentStore s;private final ResidentEconomy e;
    public PriorityContracts(ResidentStore s,ResidentEconomy e){this.s=s;this.e=e;}
    public int merits(UUID p){return s.get(p,"mara_merits");}
    public int remaining(UUID p,int day){return day>=0&&day<Integer.MAX_VALUE&&s.get(p,"priority_used_day")<=day?1:0;}
    public boolean critical(Kind k){
        return switch(k){
            case WATER -> s.global("drinking")<=2;
            case INDUSTRY -> (e.workshopStock()<=2||e.workshopComponents()==0)&&e.workshopStock()+s.global("cargo_reserved")+2*s.global("mechanic_reserved")+3<=12&&e.workshopComponents()+s.global("mechanic_reserved")+1<=6;
            case FOOD -> s.global("night_rations")<=4&&s.global("night_protein")<=2&&s.global("night_rat_pantry")+s.global("night_raw_meat")<=2;
        };
    }
    public boolean funded(Kind k){return s.global(k.budget())>=k.pay;}
    private int since(Kind k){return s.global(k.prefix()+"since");}
    private int reserved(Kind k){return s.global(k.prefix()+"reserved");}
    public int waitTicks(Kind k,int tick){int since=since(k);return since==0?GRACE:(int)Math.max(0,GRACE-((long)tick-(since-1L)));}
    public record Offer(Kind kind,int shortage,int districtDay){}
    public record Order(Kind kind,int serial,int deadline){}
    public Order order(UUID p){
        int kind=s.get(p,"priority_kind");
        if(kind<1||kind>Kind.values().length)return null;
        return new Order(Kind.values()[kind-1],s.get(p,"priority_serial"),s.get(p,"priority_deadline"));
    }
    public Offer quote(UUID p,Kind k,int tick,int day){
        synchronized(s){
            if(k==null||tick<0||tick>Integer.MAX_VALUE-DURATION||remaining(p,day)==0||e.intro(p)!=ResidentEconomy.CLAIMED||
                order(p)!=null||s.get(p,"intervention_side")!=0||!critical(k)||!funded(k)||since(k)==0||waitTicks(k,tick)>0||reserved(k)!=0||s.global(k.prefix()+"done")>tick/24000)return null;
            return new Offer(k,since(k),tick/24000);
        }
    }
    public boolean reserve(UUID p,Offer expected,int tick,int day)throws IOException{
        synchronized(s){
            if(expected==null||!expected.equals(quote(p,expected.kind,tick,day)))return false;
            Kind k=expected.kind;int serial=s.global(k.prefix()+"serial");
            if(serial==Integer.MAX_VALUE)return false;
            return s.transact(p,Map.of("priority_kind",0),Map.of("priority_kind",k.ordinal()+1,"priority_serial",serial+1,"priority_deadline",tick+DURATION),
                Map.of(k.prefix()+"reserved",0,k.prefix()+"serial",serial),Map.of(k.prefix()+"reserved",serial+1,k.prefix()+"serial",serial+1));
        }
    }
    public boolean cancel(UUID p,Order expected)throws IOException{
        synchronized(s){
            Order o=order(p);if(o==null||!o.equals(expected)||reserved(o.kind)!=o.serial)return false;
            return s.transact(p,Map.of("priority_kind",o.kind.ordinal()+1,"priority_serial",o.serial),Map.of("priority_kind",0,"priority_serial",0,"priority_deadline",0),
                Map.of(o.kind.prefix()+"reserved",o.serial),Map.of(o.kind.prefix()+"reserved",0));
        }
    }
    public void monitor(int tick)throws IOException{
        synchronized(s){
            if(tick<0||tick==Integer.MAX_VALUE)return;
            Map<String,Integer> wb=new HashMap<>(),wa=new HashMap<>();
            for(Kind k:Kind.values()){
                int old=since(k),next=critical(k)&&funded(k)?old==0?tick+1:old:0;
                if(old!=next){wb.put(k.prefix()+"since",old);wa.put(k.prefix()+"since",next);}
            }
            if(!wa.isEmpty()&&!s.transact(SYSTEM,Map.of(),Map.of(),wb,wa))throw new IOException("Priority monitor conflict");
            for(UUID p:s.accountsWith("priority_kind")){
                Order o=order(p);
                if(o!=null&&(tick>=o.deadline||!critical(o.kind)||!funded(o.kind)))cancel(p,o);
            }
        }
    }
    public boolean settle(UUID p,Order expected,Kind site,int tick,int day)throws IOException{
        synchronized(s){
            Order o=order(p);
            if(o==null||!o.equals(expected)||o.kind!=site||tick<0||tick>=o.deadline||remaining(p,day)==0||reserved(site)!=o.serial||
                !critical(site)||!funded(site)||s.global(site.prefix()+"done")>tick/24000||e.credits(p)>Integer.MAX_VALUE-site.pay)return false;
            int balance=e.credits(p),cash=s.global(site.budget()),xp=e.xp(p);
            Map<String,Integer> prev=new HashMap<>(Map.of("priority_kind",site.ordinal()+1,"priority_serial",o.serial,"priority_used_day",s.get(p,"priority_used_day"),"mara_merits",merits(p),"credits",balance,"xp",xp));
            Map<String,Integer> next=new HashMap<>(Map.of("priority_kind",0,"priority_serial",0,"priority_deadline",0,"priority_used_day",day+1,"mara_merits",Math.min(10000,merits(p)+1),"credits",balance+site.pay,"xp",PaperDomainAccess.jobXp(xp,130,2)));
            Map<String,Integer> wb=new HashMap<>(Map.of(site.prefix()+"reserved",o.serial,site.prefix()+"done",s.global(site.prefix()+"done"),site.prefix()+"since",since(site),site.budget(),cash)),
                wa=new HashMap<>(Map.of(site.prefix()+"reserved",0,site.prefix()+"done",tick/24000+1,site.prefix()+"since",0,site.budget(),cash-site.pay));
            switch(site){
                case WATER -> {if(!consume(p,"clean_water",4,prev,next))return false;stock("drinking",4,wb,wa);}
                case INDUSTRY -> {if(!consume(p,"scrap",3,prev,next)||!consume(p,"component",1,prev,next))return false;stock("workshop_scrap",3,wb,wa);stock("workshop_component",1,wb,wa);}
                case FOOD -> {if(!consume(p,"rat_body",4,prev,next))return false;stock("night_rat_pantry",4,wb,wa);}
            }
            if(e.career(p)==ResidentEconomy.Career.LOGISTICS)e.addProfessionTier(p,day,80,2,prev,next);
            e.recordJob(p,prev,next);
            Factions.award(s,p,Factions.Side.MILITECH,6,tick/24000,prev,next);
            return s.transact(p,prev,next,wb,wa);
        }
    }
    private boolean consume(UUID p,String key,int quantity,Map<String,Integer> before,Map<String,Integer> after){
        int n=s.get(p,key);if(n<quantity)return false;before.put(key,n);after.put(key,n-quantity);return true;
    }
    private void stock(String key,int quantity,Map<String,Integer> before,Map<String,Integer> after){
        int n=s.global(key);before.put(key,n);after.put(key,n+quantity);
    }
}
