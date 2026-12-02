package dev.cyberspace.workshop;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.cyberspace.core.CombatRules.Weapon;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/** Explicit installation configuration. Never accept models selected by network packets. */
final class ArsenalSettings {
    private ArsenalSettings(){}
    record Settings(boolean enabled,Map<Weapon,ResourceLocation> assets){}
    private static Settings current=new Settings(false,Map.of());
    static Settings parse(String source){
        if(source==null||source.length()>16384)throw new IllegalArgumentException("Invalid arsenal configuration length");
        JsonObject j=JsonParser.parseString(source).getAsJsonObject();
        if(!j.keySet().equals(java.util.Set.of("schema","enabled","assets"))||j.get("schema").getAsInt()!=1||!j.get("enabled").isJsonPrimitive()||!j.getAsJsonPrimitive("enabled").isBoolean())throw new IllegalArgumentException("Invalid arsenal schema");
        var assets=new EnumMap<Weapon,ResourceLocation>(Weapon.class);var seen=new HashSet<ResourceLocation>();
        for(var e:j.getAsJsonObject("assets").entrySet()){
            Weapon w=Weapon.parse(e.getKey());
            if(w==null||w.melee()||!e.getValue().isJsonPrimitive()||!e.getValue().getAsJsonPrimitive().isString())throw new IllegalArgumentException("Unknown ranged catalogue entry "+e.getKey());
            var id=ResourceLocation.tryParse(e.getValue().getAsString());
            if(id==null||TaczCompatibility.districtId(id)||!seen.add(id))throw new IllegalArgumentException("Invalid, duplicate or rejected asset "+e.getKey());
            assets.put(w,id);
        }
        return new Settings(j.get("enabled").getAsBoolean(),Map.copyOf(assets));
    }
    static void load(Path path){
        try{
            current=Files.isRegularFile(path)?parse(Files.readString(path)):new Settings(false,Map.of());
        }catch(java.io.IOException|RuntimeException ex){throw new IllegalStateException("Invalid NEON DISTRICT arsenal configuration: "+path,ex);}
    }
    static boolean enabled(){
        String flag=System.getProperty("cyberspace.tacz.presentation");
        return flag==null?current.enabled():Boolean.parseBoolean(flag);
    }
    static ResourceLocation asset(Weapon w){
        String override=System.getProperty("cyberspace.tacz.asset."+w.id,"");
        if(!override.isBlank())return ResourceLocation.tryParse(override);
        if(TaczCompatibility.lab())return TaczCompatibility.managedId(w);
        if(current.enabled())return current.assets().get(w); // explicitly omitted equipment remains unavailable
        if(Boolean.getBoolean("cyberspace.tacz.presentation")){
            String stock=dev.cyberspace.core.WeaponProgression.stockAsset(w);return stock==null?null:ResourceLocation.tryParse(stock);
        }
        return null;
    }
}
