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
        BRUTE_FORCE(Attribute.BODY,0,4,"Fuerza bruta","+1 daño melee",null),
        FIELD_RATION(Attribute.BODY,1,4,"Ración de emergencia","Consumir 1 ración para curar 2 salud, incluso con hambre llena",null),
        PAIN_EDITOR(Attribute.BODY,0,9,"Umbral de dolor","+15% resistencia al retroceso",BRUTE_FORCE),
        FIELD_MEDIC(Attribute.BODY,1,9,"Primeros auxilios","Ración de emergencia cura 4 salud",FIELD_RATION),
        ADRENALINE(Attribute.BODY,0,15,"Adrenalina","+2 armadura bajo 50% salud",PAIN_EDITOR),
        EMERGENCY_PROTOCOL(Attribute.BODY,1,15,"Protocolo de crisis","Ración cura 2 salud extra bajo 30% salud",FIELD_MEDIC),
        BULWARK(Attribute.BODY,0,20,"Bastión","Activa resistencia I durante 5 s; exige alimento, recarga 40 s",ADRENALINE,FIELD_MEDIC),
        SURVIVOR(Attribute.BODY,1,20,"Superviviente","Ración concede absorción I durante 15 s; recarga 20 s",EMERGENCY_PROTOCOL,PAIN_EDITOR),
        QUICK_HANDS(Attribute.REFLEXES,0,4,"Respuesta rápida","+8% velocidad de ataque",null),
        CARGO_RUNNER(Attribute.REFLEXES,1,4,"Mensajero","+4% movimiento con carga recogida",null),
        DASH(Attribute.REFLEXES,0,9,"Impulso","Desplazamiento horizontal terrestre, recarga 4 s",QUICK_HANDS),
        STREET_LEGS(Attribute.REFLEXES,1,9,"Corredor urbano","+8% movimiento al esprintar",CARGO_RUNNER),
        SOFT_LANDING(Attribute.REFLEXES,0,15,"Aterrizaje controlado","+3 bloques de caída segura",DASH),
        CARGO_BALANCE(Attribute.REFLEXES,1,15,"Carga estabilizada","+2 bloques de caída segura con carga recogida",STREET_LEGS),
        AIR_DASH(Attribute.REFLEXES,0,20,"Impulso aéreo","Permite un impulso en el aire por salto, sin elevarte",SOFT_LANDING,STREET_LEGS),
        EXPRESS(Attribute.REFLEXES,1,20,"Entrega exprés","Impulso recarga 2 s con carga recogida",CARGO_BALANCE,DASH),
        SALVAGE_PRO(Attribute.TECHNICAL,0,4,"Desmontaje preciso","Extracción -3 ticks; mínimo 20",null),
        TOOL_PATCH(Attribute.TECHNICAL,1,4,"Kit de campo","Repara una armadura equipada con 1 kit, sin implante",null),
        ELECTRONICS_SPECIALIST(Attribute.TECHNICAL,0,9,"Microsoldadura","Extracción electrónica -5 ticks adicionales",SALVAGE_PRO),
        FIELD_TECH(Attribute.TECHNICAL,1,9,"Técnico de campo","Cada kit repara 30% de durabilidad",TOOL_PATCH),
        BENCH_CALIBRATION(Attribute.TECHNICAL,0,15,"Banco calibrado","Fabricación de encargos 20% más rápida",ELECTRONICS_SPECIALIST),
        CHROME_TUNING(Attribute.TECHNICAL,1,15,"Ajuste de cromo","Recarga de implantes no informáticos -10%",FIELD_TECH),
        INDUSTRIAL_FOCUS(Attribute.TECHNICAL,0,20,"Producción industrial","Fabricación 35% más rápida; exige ambas ramas",BENCH_CALIBRATION,FIELD_TECH),
        CHROME_OVERDRIVE(Attribute.TECHNICAL,1,20,"Sobremarcha","Pulsos temporales no informáticos duran 20% más",CHROME_TUNING,ELECTRONICS_SPECIALIST),
        SIGNAL_READER(Attribute.INTELLIGENCE,0,4,"Lector de señales","Escaneo visible sin implante; recarga 30 s",null),
        MARKET_FEED(Attribute.INTELLIGENCE,1,4,"Canal comercial","Consulta stock público del mercado y comedor por red",null),
        NETWORK_MAPPING(Attribute.INTELLIGENCE,0,9,"Cartografía de red","+4 bloques alcance de escaneo y diagnóstico",SIGNAL_READER),
        CONTRACT_FEED(Attribute.INTELLIGENCE,1,9,"Canal de encargos","Informe de ofertas accesibles y trabajos propios",MARKET_FEED),
        ICE_OPTIMIZATION(Attribute.INTELLIGENCE,0,15,"Optimización ICE","Recarga de escaneo y diagnóstico implantados -15%",NETWORK_MAPPING),
        SERVICE_FEED(Attribute.INTELLIGENCE,1,15,"Monitor de servicios","Informe de atención real y horario de los puestos",CONTRACT_FEED),
        DEEP_SCAN(Attribute.INTELLIGENCE,0,20,"Barrido profundo","Escanea nodos registrados en chunks cargados sin línea visual",ICE_OPTIMIZATION,CONTRACT_FEED),
        DISTRICT_ANALYST(Attribute.INTELLIGENCE,1,20,"Analista del distrito","Añade seguridad pública al informe y reduce recarga del informe a 10 s",SERVICE_FEED,NETWORK_MAPPING),
        STREET_DEAL(Attribute.COOL,0,4,"Negociador","Compra de material: -1 cr por unidad",null),
        CONTACT_CADENCE(Attribute.COOL,1,4,"Don de gentes","Consultas a contactos: recarga 5 s en vez de 10",null),
        LOCAL_MEAL(Attribute.COOL,0,9,"Cliente habitual","Raciones compradas: 4 cr en vez de 5",STREET_DEAL),
        TRUSTED_INTRO(Attribute.COOL,1,9,"Buenas referencias","Referencias profesionales desde 2 trabajos, conservando rango exigido",CONTACT_CADENCE),
        BROKER(Attribute.COOL,0,15,"Intermediario","Venta de electrónica y kits: +2 cr por unidad, pagados por el comercio",LOCAL_MEAL),
        DEADLINE(Attribute.COOL,1,15,"Negociar plazo","Nuevas reservas de transporte: +5 minutos activos",TRUSTED_INTRO),
        MARKET_MASTER(Attribute.COOL,0,20,"Mayorista","Compra de kits: 15% de descuento, sin apilar descuento base",BROKER,TRUSTED_INTRO),
        FIXER_NETWORK(Attribute.COOL,1,20,"Red del Fixer","Mara puede presentar también a Ada y Rook tras 3 trabajos y rango 2 correspondiente",DEADLINE,LOCAL_MEAL);
        final Attribute attribute;final int branch,rank;final String label,description;final Talent prerequisite,secondary;
        Talent(Attribute attribute,int branch,int rank,String label,String description,Talent prerequisite){this(attribute,branch,rank,label,description,prerequisite,null);}
        Talent(Attribute attribute,int branch,int rank,String label,String description,Talent prerequisite,Talent secondary){
            this.attribute=attribute;this.branch=branch;this.rank=rank;this.label=label;this.description=description;this.prerequisite=prerequisite;this.secondary=secondary;
        }
        boolean requirements(EnumSet<Talent> current){return (prerequisite==null||current.contains(prerequisite))&&(secondary==null||current.contains(secondary));}
        String required(){return prerequisite==null?"":prerequisite.label+(secondary==null?"":" + "+secondary.label);}
        static Talent parse(String id){try{return valueOf(id.toUpperCase(java.util.Locale.ROOT));}catch(RuntimeException ex){return null;}}
    }
    enum Result { OK, INVALID, OWNED, PREREQUISITE, ATTRIBUTE, NO_POINTS, MAXED, OFFLINE }
    private static final class Build {
        final EnumMap<Attribute,Integer> attributes=new EnumMap<>(Attribute.class);
        final EnumSet<Talent> perks=EnumSet.noneOf(Talent.class);
        final EnumMap<Talent,Long> ready=new EnumMap<>(Talent.class);
        final String[] bindings={"","",""};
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
        if(!t.requirements(current))return Result.PREREQUISITE;
        return perkPoints(l,id)>0?Result.OK:Result.NO_POINTS;
    }
    Result unlock(WorkshopLedger l,UUID id,Talent t){
        var result=check(l,id,t);if(result!=Result.OK)return result;
        build(id).perks.add(t);setDirty();return Result.OK;
    }
    EnumSet<Talent> active(WorkshopLedger l,UUID id){
        if(!valid(l,id))return EnumSet.noneOf(Talent.class);
        var result=EnumSet.noneOf(Talent.class);
        for(var t:purchased(id))if(attribute(id,t.attribute)>=t.rank&&t.requirements(result))result.add(t);
        return result;
    }
    boolean ready(WorkshopLedger l,UUID id,Talent ability){
        return active(l,id).contains(ability)&&l.activeTicks()>=build(id).ready.getOrDefault(ability,0L);
    }
    boolean begin(WorkshopLedger l,UUID id,Talent ability,int cooldown){
        if(cooldown<1||cooldown>2400||!ready(l,id,ability))return false;
        build(id).ready.put(ability,l.activeTicks()+cooldown);setDirty();return true;
    }
    boolean beginScan(WorkshopLedger l,UUID id){return begin(l,id,Talent.SIGNAL_READER,600);}
    long remaining(WorkshopLedger l,UUID id,Talent ability){var b=players.get(id);return b==null?0:Math.max(0,b.ready.getOrDefault(ability,0L)-l.activeTicks());}
    String binding(UUID id,int slot){
        if(slot<0||slot>=3)return "";var b=players.get(id);return b==null?"":b.bindings[slot];
    }
    boolean bind(WorkshopLedger l,UUID id,int slot,String ability){
        if(slot<0||slot>=3||!valid(l,id)||ability==null)return false;
        if(!ability.isEmpty()){
            DistrictRpgActions.Ability parsed;
            try{parsed=DistrictRpgActions.Ability.valueOf(ability);}catch(IllegalArgumentException ex){return false;}
            if(!active(l,id).contains(parsed.required))return false;
        }
        var b=build(id);
        // Moving an ability between slots is atomic; never duplicate the same cooldown.
        if(!ability.isEmpty())for(int i=0;i<3;i++)if(b.bindings[i].equals(ability))b.bindings[i]="";
        b.bindings[slot]=ability;setDirty();return true;
    }
    Result refund(WorkshopLedger l,UUID id,Talent t){
        if(!valid(l,id)||t==null||!purchased(id).contains(t))return Result.INVALID;
        if(purchased(id).stream().anyMatch(other->other.prerequisite==t||other.secondary==t))return Result.PREREQUISITE;
        var b=build(id);b.perks.remove(t);for(var a:DistrictRpgActions.Ability.values())if(a.required==t)for(int i=0;i<3;i++)if(b.bindings[i].equals(a.name()))b.bindings[i]="";setDirty();return Result.OK;
    }
    @Override public CompoundTag save(CompoundTag root,HolderLookup.Provider provider){
        root.putInt("Schema",3);
        var all=new CompoundTag();
        players.forEach((id,b)->{
            var row=new CompoundTag();var attrs=new CompoundTag();var perks=new CompoundTag();
            b.attributes.forEach((a,n)->attrs.putInt(a.name(),n));b.perks.forEach(t->perks.putBoolean(t.name(),true));
            var cooldowns=new CompoundTag();b.ready.forEach((ability,ready)->cooldowns.putLong(ability.name(),ready));row.put("Attributes",attrs);row.put("Perks",perks);row.put("Cooldowns",cooldowns);for(int i=0;i<3;i++)row.putString("Slot"+i,b.bindings[i]);all.put(id.toString(),row);
        });root.put("Players",all);return root;
    }
    static DistrictTalents load(CompoundTag root,HolderLookup.Provider provider){
        var result=new DistrictTalents();
        // V1 was an incompatible experimental tree: reset choices, preserve ledger-derived progression.
        int schema=root.getInt("Schema");if(schema!=2&&schema!=3)return result;
        var all=root.getCompound("Players");
        for(String key:all.getAllKeys()){
            UUID id;try{id=UUID.fromString(key);}catch(IllegalArgumentException ex){continue;}
            var row=all.getCompound(key);var attrs=row.getCompound("Attributes");var perks=row.getCompound("Perks");var b=new Build();
            for(var a:Attribute.values())if(attrs.contains(a.name()))b.attributes.put(a,Math.max(BASE,Math.min(MAX,attrs.getInt(a.name()))));
            for(var t:Talent.values())if(perks.getBoolean(t.name())&&b.attributes.getOrDefault(t.attribute,BASE)>=t.rank&&t.requirements(b.perks))b.perks.add(t);
            var cooldowns=row.getCompound("Cooldowns");for(var ability:Talent.values())if(cooldowns.contains(ability.name()))b.ready.put(ability,Math.max(0,cooldowns.getLong(ability.name())));
            if(schema==2)b.ready.put(Talent.SIGNAL_READER,Math.max(0,row.getLong("ScanReady")));
            var seen=new java.util.HashSet<String>();
            for(int i=0;i<3;i++){
                String name=row.getString("Slot"+i);
                try{var ability=DistrictRpgActions.Ability.valueOf(name);if(b.perks.contains(ability.required)&&seen.add(name))b.bindings[i]=name;}catch(IllegalArgumentException ignored){}
            }
            result.players.put(id,b);
        }return result;
    }
}
