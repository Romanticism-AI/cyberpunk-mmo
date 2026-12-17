package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;
import dev.cyberspace.workshop.PaperDomainAccess;
/** One district-wide Blackwater containment operation. Actual mutant deaths
 * are recorded in the same durable transaction as wildlife health/corpses. */
final class ContainmentOperation {
    static final int[] START={88,50,116}, CONTROL={120,50,118};
    static final int WAGE=18, DURATION=48000, SUPPRESSION=6000;
    private static final UUID SYSTEM=new UUID(0,0);
    record State(int serial,int due,int mask,int startedDay,int completed,int suppressedUntil,int suppressedMask){}
    private final ResidentStore s;private final ResidentEconomy e;private final DistrictCampaign story;
    ContainmentOperation(ResidentStore s,ResidentEconomy e,DistrictCampaign story){this.s=s;this.e=e;this.story=story;}
    State state(){return new State(s.global("containment_serial"),s.global("containment_due"),s.global("containment_mask"),s.global("containment_day"),s.global("containment_completed"),s.global("containment_suppress_until"),s.global("containment_suppress_mask"));}
    static int west(int mask){return Integer.bitCount(mask&15);}
    static int east(int mask){return Integer.bitCount(mask&240);}
    int contributors(State q){int n=0;for(UUID p:s.accountsWith("containment_proof"))if(s.get(p,"containment_proof")==q.serial)n++;return n;}
    boolean permitted(UUID p){return e.intro(p)==ResidentEconomy.CLAIMED&&story.permitted(p,DistrictCampaign.Zone.DEEP);}
    String status(int tick){
        var q=state();if(q.due>tick)return "Colonia "+west(q.mask)+"/2 · galerías "+east(q.mask)+"/2 · participantes "+contributors(q)+"/2 · "+BlackwaterBoss.status(s,q.serial,tick);
        return q.suppressedUntil>tick?"Contención activa · regeneración limitada":q.startedDay>tick/24000?"Turno ya utilizado":"Disponible · operación de equipo";
    }
    boolean start(UUID p,State expected,int tick)throws IOException{
        synchronized(s){
            State q=state();if(expected==null||!expected.equals(q)||!permitted(p)||tick<0||tick>Integer.MAX_VALUE-DURATION||q.due!=0||q.startedDay>tick/24000||q.serial==Integer.MAX_VALUE||q.suppressedUntil>tick||s.global("chemical_cash")<BlackwaterRewards.TOTAL||s.global("bw_escrow")!=0)return false;
            int cash=s.global("chemical_cash");
            Map<String,Integer> before=new HashMap<>(Map.of("containment_serial",q.serial,"containment_due",0,"containment_day",q.startedDay,"containment_mask",q.mask,"bw_escrow",0,"chemical_cash",cash));
            Map<String,Integer> after=new HashMap<>(Map.of("containment_serial",q.serial+1,"containment_due",tick+DURATION,"containment_day",tick/24000+1,"containment_mask",0,"bw_boss_hp",0,"bw_boss_active",0,"bw_boss_unlock",0,"bw_valve_side",0,"bw_valve_due",0));
            after.put("bw_escrow",BlackwaterRewards.TOTAL);after.put("chemical_cash",cash-BlackwaterRewards.TOTAL);
            return s.transact(p,Map.of(),Map.of(),before,after);
        }
    }
    /** Called only inside the real lethal wildlife strike. No standalone proof command.
     * A slot must die in its own habitat; respawn or repeated strike cannot advance it. */
    static void credit(ResidentStore s,UUID p,int slot,int cell,int tick,Map<String,Integer>b,Map<String,Integer>a,Map<String,Integer>wb,Map<String,Integer>wa){
        int due=s.global("containment_due"),serial=s.global("containment_serial"),mask=s.global("containment_mask"),x=70+(cell-1)/256;
        if(due<=tick||serial<=0||slot<0||slot>=8||(mask&(1<<slot))!=0||slot<4&&x>=92||slot>=4&&x<92||slot<4&&west(mask)>=2||slot>=4&&east(mask)>=2)return;
        wb.put("containment_mask",mask);wa.put("containment_mask",mask|1<<slot);
        int old=s.get(p,"containment_proof");
        if(old!=serial){
            b.put("containment_proof",old);a.put("containment_proof",serial);
            int merit=s.get(p,"mara_merits");b.put("mara_merits",merit);a.put("mara_merits",Math.min(10000,merit+1));
            Factions.award(s,p,Factions.Side.QUIMIOBARONES,2,tick/24000,b,a);
        }
    }
    boolean finish(UUID p,State expected,int tick,int today)throws IOException{
        synchronized(s){
            State q=state();int cash=s.global("chemical_cash"),balance=e.credits(p);
            if(expected==null||!expected.equals(q)||!permitted(p)||tick<0||tick>Integer.MAX_VALUE-SUPPRESSION||tick>=q.due||west(q.mask)<2||east(q.mask)<2||contributors(q)<2||!BlackwaterBoss.defeated(s,q.serial)||today<0||e.career(p)!=ResidentEconomy.Career.CHEMIST||e.rank(p)<3||s.get(p,"chemistry_training")!=3||!e.ordinaryAvailable(p,today)||s.global("bw_escrow")!=BlackwaterRewards.TOTAL||balance>Integer.MAX_VALUE-WAGE)return false;
            Map<String,Integer>b=new HashMap<>(),a=new HashMap<>();
            if(!e.extraExchange(p,Map.of("serum_t2",-1,"bottle",1),b,a))return false;
            int old=s.get(p,"quota_day"),used=s.get(p,"ordinary");
            b.putAll(Map.of("credits",balance,"quota_day",old,"ordinary",used,"xp",e.xp(p)));
            a.putAll(Map.of("credits",balance+WAGE,"quota_day",Math.max(today,old),"ordinary",(today>old?0:used)+1,"xp",PaperDomainAccess.jobXp(e.xp(p),80,3)));
            e.recordJob(p,b,a);e.addProfessionTier(p,today,72,3,b,a);Factions.award(s,p,Factions.Side.QUIMIOBARONES,6,tick/24000,b,a);
            Map<UUID,Map<String,Integer>> before=new HashMap<>(),after=new HashMap<>();
            before.put(p,b);after.put(p,a);FieldGuide.credit(s,p,FieldGuide.Entry.CORE,b,a);
            Map<UUID,Integer> points=BlackwaterRewards.points(s,q.serial),shares=BlackwaterRewards.shares(points);
            int refunded=BlackwaterRewards.POOL;
            for(var entry:shares.entrySet()){
                UUID member=entry.getKey();int credits=e.credits(member),base=member.equals(p)?balance+WAGE:credits;
                int pay=Math.min(entry.getValue(),Integer.MAX_VALUE-base);
                Map<String,Integer> mb=before.computeIfAbsent(member,k->new HashMap<>()),ma=after.computeIfAbsent(member,k->new HashMap<>());
                mb.put("credits",credits);ma.put("credits",base+pay);
                mb.put("bw_last_paid",s.get(member,"bw_last_paid"));ma.put("bw_last_paid",q.serial);
                mb.put("bw_last_reward",s.get(member,"bw_last_reward"));ma.put("bw_last_reward",pay);
                BlackwaterRewards.mastery(s,member,q.serial,today,mb,ma);
                if(!member.equals(p))e.addPracticeTier(member,today,Math.min(100,20+points.get(member)/2),3,mb,ma);
                if(!member.equals(p))FieldGuide.credit(s,member,FieldGuide.Entry.CORE,mb,ma);
                refunded-=pay;
            }
            if(cash>Integer.MAX_VALUE-refunded)throw new IOException("Containment escrow headroom");
            return s.transactGroup(before,after,Map.of("containment_serial",q.serial,"containment_due",q.due,"containment_mask",q.mask,"bw_escrow",BlackwaterRewards.TOTAL,"chemical_cash",cash),Map.of("containment_due",0,"containment_completed",q.serial,"containment_suppress_until",tick+SUPPRESSION,"containment_suppress_mask",q.mask,"chemical_cash",cash+refunded,"bw_escrow",0));
        }
    }
    static boolean suppressed(ResidentStore s,int slot,int tick){return tick<s.global("containment_suppress_until")&&(s.global("containment_suppress_mask")&(1<<slot))!=0;}
    void expire(int tick)throws IOException{
        synchronized(s){
            var q=state();if(q.due==0||tick<q.due)return;
            int cash=s.global("chemical_cash"),escrow=s.global("bw_escrow");
            if(cash>Integer.MAX_VALUE-escrow)throw new IOException("Containment refund headroom");
            s.transact(SYSTEM,Map.of(),Map.of(),Map.of("containment_due",q.due,"containment_serial",q.serial,"bw_escrow",escrow,"chemical_cash",cash),Map.of("containment_due",0,"containment_mask",0,"bw_escrow",0,"chemical_cash",cash+escrow));
        }
    }
}
