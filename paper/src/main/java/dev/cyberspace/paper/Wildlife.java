package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;

/** Bounded living populations, persistent injuries, corpses and guano.
 * Logical slot generations are authoritative; a recreated actor is not a new animal. */
public final class Wildlife {
    private static final UUID SYSTEM=new UUID(0,0);
    public enum Species {
        BAT(6,6,800),MUTANT(8,56,1800);
        public final int cap,hp2,vacancy;
        Species(int cap,int hp2,int vacancy){this.cap=cap;this.hp2=hp2;this.vacancy=vacancy;}
    }
    public record Animal(int generation,int health,int vacancy,int due){}
    public record Pile(int cell,int expiry,int serial,int priority){}
    private final ResidentStore s;private final ResidentEconomy e;private final AdvancedRecovery advanced;private final DistrictCampaign story;
    public Wildlife(ResidentStore s,ResidentEconomy e,AdvancedRecovery advanced,DistrictCampaign story)throws IOException{
        this.s=s;this.e=e;this.advanced=advanced;this.story=story;
        if(s.global("wild_version")==0&&!s.transact(SYSTEM,Map.of(),Map.of(),Map.of("wild_version",0),Map.of("wild_version",1,"mutant_organic",6)))throw new IOException("Wildlife initialization");
        if(s.global("wild_version")!=1)throw new IOException("Wildlife schema");
    }
    private String k(Species type,int slot,String field){
        if(slot<0||slot>=type.cap)throw new IllegalArgumentException("wild slot");
        return "wild_"+type.name().toLowerCase(Locale.ROOT)+"_"+slot+"_"+field;
    }
    private int get(Species t,int i,String field){return s.global(k(t,i,field));}
    public Animal animal(Species t,int i){return new Animal(get(t,i,"generation"),get(t,i,"health"),get(t,i,"vacancy"),get(t,i,"due"));}
    private Pile pile(Species t,int i,String prefix){
        int cell=get(t,i,prefix+"_cell");
        return cell==0?null:new Pile(cell,get(t,i,prefix+"_expiry"),get(t,i,prefix+"_serial"),get(t,i,prefix+"_priority"));
    }
    public Pile corpse(Species t,int i){return pile(t,i,"corpse");}
    public Pile guano(int i){return pile(Species.BAT,i,"guano");}
    public boolean permitted(UUID p,Species t){return t==Species.BAT||story.permitted(p,DistrictCampaign.Zone.DEEP);}
    public boolean admit(Species t,int i,int tick,int roll)throws IOException{
        synchronized(s){
            Animal a=animal(t,i);String global="wild_arrival_"+t.name();int next=s.global(global);
            if(tick<0||tick>Integer.MAX_VALUE-6000||roll<0||roll>1200||tick<next)return false;
            if(a.health>0)return s.transact(SYSTEM,Map.of(),Map.of(),Map.of(global,next),Map.of(global,tick+200));
            if(t==Species.MUTANT&&ContainmentOperation.suppressed(s,i,tick))return false;
            if(tick<a.vacancy||corpse(t,i)!=null||a.generation==Integer.MAX_VALUE)return false;
            return s.transact(SYSTEM,Map.of(),Map.of(),Map.of(k(t,i,"generation"),a.generation,k(t,i,"health"),0,global,next),
                Map.of(k(t,i,"generation"),a.generation+1,k(t,i,"health"),t.hp2,k(t,i,"due"),tick+1800+roll,global,tick+200));
        }
    }
    public int strike(UUID p,Species t,int i,int generation,int damage2,int tick,int cell,int day)throws IOException{
        synchronized(s){
            Animal a=animal(t,i);
            if(!permitted(p,t)||a.generation!=generation||a.health<=0||damage2<=0||tick<0||tick>Integer.MAX_VALUE-6000||cell<=0||cell>16384||day<0)return -1;
            int hp=Math.max(0,a.health-damage2);int effective=a.health-hp;
            Map<String,Integer> wb=new HashMap<>(Map.of(k(t,i,"health"),a.health,k(t,i,"generation"),generation)),wa=new HashMap<>(Map.of(k(t,i,"health"),hp));
            Map<String,Integer> before=new HashMap<>(),after=new HashMap<>();
            String genKey=k(t,i,"damage_generation"),damageKey=k(t,i,"damage");
            int oldGen=s.get(p,genKey),oldDamage=s.get(p,damageKey);
            int total=Math.min(t.hp2,(oldGen==generation?oldDamage:0)+effective);
            before.put(genKey,oldGen);before.put(damageKey,oldDamage);
            after.put(genKey,generation);after.put(damageKey,total);
            if(hp>0)return s.transact(p,before,after,wb,wa)?hp:-1;
            if(corpse(t,i)!=null)return -1;
            wb.put(k(t,i,"corpse_cell"),0);
            wa.putAll(Map.of(k(t,i,"corpse_cell"),cell,k(t,i,"corpse_serial"),generation,k(t,i,"corpse_expiry"),tick+3600,k(t,i,"corpse_priority"),tick+400,k(t,i,"vacancy"),tick+t.vacancy));
            Map<UUID,Integer> contributions=new TreeMap<>();
            for(UUID member:s.accountsWith(genKey))if(s.get(member,genKey)==generation&&s.get(member,damageKey)>0)contributions.put(member,s.get(member,damageKey));
            contributions.put(p,total);
            // A quarter of the actual health is required for combat practice.
            // The fixed nominal pool is proportional to health, not multiplied by group size.
            Map<UUID,Map<String,Integer>> groupBefore=new HashMap<>(),groupAfter=new HashMap<>();
            groupBefore.put(p,before);groupAfter.put(p,after);
            UUID claim=HuntParticipation.claim(contributions);
            String owner=k(t,i,"claim");
            groupBefore.computeIfAbsent(claim,id->new HashMap<>()).put(owner,s.get(claim,owner));
            groupAfter.computeIfAbsent(claim,id->new HashMap<>()).put(owner,generation);
            for(var entry:contributions.entrySet()){
                int nominal=HuntParticipation.practice(t,entry.getValue());
                if(nominal<=0)continue;
                UUID member=entry.getKey();
                var mb=groupBefore.computeIfAbsent(member,id->new HashMap<>());var ma=groupAfter.computeIfAbsent(member,id->new HashMap<>());
                e.addPracticeTier(member,day,nominal,t==Species.BAT?2:3,mb,ma);FieldGuide.credit(s,member,FieldGuide.species(t,i),mb,ma);
            }
            if(t==Species.MUTANT)ContainmentOperation.credit(s,p,i,cell,tick,before,after,wb,wa);
            return s.transactGroup(groupBefore,groupAfter,wb,wa)?0:-1;
        }
    }
    public boolean produceGuano(int slot,int generation,int tick,int cell,int roll)throws IOException{
        synchronized(s){
            Species t=Species.BAT;Animal a=animal(t,slot);int serial=get(t,slot,"guano_serial");
            if(a.health<=0||a.generation!=generation||tick<a.due||tick>Integer.MAX_VALUE-6000||cell<=0||cell>16384||roll<0||roll>1200||guano(slot)!=null||serial==Integer.MAX_VALUE)return false;
            for(int i=0;i<t.cap;i++){Pile p=guano(i);if(p!=null&&p.cell==cell)return false;}
            return s.transact(SYSTEM,Map.of(),Map.of(),Map.of(k(t,slot,"guano_cell"),0,k(t,slot,"due"),a.due,k(t,slot,"guano_serial"),serial),
                Map.of(k(t,slot,"guano_cell"),cell,k(t,slot,"due"),tick+1800+roll,k(t,slot,"guano_serial"),serial+1,k(t,slot,"guano_expiry"),tick+6000));
        }
    }
    public boolean expire(Species t,int i,boolean guano,int tick)throws IOException{
        synchronized(s){
            String kind=guano?"guano":"corpse";Pile p=pile(t,i,kind);
            return p!=null&&tick>=p.expiry&&s.transact(SYSTEM,Map.of(),Map.of(),Map.of(k(t,i,kind+"_cell"),p.cell,k(t,i,kind+"_serial"),p.serial),Map.of(k(t,i,kind+"_cell"),0,k(t,i,kind+"_expiry"),0));
        }
    }
    public boolean specialist(UUID p,AdvancedRecovery.Tool tool){
        return e.career(p)==ResidentEconomy.Career.RECOVERY&&advanced.equipped(p)==tool&&advanced.owns(p,tool)&&advanced.durability(p,tool)>0&&e.rank(p)>=tool.tier&&RulesBridge.level(e.xp(p))>=(tool.tier==2?6:15);
    }
    public boolean collect(UUID p,Species t,int slot,Pile expected,boolean guano,boolean skilled,int tick,int day)throws IOException{
        synchronized(s){
            String type=guano?"guano":"corpse";Pile actual=pile(t,slot,type);
            if(actual==null||!actual.equals(expected)||tick<0||tick>=actual.expiry||!permitted(p,t)||guano&&t!=Species.BAT)return false;
            if(!guano&&tick<actual.priority&&s.get(p,k(t,slot,"claim"))!=actual.serial)return false;
            AdvancedRecovery.Tool tool=guano?AdvancedRecovery.Tool.SCOOP:AdvancedRecovery.Tool.SAMPLER;
            if((skilled||t==Species.MUTANT)&&!specialist(p,tool))return false;
            String output=guano?(skilled?"guano_clean":"guano_dirty"):t==Species.BAT?"bat_body":"mutant_meat";
            Map<String,Integer> before=new HashMap<>(),after=new HashMap<>();
            if(!e.extraExchange(p,Map.of(output,1),before,after))return false;
            if(skilled||t==Species.MUTANT){before.put(tool.dur(),advanced.durability(p,tool));after.put(tool.dur(),advanced.durability(p,tool)-1);}
            e.addPracticeTier(p,day,guano?(skilled?8:2):t==Species.BAT?(RulesBridge.level(e.xp(p))>=6?5:2):8,t==Species.BAT?2:3,before,after);
            if(e.career(p)==ResidentEconomy.Career.RECOVERY&&(skilled||t==Species.MUTANT))e.addProfessionTier(p,day,16,t==Species.BAT?2:3,before,after);
            return s.transact(p,before,after,Map.of(k(t,slot,type+"_cell"),actual.cell,k(t,slot,type+"_serial"),actual.serial),Map.of(k(t,slot,type+"_cell"),0,k(t,slot,type+"_expiry"),0));
        }
    }
    public boolean condensed(int tick,int living)throws IOException{
        synchronized(s){
            if(tick<0||tick>Integer.MAX_VALUE-3600)return false;
            int waste=s.global("organic_waste"),deep=s.global("mutant_organic"),stock=advanced.stock(AdvancedRecovery.Deposit.SUB3),due=s.global("mutant_condensed_due");
            int move=waste>=6&&deep<=10?2:0;
            boolean produce=living>=2&&tick>=due&&deep+move>=5&&stock<3;
            if(move==0&&!produce)return false;
            String pool=AdvancedRecovery.Deposit.SUB3.pool();
            return s.transact(SYSTEM,Map.of(),Map.of(),Map.of("organic_waste",waste,"mutant_organic",deep,pool,stock,"mutant_condensed_due",due),
                Map.of("organic_waste",waste-move,"mutant_organic",deep+move-(produce?3:0),pool,stock+(produce?1:0),"mutant_condensed_due",produce?tick+3600:due));
        }
    }
}
