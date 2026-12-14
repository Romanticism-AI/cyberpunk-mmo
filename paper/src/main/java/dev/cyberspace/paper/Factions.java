package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;
import dev.cyberspace.workshop.PaperDomainAccess;

/** Independent reputation, one allegiance, finite faction exchanges. All gains
 * accompany actual settled transactions, never chat or mere proximity. */
public final class Factions {
    public enum Side {
        MILITECH("Militech"),CHATARREROS("Chatarreros"),QUIMIOBARONES("Quimiobarones");
        public final String label;Side(String label){this.label=label;}
        String key(){return name().toLowerCase(Locale.ROOT);}
    }
    private final ResidentStore s;private final ResidentEconomy e;
    public Factions(ResidentStore s,ResidentEconomy e)throws IOException{
        this.s=s;this.e=e;
        if(s.global("faction_version")==0&&!s.transact(new UUID(0,0),Map.of(),Map.of(),Map.of("faction_version",0),Map.of("faction_version",1,"salvage_cash",60,"chemical_cash",240)))throw new IOException("Faction initialization");
        if(s.global("faction_version")!=1)throw new IOException("Faction schema");
    }
    static String scoreKey(Side side){return side.key()+"_affinity";}
    static int score(ResidentStore s,UUID p,Side side){int n=s.get(p,scoreKey(side));return n==0?0:n-101;}
    public int score(UUID p,Side side){return score(s,p,side);}
    public Side member(UUID p){int n=s.get(p,"faction_member");return n==0?null:Side.values()[n-1];}
    public String standing(UUID p,Side side){int n=score(p,side);return n<=-12?"Hostil":member(p)==side&&n>=30?"Miembro":n>=30?"Aliado":n>=12?"Conocido":"Neutral";}
    static void award(ResidentStore s,UUID p,Side side,int points,int day,Map<String,Integer> before,Map<String,Integer> after){
        if(day<0||points<=0||points>12)throw new IllegalArgumentException();
        String sk=scoreKey(side),dk=side.key()+"_gain_day",ek=side.key()+"_earned";
        int marker=s.get(p,dk),earned=s.get(p,ek),score=score(s,p,side);
        if(marker>day+1)return;
        int prior=marker==day+1?earned:0,gain=Math.min(points,Math.min(12-prior,100-score));
        if(gain<=0)return;
        before.put(sk,s.get(p,sk));before.put(dk,marker);before.put(ek,earned);
        after.put(sk,score+gain+101);after.put(dk,day+1);after.put(ek,prior+gain);
    }
    public boolean canJoin(UUID p,Side side,int tick){
        int last=s.get(p,"militech_last");
        return tick>=0&&side!=null&&e.intro(p)==ResidentEconomy.CLAIMED&&PaperDomainAccess.level(e.xp(p))>=8&&member(p)==null&&s.get(p,"intervention_side")==0&&score(p,side)>=60&&
            tick/24000>=s.get(p,"faction_rejoin")&&(side!=Side.MILITECH||last==0||(long)tick-(last-1L)>=1200);
    }
    public boolean join(UUID p,Side side,int tick)throws IOException{
        synchronized(s){return canJoin(p,side,tick)&&s.transact(p,Map.of("faction_member",0),Map.of("faction_member",side.ordinal()+1),Map.of(),Map.of());}
    }
    public boolean leave(UUID p,Side side,int tick)throws IOException{
        synchronized(s){return tick>=0&&side!=null&&member(p)==side&&s.get(p,"intervention_side")==0&&s.transact(p,Map.of("faction_member",side.ordinal()+1),Map.of("faction_member",0,"faction_rejoin",tick/24000+2),Map.of(),Map.of());}
    }
    public static final int MEDIATION_FEE=12;
    public record Mediation(UUID player,Side side,int score,int day,int credits,int scrap,int electronics,int cash){}
    private String mediationCash(Side side){return side==Side.MILITECH?"workshop_budget":cash(side);}
    public Mediation mediationQuote(UUID p,Side side,int day){
        synchronized(s){
            if(side==null||day<0||day==Integer.MAX_VALUE||e.intro(p)!=ResidentEconomy.CLAIMED||score(p,side)>-12||
                s.get(p,"mediation_"+side.key())>day||s.get(p,"intervention_side")!=0||s.get(p,"priority_kind")!=0)return null;
            Side affiliation=member(p);
            if(affiliation!=null&&affiliation!=side)return null;
            int balance=e.credits(p),ch=s.get(p,"scrap"),el=s.get(p,"component"),cash=s.global(mediationCash(side));
            int headroom=side==Side.QUIMIOBARONES?3*s.global("chemical_reserved"):0;
            if(balance<MEDIATION_FEE||ch<2||el<1||cash>Integer.MAX_VALUE-MEDIATION_FEE-headroom-TerritorialContracts.cashHeadroom(s,side))return null;
            Map<String,Integer> prev=new HashMap<>(),next=new HashMap<>();
            award(s,p,side,6,day,prev,next);
            if(!next.containsKey(scoreKey(side)))return null;
            return new Mediation(p,side,score(p,side),day,balance,ch,el,cash);
        }
    }
    /** Restitution consumes actual repair inputs and the fee; no job credit, XP,
     * combat blueprint or automatic reset of historical infractions. */
    public boolean mediate(UUID p,Mediation expected,int day)throws IOException{
        synchronized(s){
            if(expected==null||!expected.equals(mediationQuote(p,expected.side,day)))return false;
            String marker="mediation_"+expected.side.key(),cash=mediationCash(expected.side);
            Map<String,Integer> before=new HashMap<>(Map.of(marker,s.get(p,marker),"credits",expected.credits,"scrap",expected.scrap,"component",expected.electronics)),
                after=new HashMap<>(Map.of(marker,day+1,"credits",expected.credits-MEDIATION_FEE,"scrap",expected.scrap-2,"component",expected.electronics-1));
            award(s,p,expected.side,6,day,before,after);
            return s.transact(p,before,after,Map.of(cash,expected.cash),Map.of(cash,expected.cash+MEDIATION_FEE));
        }
    }
    public enum Deal {
        SCRAP(Side.CHATARREROS,"Vender chatarra original","scrap","salvage_raw",1,7,false),
        SCRAP_LOT(Side.CHATARREROS,"Vender lote original","scrap","salvage_raw",3,21,false),
        ELECTRONICS(Side.CHATARREROS,"Comprar electrónica","component_retail","salvage_el",1,24,true),
        CASING(Side.QUIMIOBARONES,"Entregar carcasa","scrap","chemical_casings",2,14,false),
        BOARD(Side.QUIMIOBARONES,"Entregar controlador","component","chemical_boards",1,18,false),
        EFFORT(Side.QUIMIOBARONES,"Comprar celda de esfuerzo","effort_cell","chemical_cells",1,12,true);
        public final Side side;public final String label,held,stock;public final int quantity,pay;public final boolean buy;
        Deal(Side side,String label,String held,String stock,int qty,int pay,boolean buy){this.side=side;this.label=label;this.held=held;this.stock=stock;quantity=qty;this.pay=pay;this.buy=buy;}
    }
    private String cash(Side side){return side==Side.CHATARREROS?"salvage_cash":"chemical_cash";}
    public int funds(Side side){return s.global(cash(side));}
    public int stock(Deal d){return s.global(d.stock);}
    private boolean hours(Side side,int tick){int t=tick%24000;return side==Side.CHATARREROS?t>=12000&&t<18000:t>=6000&&t<12000;}
    public record Quote(UUID player,Deal deal,int held,int stock,int cash,int credits,int day){}
    public Quote quote(UUID p,Deal d,int tick){
        synchronized(s){
            if(tick<0||d==null||!hours(d.side,tick)||e.intro(p)==ResidentEconomy.NEW||score(p,d.side)<=-12)return null;
            int held=s.get(p,d.held),stock=stock(d),cash=funds(d.side),balance=e.credits(p);
            if(d.buy){
                if(stock<d.quantity||balance<d.pay||cash>Integer.MAX_VALUE-d.pay-(d.side==Side.QUIMIOBARONES?3*s.global("chemical_reserved"):0)-TerritorialContracts.cashHeadroom(s,d.side)||held>Integer.MAX_VALUE-d.quantity||e.used(p)-e.slots(held)+e.slots(held+d.quantity)>e.capacity(p))return null;
            }else if(held<d.quantity||cash<d.pay||balance>Integer.MAX_VALUE-d.pay||stock+(d.side==Side.CHATARREROS?d.quantity:1)>(d.side==Side.CHATARREROS?12:4))return null;
            return new Quote(p,d,held,stock,cash,balance,tick/24000);
        }
    }
    public boolean settle(UUID p,Quote q,int tick,int today)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(quote(p,q.deal,tick)))return false;
            Deal d=q.deal;int sign=d.buy?1:-1;
            Map<String,Integer> before=new HashMap<>(Map.of(d.held,q.held,"credits",q.credits)),after=new HashMap<>(Map.of(d.held,q.held+sign*d.quantity,"credits",q.credits-sign*d.pay));
            if(!d.buy){
                int gain=d.side==Side.CHATARREROS?d.quantity*2:2;
                if(d.side==Side.QUIMIOBARONES&&e.career(p)==ResidentEconomy.Career.CHEMIST){
                    int bit=d==Deal.BOARD?1:2,t=s.get(p,"chemical_favors");
                    if((t&bit)==0){before.put("chemical_favors",t);after.put("chemical_favors",t|bit);gain=6;e.addPractice(p,today,15,before,after);}
                }
                if(d.side==Side.QUIMIOBARONES&&new ProfessionalSpecialization(s,e).has(p,ProfessionalSpecialization.Node.CHEMIST_SUPPLY))e.addProfession(p,today,8,before,after);
                award(s,p,d.side,gain,q.day,before,after);
            }
            return s.transact(p,before,after,Map.of(d.stock,q.stock,cash(d.side),q.cash),Map.of(d.stock,q.stock-sign*(d.side==Side.CHATARREROS?d.quantity:1),cash(d.side),q.cash+sign*d.pay));
        }
    }
    /** Bounded external buyer for actual recovered electronics, retaining one for residents. */
    public boolean exportSalvage(int day)throws IOException{
        synchronized(s){
            int marker=s.global("salvage_export_day"),el=s.global("salvage_el"),cash=funds(Side.CHATARREROS);
            if(day<0||marker>day)return false;
            int n=Math.min(Math.min(2,Math.max(0,el-1)),Math.max(0,Integer.MAX_VALUE-cash-TerritorialContracts.cashHeadroom(s,Side.CHATARREROS))/24);
            return s.transact(new UUID(0,0),Map.of(),Map.of(),Map.of("salvage_export_day",marker,"salvage_el",el,"salvage_cash",cash),Map.of("salvage_export_day",day+1,"salvage_el",el-n,"salvage_cash",cash+24*n));
        }
    }
    public boolean processSalvage(int tick)throws IOException{
        synchronized(s){
            if(tick<0||!hours(Side.CHATARREROS,tick))return false;
            int raw=s.global("salvage_raw"),el=s.global("salvage_el"),day=tick/24000+1,marker=s.global("salvage_day"),count=marker==day?s.global("salvage_processed"):0,due=s.global("salvage_due");
            if(tick<due||tick>Integer.MAX_VALUE-100||marker>day||raw<3||el+TerritorialContracts.goodsReserved(s,Side.CHATARREROS)>=4||count>=2)return false;
            Map<String,Integer> wb=new HashMap<>(Map.of("salvage_raw",raw,"salvage_el",el,"salvage_day",marker,"salvage_processed",s.global("salvage_processed"),"salvage_due",due)),
                wa=new HashMap<>(Map.of("salvage_raw",raw-3,"salvage_el",el+1,"salvage_day",day,"salvage_processed",count+1,"salvage_due",tick+100));
            AdvancedRecovery.residue(s,false,1,wb,wa);
            return s.transact(new UUID(0,0),Map.of(),Map.of(),wb,wa);
        }
    }
}
