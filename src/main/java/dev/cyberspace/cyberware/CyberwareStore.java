package dev.cyberspace.cyberware;

import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** UUID-keyed canonical profile in Overworld SavedData. Not an economic ledger. */
final class CyberwareStore extends SavedData {
    static final int VERSION=1;
    private static final Factory<CyberwareStore> FACTORY=new Factory<>(CyberwareStore::new,CyberwareStore::load,null);
    private final Map<UUID,Cyberware.Profile> profiles=new HashMap<>();
    static CyberwareStore get(ServerLevel level){return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY,"cyberspace_cyberware_test");}
    Cyberware.Profile profile(UUID id){return profiles.getOrDefault(id,Cyberware.Profile.empty());}
    void put(UUID id,Cyberware.Profile profile){profiles.put(id,profile);setDirty();}
    static CyberwareStore load(CompoundTag tag,HolderLookup.Provider registry){
        if(tag.getInt("Version")!=VERSION)throw new IllegalStateException("Unsupported cyberware save version");
        var result=new CyberwareStore();
        var rows=tag.getCompound("Profiles");
        for(String key:rows.getAllKeys()){
            var row=rows.getCompound(key);var pieces=row.getCompound("Slots");
            var slots=new EnumMap<Cyberware.Slot,String>(Cyberware.Slot.class);
            for(String slot:pieces.getAllKeys())slots.put(Cyberware.Slot.valueOf(slot),pieces.getString(slot));
            result.profiles.put(UUID.fromString(key),new Cyberware.Profile(slots,row.getLong("ReadyAt"),row.getLong("Revision")));
        }
        return result;
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider registry){
        tag.putInt("Version",VERSION);var rows=new CompoundTag();
        profiles.forEach((id,profile)->{
            var row=new CompoundTag();var pieces=new CompoundTag();
            profile.installed().forEach((slot,part)->pieces.putString(slot.name(),part));
            row.put("Slots",pieces);row.putLong("ReadyAt",profile.readyAt());row.putLong("Revision",profile.revision());
            rows.put(id.toString(),row);
        });
        tag.put("Profiles",rows);return tag;
    }
}
