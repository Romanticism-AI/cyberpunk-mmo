package dev.cyberspace.workshop;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** General character progression, independent from professional ranks, money and cyberware slots. */
final class DistrictTalents extends SavedData {
    enum Talent {
        STREET_LEGS("Movilidad","Paso urbano","+4% velocidad de movimiento",1,null),
        SOFT_LANDING("Movilidad","Aterrizaje controlado","+2 bloques de caída segura",2,STREET_LEGS),
        TOUGH_SKIN("Resistencia","Resistencia urbana","+1 armadura",1,null),
        STEADY_STANCE("Resistencia","Postura firme","+10% resistencia al retroceso",2,TOUGH_SKIN),
        QUICK_HANDS("Reflejos","Manos rápidas","+8% velocidad de ataque",1,null),
        SURVIVOR("Reflejos","Superviviente","+2 puntos de salud máxima",2,QUICK_HANDS);
        final String path,label,description;final int cost;final Talent prerequisite;
        Talent(String path,String label,String description,int cost,Talent prerequisite){
            this.path=path;this.label=label;this.description=description;this.cost=cost;this.prerequisite=prerequisite;
        }
        static Talent parse(String id){
            if(id==null)return null;
            try{return valueOf(id.toUpperCase(java.util.Locale.ROOT));}catch(IllegalArgumentException ex){return null;}
        }
    }
    enum Result { OK, INVALID, OWNED, PREREQUISITE, NO_POINTS, OFFLINE }
    private static final int[] MILESTONES={1,3,6,10,15,21};
    private static final Factory<DistrictTalents> FACTORY=new Factory<>(DistrictTalents::new,DistrictTalents::load,null);
    private final Map<UUID,EnumSet<Talent>> owned=new HashMap<>();
    static DistrictTalents get(ServerLevel level){return level.getDataStorage().computeIfAbsent(FACTORY,"cyberspace_district_talents");}
    static int earned(int completed){
        int points=0;for(int threshold:MILESTONES)if(completed>=threshold)points++;return points;
    }
    static int next(int completed){for(int threshold:MILESTONES)if(completed<threshold)return threshold;return -1;}
    EnumSet<Talent> purchased(UUID id){var set=owned.get(id);return set==null?EnumSet.noneOf(Talent.class):set.clone();}
    int spent(UUID id){return purchased(id).stream().mapToInt(t->t.cost).sum();}
    int available(WorkshopLedger ledger,UUID id){return Math.max(0,earned(ledger.completedDistrictJobs(id))-spent(id));}
    Result check(WorkshopLedger ledger,UUID id,Talent talent){
        if(!ledger.mapBound())return Result.OFFLINE;
        if(talent==null)return Result.INVALID;
        var current=purchased(id);
        if(current.contains(talent))return Result.OWNED;
        if(talent.prerequisite!=null&&!current.contains(talent.prerequisite))return Result.PREREQUISITE;
        if(available(ledger,id)<talent.cost)return Result.NO_POINTS;
        return Result.OK;
    }
    Result unlock(WorkshopLedger ledger,UUID id,Talent talent){
        var result=check(ledger,id,talent);if(result!=Result.OK)return result;
        owned.computeIfAbsent(id,k->EnumSet.noneOf(Talent.class)).add(talent);setDirty();return Result.OK;
    }
    /** If a save is inconsistent with its authoritative job ledger, fail closed. */
    EnumSet<Talent> active(WorkshopLedger ledger,UUID id){
        return ledger.mapBound()&&spent(id)<=earned(ledger.completedDistrictJobs(id))?purchased(id):EnumSet.noneOf(Talent.class);
    }
    @Override public CompoundTag save(CompoundTag root,HolderLookup.Provider provider){
        var all=new CompoundTag();
        owned.forEach((id,set)->{var row=new CompoundTag();for(var t:set)row.putBoolean(t.name(),true);all.put(id.toString(),row);});
        root.put("Players",all);return root;
    }
    static DistrictTalents load(CompoundTag root,HolderLookup.Provider provider){
        var result=new DistrictTalents();var all=root.getCompound("Players");
        for(String key:all.getAllKeys()){
            UUID id;try{id=UUID.fromString(key);}catch(IllegalArgumentException ex){continue;}
            var row=all.getCompound(key);var set=EnumSet.noneOf(Talent.class);
            for(var t:Talent.values())if(row.getBoolean(t.name())&&(t.prerequisite==null||set.contains(t.prerequisite)))set.add(t);
            if(!set.isEmpty())result.owned.put(id,set);
        }
        return result;
    }
}
