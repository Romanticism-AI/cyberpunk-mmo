package dev.cyberspace.paper;

import dev.cyberspace.core.CombatRules;
import dev.cyberspace.workshop.PaperDomainAccess;
import java.io.IOException;
import java.util.*;

/** One shared, finite faction incident. All claims, health, wages and outcomes
 * persist in the same ledger; a recreated actor never grants a fresh victory. */
public final class TerritorialContracts {
    private static final UUID SYSTEM=new UUID(0,0);
    public static final int PAY=18, HP2=48, WARNING=100;
    public enum Sponsor {
        SALVAGE(Factions.Side.CHATARREROS,"salvage_cash","salvage_el",69,65,96,1),
        CHEMICAL(Factions.Side.QUIMIOBARONES,"chemical_cash","chemical_cells",27,65,96,2);
        public final Factions.Side side;public final String cash,stock;public final int x,y,z,goods;
        Sponsor(Factions.Side side,String cash,String stock,int x,int y,int z,int goods){this.side=side;this.cash=cash;this.stock=stock;this.x=x;this.y=y;this.z=z;this.goods=goods;}
        public String cargo(){return this==SALVAGE?"1 electrónica recuperada":"2 celdas de esfuerzo";}
        public Sponsor rival(){return this==SALVAGE?CHEMICAL:SALVAGE;}
        public boolean arena(double x,double y,double z){return x>=this.x-8&&x<this.x+9&&y>=65&&y<69&&z>=92&&z<102;}
    }
    public record Incident(Sponsor sponsor,int serial,int ends,int health,int reserved){}
    public record Contract(int serial,Sponsor sponsor,int deadline,int warning){}
    private final ResidentStore s;private final ResidentEconomy e;private final Factions factions;private final DistrictCampaign story;
    public TerritorialContracts(ResidentStore s,ResidentEconomy e,Factions factions,DistrictCampaign story){this.s=s;this.e=e;this.factions=factions;this.story=story;}
    public Incident incident(){
        int n=s.global("incident_side");return n<1||n>Sponsor.values().length?null:new Incident(Sponsor.values()[n-1],s.global("incident_serial"),s.global("incident_ends"),s.global("incident_hp"),s.global("incident_reserved"));
    }
    public Contract contract(UUID p){
        int n=s.get(p,"intervention_side");
        return n<1||n>Sponsor.values().length?null:new Contract(s.get(p,"intervention_serial"),Sponsor.values()[n-1],s.get(p,"intervention_deadline"),s.get(p,"intervention_warning"));
    }
    private boolean live(Incident i,int tick){return i!=null&&tick>=0&&tick<i.ends&&i.health>0;}
    public boolean active(UUID p,int tick){
        Incident i=incident();Contract c=contract(p);
        return live(i,tick)&&c!=null&&i.reserved==1&&i.serial==c.serial&&i.sponsor==c.sponsor&&tick<c.deadline;
    }
    public boolean mayFight(UUID p,int tick){return active(p,tick)&&tick>=contract(p).warning;}
    public int wins(UUID p){return s.get(p,"intervention_wins");}
    public int mastery(UUID p,CombatRules.Family family){return s.get(p,"mastery_"+family.name());}
    public int combatStanding(UUID p,Sponsor sponsor){int n=s.get(p,"intervention_rep_"+sponsor.name());return n==0?0:n-101;}
        public static final int SALE=24;
    static int goodsReserved(ResidentStore s,Factions.Side side){
        int n=s.global("incident_side");return n>=1&&n<=Sponsor.values().length&&Sponsor.values()[n-1].side==side&&s.global("incident_reserved")==1?s.global("incident_goods"):0;
    }
    static int cashHeadroom(ResidentStore s,Factions.Side side){
        int n=s.global("incident_side");int reserved=n>=1&&n<=Sponsor.values().length&&Sponsor.values()[n-1].side==side&&s.global("incident_reserved")==1?SALE:0;
        return reserved+(side==Factions.Side.QUIMIOBARONES?s.global("bw_escrow"):0);
    }
    private boolean funded(Sponsor a){return s.global(a.cash)>=PAY&&s.global(a.cash)<=Integer.MAX_VALUE-(SALE-PAY)-(a==Sponsor.CHEMICAL?3*s.global("chemical_reserved")+s.global("bw_escrow"):0)&&s.global(a.stock)>=a.goods+1;}
    public boolean publish(int tick)throws IOException{
        synchronized(s){
            if(tick<0||tick>Integer.MAX_VALUE-CombatRules.CONTRACT_TICKS-CombatRules.REST_TICKS||story.stage()!=DistrictCampaign.Stage.OPEN||
                incident()!=null||s.global("incident_day")>tick/24000||tick%24000<12000||tick%24000>=16000)return false;
            int day=tick/24000,serial=s.global("incident_serial");
            Sponsor a=Sponsor.values()[day%2];if(!funded(a))a=a.rival();
            if(!funded(a)||serial==Integer.MAX_VALUE)return false;
            return s.transact(SYSTEM,Map.of(),Map.of(),Map.of("incident_side",0,"incident_serial",serial,"incident_day",s.global("incident_day")),
                Map.of("incident_side",a.ordinal()+1,"incident_serial",serial+1,"incident_day",day+1,"incident_ends",tick+CombatRules.CONTRACT_TICKS,"incident_hp",HP2,"incident_reserved",0,"incident_goods",0));
        }
    }
    /** Resolve a late unclaimed dispute only after the actor adapter witnesses
     * both patrols continuously present. A lost shipment is not duplicated as loot.
     * Successful shipment pays the existing export price minus local escort costs. */
    int injuredUntil(ResidentRoutine.Role role){return FactionPatrols.patrol(role)?s.global("patrol_injury_"+role.name()):0;}
    boolean autonomous(int serial,int tick,boolean lost,int injuredMask)throws IOException{
        synchronized(s){
            Incident i=incident();
            if(injuredMask<0||injuredMask>63||tick>Integer.MAX_VALUE-PatrolSkirmish.REST||!FactionPatrols.mobilized(i,tick)||tick<i.ends-6000+FactionPatrols.STANDOFF+FactionPatrols.ENGAGEMENT||i.serial!=serial||s.global("incident_goods")!=0||!funded(i.sponsor))return false;
            Sponsor a=i.sponsor;int cash=s.global(a.cash),stock=s.global(a.stock);
            int next=cash+(lost?0:SALE-PAY);
            Map<String,Integer> before=new HashMap<>(Map.of("incident_serial",serial,"incident_side",a.ordinal()+1,"incident_reserved",0,"incident_goods",0,a.cash,cash,a.stock,stock));
            Map<String,Integer> after=new HashMap<>(Map.of("incident_side",0,"incident_hp",0,"incident_ends",0,"incident_goods",0,a.cash,next,a.stock,stock-a.goods,"incident_last_auto",serial,"incident_auto_lost",lost?1:0));
            for(int index=0;index<6;index++)if((injuredMask&(1<<index))!=0){var role=FactionPatrols.role(i,index);String key="patrol_injury_"+role.name();before.put(key,injuredUntil(role));after.put(key,Math.max(injuredUntil(role),tick+PatrolSkirmish.REST));}
            Sanitation.incidentSource(s,serial,before,after);
            return s.transact(SYSTEM,Map.of(),Map.of(),before,after);
        }
    }
    public Incident quote(UUID p,int tick,int day){
        synchronized(s){
            Incident i=incident();Factions.Side member=factions.member(p);
            if(!live(i,tick)||i.reserved!=0||contract(p)!=null||day<0||day==Integer.MAX_VALUE||s.get(p,"priority_used_day")>day||
                s.get(p,"priority_kind")!=0||s.get(p,"intervention_rest")>tick||e.intro(p)!=ResidentEconomy.CLAIMED||
                PaperDomainAccess.level(e.xp(p))<6||factions.score(p,i.sponsor.side)<12||
                member!=null&&member!=i.sponsor.side||!funded(i.sponsor)||tick>i.ends-WARNING-200)return null;
            return i;
        }
    }
    public boolean accept(UUID p,Incident expected,int tick,int day)throws IOException{
        synchronized(s){
            if(expected==null||!expected.equals(quote(p,tick,day)))return false;
            int cash=s.global(expected.sponsor.cash),stock=s.global(expected.sponsor.stock);
            return s.transact(p,Map.of("intervention_side",0),Map.of("intervention_side",expected.sponsor.ordinal()+1,"intervention_serial",expected.serial,
                "intervention_deadline",expected.ends,"intervention_warning",tick+WARNING),Map.of("incident_reserved",0,"incident_goods",0,expected.sponsor.cash,cash,expected.sponsor.stock,stock),
                Map.of("incident_reserved",1,"incident_goods",expected.sponsor.goods,expected.sponsor.cash,cash-PAY,expected.sponsor.stock,stock-expected.sponsor.goods));
        }
    }
    private Map<String,Integer> clear(Contract c,int tick){
        return new HashMap<>(Map.of("intervention_side",0,"intervention_serial",0,"intervention_deadline",0,"intervention_warning",0,"intervention_rest",tick+CombatRules.REST_TICKS));
    }
    public boolean cancel(UUID p,Contract expected,int tick,boolean loss)throws IOException{
        synchronized(s){
            Contract c=contract(p);Incident i=incident();
            if(c==null||!c.equals(expected)||i==null||i.reserved!=1||i.serial!=c.serial||i.sponsor!=c.sponsor||tick<0||tick>Integer.MAX_VALUE-CombatRules.REST_TICKS)return false;
            int cash=s.global(c.sponsor.cash),goods=s.global("incident_goods"),stock=s.global(c.sponsor.stock);
            if(cash>Integer.MAX_VALUE-PAY||stock+goods>(c.sponsor==Sponsor.SALVAGE?4:6))throw new IOException("Intervention escrow headroom");
            Map<String,Integer> before=new HashMap<>(Map.of("intervention_side",c.sponsor.ordinal()+1,"intervention_serial",c.serial)),after=clear(c,tick);
            if(loss){int n=s.get(p,"intervention_losses");before.put("intervention_losses",n);after.put("intervention_losses",Math.min(10000,n+1));}
            return s.transact(p,before,after,Map.of("incident_reserved",1,"incident_serial",i.serial,"incident_goods",goods,c.sponsor.cash,cash,c.sponsor.stock,stock),
                Map.of("incident_reserved",0,"incident_side",0,"incident_hp",0,"incident_ends",0,"incident_goods",0,c.sponsor.cash,cash+PAY,c.sponsor.stock,stock+goods));
        }
    }
    public void monitor(int tick)throws IOException{
        synchronized(s){
            Incident i=incident();
            if(i==null){publish(tick);return;}
            if(tick<i.ends)return;
            if(i.reserved==1){
                for(UUID p:s.accountsWith("intervention_side")){Contract c=contract(p);if(c!=null&&c.serial==i.serial&&c.sponsor==i.sponsor){cancel(p,c,tick,false);return;}}
                throw new IOException("Missing intervention owner");
            }
            s.transact(SYSTEM,Map.of(),Map.of(),Map.of("incident_serial",i.serial,"incident_reserved",0),Map.of("incident_side",0,"incident_hp",0,"incident_ends",0));
        }
    }
    public record Strike(int health,boolean won){}
    public Strike strike(UUID p,int serial,int damage2,CombatRules.Family family,int tick,int day)throws IOException{
        synchronized(s){
            Incident i=incident();Contract c=contract(p);
            if(!mayFight(p,tick)||i.serial!=serial||damage2<=0||damage2>100||family==null||day<0||day==Integer.MAX_VALUE||s.get(p,"priority_used_day")>day)return null;
            int hp=Math.max(0,i.health-damage2);
            if(hp>0)return s.transact(p,Map.of("intervention_serial",serial),Map.of(),Map.of("incident_hp",i.health,"incident_serial",serial),Map.of("incident_hp",hp))?new Strike(hp,false):null;
            int balance=e.credits(p),xp=e.xp(p);
            int goods=s.global("incident_goods"),cash=s.global(i.sponsor.cash),sale=goods==i.sponsor.goods?SALE:0;
            if(balance>Integer.MAX_VALUE-PAY||cash>Integer.MAX_VALUE-sale)return null;
            Map<String,Integer> before=new HashMap<>(Map.of("intervention_side",c.sponsor.ordinal()+1,"intervention_serial",serial,"credits",balance,"xp",xp,"priority_used_day",s.get(p,"priority_used_day"),"mara_merits",s.get(p,"mara_merits"),"intervention_wins",wins(p))),after=clear(c,tick);
            after.putAll(Map.of("credits",balance+PAY,"xp",PaperDomainAccess.jobXp(xp,130,2),"priority_used_day",day+1,"mara_merits",Math.min(10000,s.get(p,"mara_merits")+1),"intervention_wins",Math.min(10000,wins(p)+1)));
            String mastery="mastery_"+family.name();before.put(mastery,mastery(p,family));after.put(mastery,Math.min(100,mastery(p,family)+1));
            for(Sponsor a:Sponsor.values()){
                String key="intervention_rep_"+a.name();before.put(key,s.get(p,key));after.put(key,101+Math.clamp(combatStanding(p,a)+(a==i.sponsor?2:-3),-100,100));
            }
            Factions.award(s,p,i.sponsor.side,6,tick/24000,before,after);
            String rival=Factions.scoreKey(i.sponsor.rival().side);before.put(rival,s.get(p,rival));after.put(rival,101+Math.max(-100,factions.score(p,i.sponsor.rival().side)-3));
            e.recordJob(p,before,after);
            Map<String,Integer> wb=new HashMap<>(Map.of("incident_serial",serial,"incident_hp",i.health,"incident_reserved",1,"incident_goods",goods,i.sponsor.cash,cash));
            Map<String,Integer> wa=new HashMap<>(Map.of("incident_side",0,"incident_hp",0,"incident_reserved",0,"incident_ends",0,"incident_goods",0,i.sponsor.cash,cash+sale));
            Sanitation.incidentSource(s,serial,wb,wa);
            return s.transact(p,before,after,wb,wa)?new Strike(0,true):null;
        }
    }
}
