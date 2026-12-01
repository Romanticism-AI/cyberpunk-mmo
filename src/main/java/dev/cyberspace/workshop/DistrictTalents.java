package dev.cyberspace.workshop;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Attribute points and perk points are independent. Level derives from actual work and practice. */
final class DistrictTalents extends SavedData {
    static final int BASE=3,MAX=20,MAX_LEVEL=30,START_ATTRIBUTES=7,XP_PER_LEVEL=50;
    enum Attribute {
        BODY("Constitución"),REFLEXES("Reflejos"),TECHNICAL("Habilidad técnica"),INTELLIGENCE("Inteligencia"),COOL("Temple");
        final String label;Attribute(String label){this.label=label;}
        static Attribute parse(String id){try{return valueOf(id.toUpperCase(java.util.Locale.ROOT));}catch(RuntimeException ex){return null;}}
    }
    enum Talent {
        BRUTE_FORCE(Attribute.BODY,4,"Fuerza bruta","+1 daño cuerpo a cuerpo",null),
        PAIN_EDITOR(Attribute.BODY,9,"Umbral de dolor","+15% resistencia al retroceso",BRUTE_FORCE),
        ADRENALINE(Attribute.BODY,15,"Adrenalina","+2 armadura por debajo de 50% de salud",PAIN_EDITOR),
        QUICK_HANDS(Attribute.REFLEXES,4,"Respuesta rápida","+8% velocidad de ataque",null),
        STREET_LEGS(Attribute.REFLEXES,9,"Corredor urbano","+8% velocidad al esprintar",QUICK_HANDS),
        SOFT_LANDING(Attribute.REFLEXES,15,"Aterrizaje controlado","+3 bloques de caída segura",STREET_LEGS),
        SALVAGE_PRO(Attribute.TECHNICAL,4,"Desmontaje preciso","Extracción de recursos: -3 ticks, mínimo 20",null),
        FIELD_TECH(Attribute.TECHNICAL,9,"Técnico de campo","Implante de reparación: 30% de durabilidad por kit en vez de 20%",SALVAGE_PRO),
        CHROME_TUNING(Attribute.TECHNICAL,15,"Ajuste de cromo","Recarga de implantes no informáticos -10%",FIELD_TECH),
        SIGNAL_READER(Attribute.INTELLIGENCE,4,"Lector de señales","Escaneo de recursos visibles sin implante; /district_rpg scan",null),
        NETWORK_MAPPING(Attribute.INTELLIGENCE,9,"Cartografía de red","+4 bloques de alcance en escaneos y diagnóstico",SIGNAL_READER),
        ICE_OPTIMIZATION(Attribute.INTELLIGENCE,15,"Optimización ICE","Recarga de escaneo y diagnóstico implantados -15%",NETWORK_MAPPING),
        LOW_PROFILE(Attribute.COOL,4,"Perfil bajo","+15 puntos porcentuales a velocidad agachado",null),
        STEADY_HAND(Attribute.COOL,9,"Pulso firme","+12% velocidad de ataque mientras estás agachado",LOW_PROFILE),
        GHOST(Attribute.COOL,15,"Fantasma","+1.5 daño cuerpo a cuerpo mientras estás agachado",STEADY_HAND);
        final Attribute attribute;final int rank;final String label,description;final Talent prerequisite;
        Talent(Attribute attribute,int rank,String label,String description,Talent prerequisite){
            this.attribute=attribute;this.rank=rank;this.label=label;this.description=description;this.prerequisite=prerequisite;
        }
        static Talent parse(String id){try{return valueOf(id.toUpperCase(java.util.Locale.ROOT));}catch(RuntimeException ex){return null;}}
    }
    enum Result { OK, INVALID, OWNED, PREREQUISITE, ATTRIBUTE, NO_POINTS, MAXED, OFFLINE }
    private static final class Build {
        final EnumMap<Attribute,Integer> attributes=new EnumMap<>(Attribute.class);
        final EnumSet<Talent> perks=EnumSet.noneOf(Talent.class);
        long scanReady;
    }
    private static final Factory<DistrictTalents> FACTORY=new Factory<>(DistrictTalents::new,DistrictTalents::load,null);
    private final Map<UUID,Build> players=new HashMap<>();
    static DistrictTalents get(ServerLevel level){return level.getDataStorage().computeIfAbsent(FACTORY,"cyberspace_district_talents");}
    static int xp(WorkshopLedger ledger,UUID id){
        int xp=25*ledger.completedDistrictJobs(id);
        for(var profession:WorkshopLedger.Profession.values())xp+=ledger.profession(id,profession).xp();
        return xp;
    }
    static int level(WorkshopLedger ledger,UUID id){return Math.min(MAX_LEVEL,1+xp(ledger,id)/XP_PER_LEVEL);}
    private Build build(UUID id){return players.computeIfAbsent(id,k->new Build());}
    int attribute(UUID id,Attribute a){var b=players.get(id);return b==null?BASE:b.attributes.getOrDefault(a,BASE);}
    EnumSet<Talent> purchased(UUID id){var b=players.get(id);return b==null?EnumSet.noneOf(Talent.class):b.perks.clone();}
    int attributeSpent(UUID id){int n=0;for(var a:Attribute.values())n+=attribute(id,a)-BASE;return n;}
    int attributePoints(WorkshopLedger l,UUID id){return Math.max(0,START_ATTRIBUTES+level(l,id)-1-attributeSpent(id));}
    int perkPoints(WorkshopLedger l,UUID id){return Math.max(0,level(l,id)-purchased(id).size());}
    boolean valid(WorkshopLedger l,UUID id){
        return l.mapBound()&&attributeSpent(id)<=START_ATTRIBUTES+level(l,id)-1&&purchased(id).size()<=level(l,id);
    }
    Result raise(WorkshopLedger l,UUID id,Attribute a){
        if(!valid(l,id))return Result.OFFLINE;
        if(a==null)return Result.INVALID;
        int rank=attribute(id,a);if(rank>=MAX)return Result.MAXED;
        if(attributePoints(l,id)==0)return Result.NO_POINTS;
        build(id).attributes.put(a,rank+1);setDirty();return Result.OK;
    }
    Result check(WorkshopLedger l,UUID id,Talent t){
        if(!valid(l,id))return Result.OFFLINE;
        if(t==null)return Result.INVALID;
        var current=purchased(id);
        if(current.contains(t))return Result.OWNED;
        if(attribute(id,t.attribute)<t.rank)return Result.ATTRIBUTE;
        if(t.prerequisite!=null&&!current.contains(t.prerequisite))return Result.PREREQUISITE;
        return perkPoints(l,id)>0?Result.OK:Result.NO_POINTS;
    }
    Result unlock(WorkshopLedger l,UUID id,Talent t){
        var result=check(l,id,t);if(result!=Result.OK)return result;
        build(id).perks.add(t);setDirty();return Result.OK;
    }
    EnumSet<Talent> active(WorkshopLedger l,UUID id){
        if(!valid(l,id))return EnumSet.noneOf(Talent.class);
        var result=EnumSet.noneOf(Talent.class);
        for(var t:purchased(id))if(attribute(id,t.attribute)>=t.rank&&(t.prerequisite==null||result.contains(t.prerequisite)))result.add(t);
        return result;
    }
    boolean beginScan(WorkshopLedger l,UUID id){
        if(!active(l,id).contains(Talent.SIGNAL_READER))return false;
        var b=build(id);long now=l.activeTicks();if(now<b.scanReady)return false;
        b.scanReady=now+600;setDirty();return true;
    }
    @Override public CompoundTag save(CompoundTag root,HolderLookup.Provider provider){
        root.putInt("Schema",2);
        var all=new CompoundTag();
        players.forEach((id,b)->{
            var row=new CompoundTag();var attrs=new CompoundTag();var perks=new CompoundTag();
            b.attributes.forEach((a,n)->attrs.putInt(a.name(),n));b.perks.forEach(t->perks.putBoolean(t.name(),true));
            row.put("Attributes",attrs);row.put("Perks",perks);row.putLong("ScanReady",b.scanReady);all.put(id.toString(),row);
        });root.put("Players",all);return root;
    }
    static DistrictTalents load(CompoundTag root,HolderLookup.Provider provider){
        var result=new DistrictTalents();
        // V1 was an incompatible experimental tree: reset choices, preserve ledger-derived progression.
        if(root.getInt("Schema")!=2)return result;
        var all=root.getCompound("Players");
        for(String key:all.getAllKeys()){
            UUID id;try{id=UUID.fromString(key);}catch(IllegalArgumentException ex){continue;}
            var row=all.getCompound(key);var attrs=row.getCompound("Attributes");var perks=row.getCompound("Perks");var b=new Build();
            for(var a:Attribute.values())if(attrs.contains(a.name()))b.attributes.put(a,Math.max(BASE,Math.min(MAX,attrs.getInt(a.name()))));
            for(var t:Talent.values())if(perks.getBoolean(t.name())&&b.attributes.getOrDefault(t.attribute,BASE)>=t.rank&&(t.prerequisite==null||b.perks.contains(t.prerequisite)))b.perks.add(t);
            b.scanReady=Math.max(0,row.getLong("ScanReady"));result.players.put(id,b);
        }return result;
    }
}
