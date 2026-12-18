package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;
/** Bounded municipal cleanup. The source pays into escrow at publication,
 * never recreates paid units on cancellation, and cannot duplicate incident cargo. */
final class Sanitation {
    private static final UUID SYSTEM=new UUID(0,0);
    enum Kind {
        MARKET("Limpieza comercial",36,65,80,1,3,4,"market"),
        INCIDENT("Residuos tras intervención",33,65,102,3,4,6,"mara");
        final String label,issuer;final int x,y,z,rank,units,pay;
        Kind(String label,int x,int y,int z,int rank,int units,int pay,String issuer){this.label=label;this.x=x;this.y=y;this.z=z;this.rank=rank;this.units=units;this.pay=pay;this.issuer=issuer;}
        String key(String suffix){return "cleanup_"+name().toLowerCase(Locale.ROOT)+"_"+suffix;}
        int[] pos(){return new int[]{x,y,z};}
    }
    record Job(Kind kind,int source,int left,int claimed){}
    record Claim(Kind kind,int source,int deadline){}
    private final ResidentStore s;private final ResidentEconomy e;
    Sanitation(ResidentStore s,ResidentEconomy e){this.s=s;this.e=e;}
    Job job(Kind k){return new Job(k,s.global(k.key("source")),s.global(k.key("left")),s.global(k.key("claimed")));}
    Claim claim(UUID p){
        int k=s.get(p,"cleanup_kind");return k<1||k>Kind.values().length?null:new Claim(Kind.values()[k-1],s.get(p,"cleanup_source"),s.get(p,"cleanup_due"));
    }
    boolean publish(Kind k,int source)throws IOException{
        synchronized(s){
            Job j=job(k);int cash=e.treasury(),escrow=s.global(k.key("escrow"));
            if(source<=j.source||source<=0||j.left!=0||j.claimed!=0||escrow!=0||cash<k.units*k.pay)return false;
            return s.transact(SYSTEM,Map.of(),Map.of(),Map.of(k.key("source"),j.source,k.key("left"),0,k.key("claimed"),0,k.key("escrow"),0,"market_budget",cash),
                Map.of(k.key("source"),source,k.key("left"),k.units,k.key("escrow"),k.units*k.pay,"market_budget",cash-k.units*k.pay));
        }
    }
    void monitor(int tick,boolean marketStaff,boolean marketPhysical,boolean incidentPhysical)throws IOException{
        if(tick<0||tick>Integer.MAX_VALUE-24000)return;
        if(marketStaff&&marketPhysical)publish(Kind.MARKET,tick/24000+1);
        if(incidentPhysical)publish(Kind.INCIDENT,s.global("incident_cleanup_source"));
        for(UUID p:s.accountsWith("cleanup_kind")){Claim c=claim(p);if(c!=null&&(tick>=c.deadline||job(c.kind).left==0))release(p,c);}
    }
    boolean eligible(UUID p,Kind k){return e.intro(p)==ResidentEconomy.CLAIMED&&e.career(p)==ResidentEconomy.Career.RECOVERY&&e.rank(p)>=k.rank;}
    boolean accept(UUID p,Job expected,int tick)throws IOException{
        synchronized(s){
            if(expected==null||!expected.equals(job(expected.kind))||expected.left<=0||expected.claimed!=0||claim(p)!=null||s.get(p,"pump_freight_token")!=0||s.get(p,"fosa_dispatch_token")!=0||s.get(p,"utility_waste_token")!=0||s.get(p,"surplus_token")!=0||!eligible(p,expected.kind)||tick<0||tick>Integer.MAX_VALUE-24000)return false;
            Kind k=expected.kind;
            return s.transact(p,Map.of("cleanup_kind",0),Map.of("cleanup_kind",k.ordinal()+1,"cleanup_source",expected.source,"cleanup_due",tick+24000),
                Map.of(k.key("claimed"),0,k.key("source"),expected.source,k.key("left"),expected.left),Map.of(k.key("claimed"),1));
        }
    }
    boolean collect(UUID p,Kind k,int tick,int day)throws IOException{
        synchronized(s){
            Claim c=claim(p);Job j=job(k);int escrow=s.global(k.key("escrow")),balance=e.credits(p);
            if(c==null||c.kind!=k||c.source!=j.source||tick<0||tick>=c.deadline||j.claimed!=1||j.left<=0||!eligible(p,k)||escrow!=j.left*k.pay||balance>Integer.MAX_VALUE-k.pay||day<0)return false;
            Map<String,Integer> b=new HashMap<>(Map.of("cleanup_kind",k.ordinal()+1,"cleanup_source",c.source,"credits",balance)),a=new HashMap<>(Map.of("credits",balance+k.pay));
            // One recoverable piece of commercial waste per original source, not incident loot.
            if(k==Kind.MARKET&&j.left==2){int held=e.count(p,ResidentEconomy.Material.SCRAP,false);if(!e.fitsExtra(p,"scrap",1))return false;b.put("scrap",held);a.put("scrap",held+1);}
            e.addPracticeTier(p,day,2,k.rank,b,a);e.addProfessionTier(p,day,j.left==1?(k==Kind.MARKET?8:14):2,k.rank,b,a);
            boolean last=j.left==1;
            if(last){
                DistrictCampaign.proof(s,e,p,ResidentEconomy.Career.RECOVERY,b,a);
                a.put("cleanup_kind",0);a.put("cleanup_source",0);a.put("cleanup_due",0);
            }
            return s.transact(p,b,a,Map.of(k.key("left"),j.left,k.key("escrow"),escrow,k.key("claimed"),1),
                Map.of(k.key("left"),j.left-1,k.key("escrow"),escrow-k.pay,k.key("claimed"),last?0:1));
        }
    }
    boolean release(UUID p,Claim expected)throws IOException{
        synchronized(s){
            Claim c=claim(p);if(c==null||!c.equals(expected))return false;Job j=job(c.kind);
            if(j.claimed!=1||j.source!=c.source)return false;
            return s.transact(p,Map.of("cleanup_kind",c.kind.ordinal()+1,"cleanup_source",c.source),Map.of("cleanup_kind",0,"cleanup_source",0,"cleanup_due",0),
                Map.of(c.kind.key("claimed"),1),Map.of(c.kind.key("claimed"),0));
        }
    }
    static void incidentSource(ResidentStore s,int serial,Map<String,Integer> before,Map<String,Integer> after){
        if(serial>s.global("incident_cleanup_source")){before.put("incident_cleanup_source",s.global("incident_cleanup_source"));after.put("incident_cleanup_source",serial);}
    }
}
