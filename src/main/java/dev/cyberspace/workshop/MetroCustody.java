package dev.cyberspace.workshop;

import java.util.EnumMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/** Militech receives one actual seal material after a resolved case, not an artificial street closure. */
final class MetroCustody {
    static final int AFFINITY=3;
    record Seal(UUID incident,boolean bonded,long until){}
    private final EnumMap<MetroCrime.Site,Seal> seals=new EnumMap<>(MetroCrime.Site.class);
    Seal get(MetroCrime.Site site){return seals.get(site);}
    boolean active(MetroCrime.Site site,boolean bonded,long now){
        var s=get(site);return s!=null&&s.bonded()==bonded&&now>=s.until()-WorkshopLedger.DAY&&now<s.until();
    }
    boolean eligible(MetroCrime.Site site,MetroIncidents.Loss loss,long now){
        if(site==null||loss==null||loss.remaining()!=0||now<loss.tick()||now-loss.tick()>=MetroIncidents.WINDOW||now>Long.MAX_VALUE-WorkshopLedger.DAY)return false;
        var s=get(site);return s==null||!s.incident().equals(loss.key())&&now>=s.until();
    }
    boolean seal(MetroCrime.Site site,MetroIncidents.Loss loss,long now){
        if(!eligible(site,loss,now))return false;
        seals.put(site,new Seal(loss.key(),loss.bonded(),now+WorkshopLedger.DAY));return true;
    }
    static BlockPos guardPost(MetroCrime.Site site,boolean bonded){return bonded?MetroDistrict.p(527,29):MetroIncidents.post(site);}
    static BlockPos target(MetroCrime.Site site,boolean bonded){return bonded?MetroCustoms.STORE.south():MetroIncidents.patrolTarget(site);}
    String status(MetroCrime.Site site,long now){
        var s=get(site);return s!=null&&active(site,s.bonded(),now)?" · Custodia reforzada "+(s.bonded()?"(aduana) ":"")+"· "+((s.until()-now+19)/20)+" s activos":"";
    }
    CompoundTag save(){
        var t=new CompoundTag();seals.forEach((site,s)->{var row=new CompoundTag();row.putUUID("Incident",s.incident());row.putBoolean("Bonded",s.bonded());row.putLong("Until",s.until());t.put(site.name(),row);});return t;
    }
    void load(CompoundTag t,long now){
        seals.clear();for(String name:t.getAllKeys()){
            var site=MetroCrime.Site.valueOf(name);var row=t.getCompound(name);var s=new Seal(row.getUUID("Incident"),row.getBoolean("Bonded"),row.getLong("Until"));
            if(s.until()<WorkshopLedger.DAY||s.until()-WorkshopLedger.DAY>now||s.bonded()&&site!=MetroCrime.Site.PUERTO)throw new IllegalStateException("Invalid depot custody");
            seals.put(site,s);
        }
    }
}
