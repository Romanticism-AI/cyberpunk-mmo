package dev.cyberspace.workshop;
import java.util.*;
import net.minecraft.nbt.CompoundTag;

/** Bounded colony and raw stock, persisted by canonical identity. */
final class SewerEcology {
    static final int ORGANIC_CAP=12, POPULATION_CAP=3, BREED_COST=2, RAW_CAP=6;
    private int organic,raw,carcasses,dung;
    private long nextArrival;
    static final int NORMAL_LIMIT=10,MUTANT_LIMIT=8;
    boolean canArrive(long now,boolean mutant){return now>=nextArrival&&count()<(mutant?MUTANT_LIMIT:NORMAL_LIMIT);}
    boolean arrive(UUID id,long now,boolean mutant){if(id==null||owns(id)||!canArrive(now,mutant))return false;population.put(id,now);nextArrival=now+200;return true;}
    boolean lost(UUID id,long now,boolean mutant){if(!remove(id))return false;nextArrival=Math.max(nextArrival,now+(mutant?1800:1200));return true;}
    private long lastDung=-1;
    int dung(){return dung;}
    boolean produceDung(long now,int living){if(living<=0||organic<=2||dung>=6||lastDung>=0&&now-lastDung<1200)return false;int n=Math.min(Math.min(living,6-dung),organic-2);organic-=n;dung+=n;lastDung=now;return true;}
    boolean produceCondensed(long now,int living){if(living<2||organic<5||dung>=3||lastDung>=0&&now-lastDung<3600)return false;organic-=3;dung++;lastDung=now;return true;}
    boolean takeDung(){if(dung<=0)return false;dung--;return true;}
    private final Map<UUID,Long> population=new LinkedHashMap<>();
    int organic(){return organic;}
    int raw(){return raw;}
    int carcasses(){return carcasses;}
    int stored(){return raw+carcasses;}
    int count(){return population.size();}
    boolean owns(UUID id){return population.containsKey(id);}
    Set<UUID> identities(){return Set.copyOf(population.keySet());}
    void waste(int n){if(n>0)organic=Math.min(ORGANIC_CAP,organic+Math.min(ORGANIC_CAP,n));}
    boolean withdrawOrganic(int n){if(n<=0||organic<n)return false;organic-=n;return true;}
    boolean canBreed(){return organic>=BREED_COST&&count()<POPULATION_CAP;}
    boolean register(UUID id,long now){
        if(id==null||now<0||owns(id)||!canBreed())return false;
        organic-=BREED_COST;population.put(id,now);return true;
    }
    boolean remove(UUID id){return population.remove(id)!=null;}
    void seen(UUID id,long now){if(owns(id))population.put(id,now);}
    boolean missing(UUID id,long now){return owns(id)&&now-population.get(id)>=1200;}
    boolean acceptRaw(){if(stored()>=RAW_CAP)return false;raw++;return true;}
    boolean acceptCarcass(){if(stored()>=RAW_CAP)return false;carcasses++;return true;}
    boolean butcher(){if(carcasses==0)return false;carcasses--;raw++;return true;}
    boolean process(){if(raw<=0)return false;raw--;return true;}
    CompoundTag save(){
        var tag=new CompoundTag();tag.putInt("Organic",organic);tag.putLong("NextArrival",nextArrival);tag.putInt("Dung",dung);tag.putLong("LastDung",lastDung);tag.putInt("Raw",raw);tag.putInt("Carcasses",carcasses);
        var rats=new CompoundTag();population.forEach((id,tick)->rats.putLong(id.toString(),tick));tag.put("Rats",rats);return tag;
    }
    void load(CompoundTag tag,long now){
        nextArrival=Math.clamp(tag.getLong("NextArrival"),0,now+1800);organic=tag.getInt("Organic");dung=tag.getInt("Dung");lastDung=tag.contains("LastDung")?tag.getLong("LastDung"):-1;if(dung<0||dung>6||lastDung< -1||lastDung>now)throw new IllegalStateException("Invalid dung stock");raw=tag.getInt("Raw");carcasses=tag.getInt("Carcasses");population.clear();
        if(organic<0||organic>ORGANIC_CAP||raw<0||carcasses<0||raw>RAW_CAP||carcasses>RAW_CAP||stored()>RAW_CAP)throw new IllegalStateException("Invalid organic stocks");
        var rats=tag.getCompound("Rats");
        if(rats.getAllKeys().size()>Math.max(NORMAL_LIMIT,MUTANT_LIMIT))throw new IllegalStateException("Invalid sewer population");
        for(String key:rats.getAllKeys()){long tick=rats.getLong(key);if(tick<0||tick>now)throw new IllegalStateException("Invalid sewer sighting");population.put(UUID.fromString(key),tick);}
    }
}
