package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;
import dev.cyberspace.workshop.PaperDomainAccess;

/** One ledger for colony vacancies, organic piles, harvested bodies and food processing. */
public final class SewerFood {
    private static final UUID SYSTEM=new UUID(0,0);
    private final ResidentStore s;private final ResidentEconomy e;
    public SewerFood(ResidentStore s,ResidentEconomy e)throws IOException{
        this.s=s;this.e=e;
        if(s.global("sewer_version")==0&&!s.transact(SYSTEM,Map.of(),Map.of(),Map.of("sewer_version",0),
            Map.of("sewer_version",1,"organic_waste",Math.max(2,s.global("organic_waste")))))throw new IOException("Sewer initialization");
        if(s.global("sewer_version")!=1)throw new IOException("Sewer schema");
    }
    public int count(UUID p,String key){return s.get(p,key);}
    public int organic(){return s.global("organic_waste");}
    public int pantry(){return s.global("rat_pantry");}
    public int raw(){return s.global("raw_meat");}
    public int cap(){return PaperDomainAccess.ratCap();}
    private String key(int slot,String kind){if(slot<0||slot>=cap())throw new IllegalArgumentException("colony slot");return "rat_"+slot+"_"+kind;}
    public int respawn(int slot){return s.global(key(slot,"respawn"));}
    public int generation(int slot){return s.global(key(slot,"generation"));}
    public int due(int slot){return s.global(key(slot,"dung_due"));}
    public record Pile(int cell,int expiry,int serial){}
    public Pile pile(int slot){int c=s.global(key(slot,"cell"));return c==0?null:new Pile(c,s.global(key(slot,"expiry")),s.global(key(slot,"pile_serial")));}
    public boolean admit(int slot,int tick,int roll)throws IOException{
        synchronized(s){
            if(tick<respawn(slot)||tick<0||tick>Integer.MAX_VALUE-6000||generation(slot)==Integer.MAX_VALUE)return false;
            // Each transient physical respawn gets a generation; unloading is not a harvest.
            int generation=generation(slot),due=due(slot);
            return s.transact(SYSTEM,Map.of(),Map.of(),Map.of(key(slot,"generation"),generation,key(slot,"dung_due"),due),
                Map.of(key(slot,"generation"),generation+1,key(slot,"dung_due"),due==0?tick+PaperDomainAccess.dungDelay(roll):due));
        }
    }
    public boolean hunt(UUID p,int slot,int generation,int tick,int day)throws IOException{
        synchronized(s){
            if(generation<=0||generation==Integer.MAX_VALUE||generation!=generation(slot)||tick<respawn(slot)||tick<0||tick>Integer.MAX_VALUE-1200||!e.fitsExtra(p,"rat_body",1))return false;
            int held=count(p,"rat_body");
            Map<String,Integer> prev=new HashMap<>(Map.of("rat_body",held)),next=new HashMap<>(Map.of("rat_body",held+1));
            e.addPractice(p,day,2,prev,next);FieldGuide.credit(s,p,FieldGuide.Entry.RAT,prev,next);
            // A kill consumes its generation immediately, before the entity is removed.
            return s.transact(p,prev,next,Map.of(key(slot,"generation"),generation,key(slot,"respawn"),respawn(slot),key(slot,"dung_due"),due(slot)),
                Map.of(key(slot,"generation"),generation+1,key(slot,"respawn"),tick+1200,key(slot,"dung_due"),0));
        }
    }
    public boolean drop(int slot,int generation,int tick,int cell,int roll)throws IOException{
        synchronized(s){
            if(generation!=generation(slot)||generation<=0||tick<respawn(slot)||due(slot)==0||tick<due(slot)||tick>Integer.MAX_VALUE-6000||cell<=0||cell>8192||pile(slot)!=null||organic()==0)return false;
            for(int i=0;i<cap();i++){Pile p=pile(i);if(p!=null&&p.cell==cell)return false;}
            int serial=s.global(key(slot,"pile_serial"));if(serial==Integer.MAX_VALUE)return false;
            return s.transact(SYSTEM,Map.of(),Map.of(),Map.of(key(slot,"generation"),generation,key(slot,"cell"),0,key(slot,"dung_due"),due(slot),"organic_waste",organic(),key(slot,"pile_serial"),serial),
                Map.of(key(slot,"cell"),cell,key(slot,"expiry"),tick+PaperDomainAccess.dungLife(),key(slot,"dung_due"),tick+PaperDomainAccess.dungDelay(roll),"organic_waste",organic()-1,key(slot,"pile_serial"),serial+1));
        }
    }
    public boolean clearExpired(int slot,int tick)throws IOException{
        synchronized(s){
            Pile p=pile(slot);if(p==null||tick<p.expiry)return false;
            return s.transact(SYSTEM,Map.of(),Map.of(),Map.of(key(slot,"cell"),p.cell,key(slot,"pile_serial"),p.serial),
                Map.of(key(slot,"cell"),0,key(slot,"expiry"),0));
        }
    }
    public boolean gather(UUID p,int slot,Pile expected,int tick,int day)throws IOException{
        synchronized(s){
            Pile actual=pile(slot);
            if(actual==null||!actual.equals(expected)||tick>=actual.expiry||!e.fitsExtra(p,"rat_dung",1))return false;
            int held=count(p,"rat_dung");Map<String,Integer> prev=new HashMap<>(Map.of("rat_dung",held)),next=new HashMap<>(Map.of("rat_dung",held+1));
            e.addPractice(p,day,2,prev,next);
            if(e.career(p)==ResidentEconomy.Career.RECOVERY)e.addProfession(p,day,6,prev,next);
            return s.transact(p,prev,next,Map.of(key(slot,"cell"),actual.cell,key(slot,"pile_serial"),actual.serial),Map.of(key(slot,"cell"),0,key(slot,"expiry"),0));
        }
    }
    public record Sale(int held,int pantry,int cash,int balance,int quantity,int total){}
    public Sale quote(UUID p){return quote(p,1);}
    public Sale quote(UUID p,int quantity){
        int held=count(p,"rat_body"),cash=s.global("food_cash"),balance=e.credits(p);
        var spec=new ProfessionalSpecialization(s,e);if(quantity!=1&&(quantity!=3||!spec.has(p,ProfessionalSpecialization.Node.TRADER_BULK)))return null;
        int total=quantity*PaperDomainAccess.ratPrice()+spec.traderMargin(p,quantity);
        if(held<quantity||pantry()+raw()+quantity>6||cash<total||balance>Integer.MAX_VALUE-total)return null;
        return new Sale(held,pantry(),cash,balance,quantity,total);
    }
    public boolean sell(UUID p,Sale q)throws IOException{return sell(p,q,(int)Math.floorDiv(System.currentTimeMillis(),86_400_000L));}
    public boolean sell(UUID p,Sale q,int day)throws IOException{
        synchronized(s){
            if(q==null||day<0||!q.equals(quote(p,q.quantity)))return false;
            Map<String,Integer> before=new HashMap<>(Map.of("rat_body",q.held,"credits",q.balance)),after=new HashMap<>(Map.of("rat_body",q.held-q.quantity,"credits",q.balance+q.total));
            if(e.career(p)==ResidentEconomy.Career.TRADER)e.addProfession(p,day,4*q.quantity+new ProfessionalSpecialization(s,e).traderXp(p,q.quantity),before,after);
            return s.transact(p,before,after,
                Map.of("rat_pantry",q.pantry,"food_cash",q.cash),Map.of("rat_pantry",q.pantry+q.quantity,"food_cash",q.cash-q.total));
        }
    }
    /** Two distinct stages: butchery then sanitation/energy. One operation per 100 active ticks. */
    public boolean process(int tick)throws IOException{return processAt(tick,false);}
    public boolean processNight(int tick)throws IOException{return Canteen.nightShift(tick)&&processAt(tick,true);}
    private boolean processAt(int tick,boolean night)throws IOException{
        synchronized(s){
            int before=s.global("food_process_due"),phase=tick/6000;
            if(tick<before||tick<0||tick>Integer.MAX_VALUE-100||(s.global("kitchen_reserved")!=0||s.global("pizza_reserved")!=0))return false;
            int last=s.global("food_process_phase"),count=last==phase?s.global("food_process_count"):0;
            if(count>=8)return false;
            String bk=night?"night_rat_pantry":"rat_pantry",rk=night?"night_raw_meat":"raw_meat",pk=night?"night_protein":"protein";
            int bodies=s.global(bk),raw=s.global(rk),cash=s.global("food_cash"),protein=s.global(pk);
            boolean butcher=bodies>0;
            if(protein>=(night?12:24)||!butcher&&(raw==0||cash<1))return false;
            return s.transact(SYSTEM,Map.of(),Map.of(),Map.of(bk,bodies,rk,raw,"food_cash",cash,pk,protein,"food_process_due",before,"food_process_phase",last,"food_process_count",s.global("food_process_count")),
                Map.of(bk,bodies-(butcher?1:0),rk,raw+(butcher?1:-1),"food_cash",cash-(butcher?0:1),pk,protein+(butcher?0:1),"food_process_due",tick+100,"food_process_phase",phase,"food_process_count",count+1));
        }
    }
}
