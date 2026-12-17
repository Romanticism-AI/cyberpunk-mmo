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
