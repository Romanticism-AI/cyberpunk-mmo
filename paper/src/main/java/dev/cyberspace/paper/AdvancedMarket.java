package dev.cyberspace.paper;

import dev.cyberspace.workshop.PaperDomainAccess;
import java.io.IOException;
import java.util.*;
import static dev.cyberspace.paper.AdvancedRecovery.Deposit;

/** Nela's finite graded market. Retained provenance prevents rep/XP laundering. */
public final class AdvancedMarket {
    private static final UUID SYSTEM=new UUID(0,0);
    private final ResidentStore s;private final ResidentEconomy e;
    public AdvancedMarket(ResidentStore s,ResidentEconomy e){this.s=s;this.e=e;}
    public enum Action { SELL, BUY, RESELL }
    public static String retail(Deposit d,int grade){return d.item(grade)+"_retail";}
    public static List<String> retailKeys(){
        List<String> keys=new ArrayList<>();
        for(var d:Deposit.values())for(int grade=1;grade<=3;grade++)keys.add(retail(d,grade));
        return List.copyOf(keys);
    }
    public static int bid(Deposit d,int grade){
        if(grade<1||grade>3)throw new IllegalArgumentException("grade");
        return PaperDomainAccess.resourceBid(d.family.equals("scrap")?0:d.family.equals("component")?1:2,d.tier,grade);
    }
    public static int ask(Deposit d,int grade){int bid=bid(d,grade);return bid+(bid+3)/4;}
    public static int capacity(Deposit d){return d.tier==2?8:4;}
    private String key(Deposit d,int grade){return "advanced_market_"+d.item(grade);}
    public int stock(Deposit d,int grade){return s.global(key(d,grade));}
    public int total(Deposit d){int n=0;for(int g=1;g<=3;g++)n+=stock(d,g);return n;}
    public record Quote(UUID player,Deposit deposit,int grade,Action action,int unitPrice,int held,int stock,int total,int cash,int balance){}
    public Quote quote(UUID p,Deposit d,int grade,Action action){
        synchronized(s){
            if(d==null||grade<1||grade>3||action==null||e.intro(p)!=ResidentEconomy.CLAIMED)return null;
            boolean buy=action==Action.BUY;String heldKey=action==Action.SELL?d.item(grade):retail(d,grade);
            int held=s.get(p,heldKey),stock=stock(d,grade),total=total(d),cash=e.treasury(),balance=e.credits(p);
            int price=buy?ask(d,grade):bid(d,grade);
            if(buy?stock<1||balance<price||cash>Integer.MAX_VALUE-price-(e.rookCargo()?32:0)||!e.fitsExtra(p,heldKey,1):
                held<1||total>=capacity(d)||cash<price||balance>Integer.MAX_VALUE-price)return null;
            return new Quote(p,d,grade,action,price,held,stock,total,cash,balance);
        }
    }
    public boolean settle(UUID p,Quote q,int day)throws IOException{
        synchronized(s){
            if(q==null||day<0||!q.equals(quote(p,q.deposit,q.grade,q.action)))return false;
            boolean buy=q.action==Action.BUY;
            String key=q.action==Action.SELL?q.deposit.item(q.grade):retail(q.deposit,q.grade);
            int sign=buy?1:-1;
            Map<String,Integer> prev=new HashMap<>(Map.of(key,q.held,"credits",q.balance)),next=new HashMap<>(Map.of(key,q.held+sign,"credits",q.balance-sign*q.unitPrice));
            if(q.action==Action.SELL&&e.career(p)==ResidentEconomy.Career.TRADER){
                e.addProfessionTier(p,day,18+new ProfessionalSpecialization(s,e).traderXp(p,1),q.deposit.tier,prev,next);
                DistrictCampaign.proof(s,e,p,ResidentEconomy.Career.TRADER,prev,next);
            }
            return s.transact(p,prev,next,Map.of(key(q.deposit,q.grade),q.stock,"market_budget",q.cash),
                Map.of(key(q.deposit,q.grade),q.stock-sign,"market_budget",q.cash+sign*q.unitPrice));
        }
    }
    /** Real external demand: at most two actual units, one per family, 180 credits/day.
     * Never exports the last unit of a family; keeps some local access to scarce grades. */
    public boolean export(int day)throws IOException{
        synchronized(s){
            int marker=s.global("advanced_export_day"),cash=e.treasury();
            if(day<0||marker>day)return false;
            Map<String,Integer> before=new HashMap<>(Map.of("advanced_export_day",marker,"market_budget",cash)),after=new HashMap<>(Map.of("advanced_export_day",day+1));
            boolean commercial=DistrictCampaign.commercialPolicy(s);
            int room=Math.min(commercial?240:180,Math.max(0,Integer.MAX_VALUE-cash-(e.rookCargo()?32:0))),count=0,value=0;
            // Rotate families deterministically to avoid perpetual starvation of the last row.
            Deposit[] deposits=Deposit.values();
            for(int i=0;i<deposits.length&&count<(commercial?3:2);i++){
                Deposit d=deposits[(day%deposits.length+i)%deposits.length];
                if(total(d)<2)continue;
                for(int g=1;g<=3;g++){
                    int stock=stock(d,g),bid=bid(d,g),price=bid+(bid+9)/10;
                    if(stock==0||price>room-value)continue;
                    before.put(key(d,g),stock);after.put(key(d,g),stock-1);value+=price;count++;break;
                }
            }
            after.put("market_budget",cash+value);
            return s.transact(SYSTEM,Map.of(),Map.of(),before,after);
        }
    }
}
