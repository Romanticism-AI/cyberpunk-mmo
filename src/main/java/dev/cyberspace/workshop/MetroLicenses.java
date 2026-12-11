package dev.cyberspace.workshop;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;

/** Paid temporary cooperation, not membership or a waiver of extraction requirements. */
final class MetroLicenses {
    static final int PRICE=40,RANK=3,LEVEL=15;
    static final String PREFIX="faction_license:";
    static final long DURATION=WorkshopLedger.DAY;
    private final EnumMap<DangerZones.Zone,HashMap<UUID,Long>> expiry=new EnumMap<>(DangerZones.Zone.class);
    MetroLicenses(){for(var z:DangerZones.Zone.values())expiry.put(z,new HashMap<>());}
    static FactionAffinity.Faction faction(DangerZones.Zone zone){return zone==DangerZones.Zone.YARD?FactionAffinity.Faction.CHATARREROS:FactionAffinity.Faction.QUIMIOBARONES;}
    long until(UUID id,DangerZones.Zone zone){return id==null||zone==null?0:expiry.get(zone).getOrDefault(id,0L);}
    boolean active(UUID id,DangerZones.Zone zone,long now){long end=until(id,zone);return end>0&&now>=end-DURATION&&now<end;}
    boolean issue(UUID id,DangerZones.Zone zone,long now){
        if(id==null||zone==null||now<0||now>Long.MAX_VALUE-DURATION||active(id,zone,now))return false;
        expiry.get(zone).put(id,now+DURATION);return true;
    }
    boolean prune(long now){boolean changed=false;for(var map:expiry.values())changed|=map.values().removeIf(end->now>=end);return changed;}
    static boolean standing(WorkshopLedger l,UUID id,DangerZones.Zone z){
        if(id==null||z==null)return false;
        var f=faction(z);var member=l.affinity.member(id);
        return l.affinity.score(id,f)>=FactionAffinity.KNOWN&&(member==null||member==f)&&
            l.combat.contract(id,l.activeTicks())==null&&!l.security.flagged(id,l.activeTicks())&&
            (z==DangerZones.Zone.YARD?l.salvageEligible(id)&&l.affinity.score(id,FactionAffinity.Faction.MILITECH)>-12:l.chemicalEligible(id));
    }
    static boolean qualified(WorkshopLedger l,UUID id,DangerZones.Zone z){
        return l.metroEnabled()&&l.danger.installed()&&l.story.frontierOpen()&&DistrictStory.eligible(l,id)&&l.specialist(id,WorkshopLedger.Profession.RECOVERY)&&
            DistrictTalents.level(l,id)>=LEVEL&&l.profession(id,WorkshopLedger.Profession.RECOVERY).level()>=RANK&&standing(l,id,z);
    }
    static boolean valid(WorkshopLedger l,UUID id,DangerZones.Zone z){return qualified(l,id,z)&&l.metroLicenses.active(id,z,l.activeTicks());}
    String status(WorkshopLedger l,UUID id,DangerZones.Zone z){
        long now=l.activeTicks();
        return active(id,z,now)?(valid(l,id,z)?"Permiso vigente":"Permiso suspendido por requisitos")+" · "+((until(id,z)-now+19)/20)+" s activos":"Sin permiso temporal";
    }
    static LinkMissionGuide.Objective objective(WorkshopLedger l,UUID id,DangerZones.Zone z){
        if(!valid(l,id,z))return null;
        long until=l.metroLicenses.until(id,z),left=until-l.activeTicks();
        String name=z==DangerZones.Zone.YARD?"S03":"Q03";
        var target=z==DangerZones.Zone.YARD?DangerZones.YARD_EXIT:DangerZones.DEEP_EXIT;
        return new LinkMissionGuide.Objective(PREFIX+z.name()+":"+until,"Permiso temporal · "+name,"Acceso autorizado hasta el vencimiento. Localiza la salida antes de que termine; herramientas, rango y fauna mantienen sus requisitos.",target,(left+19)/20,"s activos");
    }
    CompoundTag save(){
        var t=new CompoundTag();for(var z:DangerZones.Zone.values()){var row=new CompoundTag();expiry.get(z).forEach((id,end)->row.putLong(id.toString(),end));t.put(z.name(),row);}return t;
    }
    void load(CompoundTag t,long now){
        for(var z:DangerZones.Zone.values()){
            var map=expiry.get(z);map.clear();var row=t.getCompound(z.name());
            for(String key:row.getAllKeys()){
                var id=UUID.fromString(key);long end=row.getLong(key);
                if(end<DURATION||end-DURATION>now)throw new IllegalStateException("Invalid faction permit");
                if(end>now)map.put(id,end);
            }
        }
    }
}
