package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;
import dev.cyberspace.workshop.PaperDomainAccess;

/** Explicit mapped advanced deposits, exact tool recipes and finite industrial residue. */
public final class AdvancedRecovery {
    private static final UUID SYSTEM=new UUID(0,0);
    public enum Tool {
        HAMMER("Martillo de precisión",2,3,1,0,0,0,140),
        DRILL("Cizalla hidráulica",3,20,10,4,3,0,220),
        CIRCUIT("Extractor de circuitos",3,12,14,2,5,1,140),
        CORER("Barrena de sustrato sellada",3,16,10,3,3,0,120),
        SCOOP("Espátula de guano",2,2,1,0,0,0,100),
        SAMPLER("Muestreador biológico sellado",3,10,9,2,3,0,80);
        public final String label;public final int tier,ch,el,advancedCH,advancedEL,selectedEL,durability;
        Tool(String label,int tier,int ch,int el,int advancedCH,int advancedEL,int selectedEL,int durability){
            this.label=label;this.tier=tier;this.ch=ch;this.el=el;this.advancedCH=advancedCH;this.advancedEL=advancedEL;this.selectedEL=selectedEL;this.durability=durability;
        }
        String key(){return "adv_tool_"+name().toLowerCase(Locale.ROOT);}
        String dur(){return key()+"_dur";}
    }
    public enum Deposit {
        CH2("Chatarra T2","scrap",2,72,58,112,220,8,12,2,Tool.HAMMER,null),
        EL2("Componentes T2","component",2,88,58,112,260,10,6,1,Tool.HAMMER,null),
        CH3("Chatarra industrial T3","scrap",3,114,65,93,380,14,18,8,Tool.DRILL,DistrictCampaign.Zone.YARD),
        EL3("Componentes avanzados T3","component",3,121,65,105,440,16,8,4,Tool.CIRCUIT,DistrictCampaign.Zone.YARD),
        SUB3("Sustrato condensado T3","substrate",3,75,50,113,360,12,6,6,Tool.CORER,DistrictCampaign.Zone.DEEP);
        public final String label,family;public final int tier,x,y,z,ticks,xp,cap,initial;
        public final Tool tool;public final DistrictCampaign.Zone zone;
        Deposit(String label,String family,int tier,int x,int y,int z,int ticks,int xp,int cap,int initial,Tool tool,DistrictCampaign.Zone zone){
            this.label=label;this.family=family;this.tier=tier;this.x=x;this.y=y;this.z=z;this.ticks=ticks;this.xp=xp;this.cap=cap;this.initial=initial;this.tool=tool;this.zone=zone;
        }
        public int[] pos(){return new int[]{x,y,z};}
        String pool(){return "deposit_"+name().toLowerCase(Locale.ROOT);}
        public String item(int grade){return family+"_t"+tier+"_g"+grade;}
    }
    private final ResidentStore s;private final ResidentEconomy e;private final DistrictCampaign story;
    public AdvancedRecovery(ResidentStore s,ResidentEconomy e,DistrictCampaign story)throws IOException{
        this.s=s;this.e=e;this.story=story;
        if(s.global("advanced_version")==0){
            Map<String,Integer> after=new HashMap<>(Map.of("advanced_version",1));
            for(Deposit d:Deposit.values())after.put(d.pool(),d.initial);
            if(!s.transact(SYSTEM,Map.of(),Map.of(),Map.of("advanced_version",0),after))throw new IOException("Advanced initialization");
        }
        if(s.global("advanced_version")!=1)throw new IOException("Advanced schema");
    }
    public static List<String> resourceKeys(){
        List<String> keys=new ArrayList<>();
        for(Deposit d:Deposit.values())for(int grade=1;grade<=3;grade++)keys.add(d.item(grade));
        return List.copyOf(keys);
    }
    public static String label(String key){
        for(Deposit d:Deposit.values())for(int grade=1;grade<=3;grade++)if(d.item(grade).equals(key)||AdvancedMarket.retail(d,grade).equals(key))return (key.endsWith("_retail")?"Comprado · ":"Original · ")+d.label+" · "+(grade==1?"Estándar":grade==2?"Seleccionado":"Superior");
        return key;
    }
    public int stock(Deposit d){return s.global(d.pool());}
    public int durability(UUID p,Tool t){return s.get(p,t.dur());}
    public boolean owns(UUID p,Tool t){return s.get(p,t.key())==1;}
    public Tool equipped(UUID p){int n=s.get(p,"advanced_equipped");return n>0&&n<=Tool.values().length?Tool.values()[n-1]:null;}
    private boolean eligible(UUID p,int tier){return e.career(p)==ResidentEconomy.Career.RECOVERY&&e.rank(p)>=tier&&PaperDomainAccess.level(e.xp(p))>=(tier==2?6:15);}
    private List<String> keys(String family){
        List<String> result=new ArrayList<>(List.of(family+"_retail",family));
        for(int tier=2;tier<=3;tier++)for(int grade=1;grade<=3;grade++){String k=family+"_t"+tier+"_g"+grade;result.add(k+"_retail");result.add(k);}
        return result;
    }
    private boolean inputs(UUID p,String family,int total,int advanced,int selected,Map<String,Integer> before,Map<String,Integer> after){
        List<String> keys=keys(family);int[] tier=new int[keys.size()],grade=tier.clone(),stock=tier.clone();
        for(int i=0;i<keys.size();i++){tier[i]=i<2?1:2+(i-2)/6;grade[i]=i<2?1:1+((i-2)/2)%3;stock[i]=s.get(p,keys.get(i));}
        int[] taken=PaperDomainAccess.industrialPlan(tier,grade,stock,total,advanced,selected);
        if(taken==null)return false;
        for(int i=0;i<keys.size();i++)if(taken[i]>0){before.put(keys.get(i),stock[i]);after.put(keys.get(i),stock[i]-taken[i]);}
        return true;
    }
    private boolean materialPlan(UUID p,int ch,int el,int advCH,int advEL,int selected,boolean addTool,Map<String,Integer> before,Map<String,Integer> after){
        if(!inputs(p,"scrap",ch,advCH,0,before,after)||!inputs(p,"component",el,advEL,selected,before,after))return false;
        int slots=e.used(p)+(addTool?1:0);
        for(String k:before.keySet())slots+=e.slots(after.get(k))-e.slots(before.get(k));
        return slots<=e.capacity(p);
    }
    public boolean fabricate(UUID p,Tool t)throws IOException{
        synchronized(s){
            if(t==null||owns(p,t)||!eligible(p,t.tier)||s.global("gear_reserved")!=0||s.global("mechanic_reserved")!=0)return false;
            Map<String,Integer> before=new HashMap<>(),after=new HashMap<>();
            if(!materialPlan(p,t.ch,t.el,t.advancedCH,t.advancedEL,t.selectedEL,true,before,after))return false;
            before.put(t.key(),0);after.put(t.key(),1);after.put(t.dur(),t.durability);
            return s.transact(p,before,after,Map.of(),Map.of());
        }
    }
    public boolean repair(UUID p,Tool t)throws IOException{
        synchronized(s){
            if(t==null||!owns(p,t)||!eligible(p,t.tier)||durability(p,t)>3*t.durability/4||s.global("gear_reserved")!=0||s.global("mechanic_reserved")!=0)return false;
            int ch=t.tier==3?(t.ch+4)/5:1,el=t.tier==3?(t.el+4)/5:0,old=durability(p,t);
            Map<String,Integer> before=new HashMap<>(),after=new HashMap<>();
            if(!materialPlan(p,ch,el,t.tier==3?1:0,0,0,false,before,after))return false;
            before.put(t.dur(),old);after.put(t.dur(),Math.min(t.durability,old+t.durability/2));
            return s.transact(p,before,after,Map.of(),Map.of());
        }
    }
    public boolean equip(UUID p,Tool t)throws IOException{
        synchronized(s){
            if(t!=null&&(!owns(p,t)||durability(p,t)==0||!eligible(p,t.tier)))return false;
            int old=s.get(p,"advanced_equipped"),n=t==null?0:t.ordinal()+1;
            return old!=n&&s.transact(p,Map.of("advanced_equipped",old),Map.of("advanced_equipped",n),Map.of(),Map.of());
        }
    }
    public long due(Deposit d){return s.timestamp("advanced."+d.name());}
    public boolean canHarvest(UUID p,Deposit d,long now){
        return now>=0&&now>=due(d)&&stock(d)>0&&eligible(p,d.tier)&&equipped(p)==d.tool&&owns(p,d.tool)&&durability(p,d.tool)>0&&
            (d.zone==null||story.permitted(p,d.zone));
    }
    public record Harvest(int quantity,int grade){}
    public Harvest harvest(UUID p,Deposit d,long now,int qtyRoll,int gradeRoll,int today)throws IOException{
        synchronized(s){
            if(!canHarvest(p,d,now)||now>Long.MAX_VALUE-180000||qtyRoll<0||qtyRoll>=100||gradeRoll<0||gradeRoll>=100||today<0)return null;
            int family=d.family.equals("scrap")?0:d.family.equals("component")?1:2;
            int qty=Math.min(stock(d),PaperDomainAccess.yieldTier(family,d.tier,e.rank(p),d.tool.tier,qtyRoll));
            int grade=PaperDomainAccess.recoveryGrade(e.rank(p),d.tool.tier,gradeRoll);
            Map<String,Integer> prev=new HashMap<>(),next=new HashMap<>();
            if(!e.extraExchange(p,Map.of(d.item(grade),qty),prev,next))return null;
            prev.put(d.tool.dur(),durability(p,d.tool));next.put(d.tool.dur(),durability(p,d.tool)-1);
            e.addPracticeTier(p,today,d.xp,d.tier,prev,next);
            e.addProfessionTier(p,today,2*d.xp,d.tier,prev,next);
            DistrictCampaign.proof(s,e,p,ResidentEconomy.Career.RECOVERY,prev,next);
            int stock=stock(d);long before=due(d);
            return s.transactTimed(p,prev,next,Map.of(d.pool(),stock),Map.of(d.pool(),stock-qty),"advanced."+d.name(),before,now+(family==1?180000:90000))?new Harvest(qty,grade):null;
        }
    }
    /** Only actual workshop/industrial exports and processing generate residue.
     * Every second unit goes to the S03 stock; no independent infinite timers. */
    static void residue(ResidentStore s,boolean electronic,int amount,Map<String,Integer> before,Map<String,Integer> after){
        if(amount<=0||s.global("advanced_version")!=1)return;
        Deposit low=electronic?Deposit.EL2:Deposit.CH2,high=electronic?Deposit.EL3:Deposit.CH3;
        String split=electronic?"advanced_split_el":"advanced_split_ch";
        int old=s.global(split),a=s.global(low.pool()),b=s.global(high.pool()),newSplit=old;
        for(int i=0;i<amount;i++){newSplit=1-newSplit;if(newSplit==0&&b<high.cap)b++;else if(a<low.cap)a++;}
        before.put(split,old);after.put(split,newSplit);
        before.put(low.pool(),s.global(low.pool()));after.put(low.pool(),a);
        before.put(high.pool(),s.global(high.pool()));after.put(high.pool(),b);
    }
}
