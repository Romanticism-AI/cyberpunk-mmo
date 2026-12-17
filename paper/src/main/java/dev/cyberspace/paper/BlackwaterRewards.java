package dev.cyberspace.paper;
import java.util.*;
/** Fixed funded budget, not an item faucet. Effective damage and successful
 * paired valves award points; largest remainder divides the one reward pool. */
final class BlackwaterRewards {
    static final int POOL=24,TOTAL=ContainmentOperation.WAGE+POOL,VALVE_POINTS=20;
    static void contribute(ResidentStore s,UUID p,int serial,int points,Map<String,Integer>b,Map<String,Integer>a){
        int oldSerial=s.get(p,"bw_contribution_serial"),old=s.get(p,"bw_contribution");
        b.put("bw_contribution_serial",oldSerial);b.put("bw_contribution",old);
        a.put("bw_contribution_serial",serial);a.put("bw_contribution",(oldSerial==serial?old:0)+points);
    }
    static final int MASTERY_DAMAGE2=40;
    static void damageFamily(ResidentStore s,UUID p,int serial,dev.cyberspace.core.CombatRules.Family family,int damage,Map<String,Integer>b,Map<String,Integer>a){
        int old=s.get(p,"bw_family_serial");b.put("bw_family_serial",old);a.put("bw_family_serial",serial);
        for(var f:dev.cyberspace.core.CombatRules.Family.values()){
            String key="bw_damage_"+f.name();int n=s.get(p,key);b.put(key,n);a.put(key,(old==serial?n:0)+(f==family?damage:0));
        }
    }
    static dev.cyberspace.core.CombatRules.Family dominant(ResidentStore s,UUID p,int serial){
        if(s.get(p,"bw_family_serial")!=serial)return null;
        dev.cyberspace.core.CombatRules.Family best=null;int max=MASTERY_DAMAGE2-1;
        for(var f:dev.cyberspace.core.CombatRules.Family.values()){int n=s.get(p,"bw_damage_"+f.name());if(n>max){max=n;best=f;}}
        return best;
    }
    static void mastery(ResidentStore s,UUID p,int serial,int today,Map<String,Integer>b,Map<String,Integer>a){
        var family=dominant(s,p,serial);int day=s.get(p,"bw_mastery_day");
        if(family==null||today<day||today==Integer.MAX_VALUE)return;
        String key="mastery_"+family.name();int current=s.get(p,key);
        b.put(key,current);a.put(key,Math.min(100,current+1));b.put("bw_mastery_day",day);a.put("bw_mastery_day",today+1);
    }
    static Map<UUID,Integer> points(ResidentStore s,int serial){
        Map<UUID,Integer> out=new TreeMap<>();
        for(UUID p:s.accountsWith("bw_contribution_serial"))if(s.get(p,"bw_contribution_serial")==serial&&s.get(p,"bw_contribution")>0)out.put(p,s.get(p,"bw_contribution"));
        return out;
    }
    static Map<UUID,Integer> shares(Map<UUID,Integer> points){
        long total=points.values().stream().mapToLong(Integer::longValue).sum();
        if(total<=0)return Map.of();
        Map<UUID,Integer> out=new TreeMap<>();List<UUID> rank=new ArrayList<>(points.keySet());
        rank.sort(Comparator.<UUID>comparingLong(p->(long)points.get(p)*POOL%total).reversed().thenComparing(Comparator.naturalOrder()));
        int remaining=POOL;
        for(UUID p:rank){int base=(int)((long)points.get(p)*POOL/total);out.put(p,base);remaining-=base;}
        for(int i=0;i<remaining;i++)out.merge(rank.get(i),1,Integer::sum);
        return Collections.unmodifiableMap(out);
    }
}
