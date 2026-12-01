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
        BULWARK(Attribute.BODY,0,20,"Bastión","Amplía 25% el pulso de resistencia del implante; requiere BRACE instalado y disponible",ADRENALINE,FIELD_MEDIC),
        HEAVY_FRAME(Attribute.BODY,2,4,"Armazón pesado","Contundentes y armas de dispersión consumen 5 menos de energía",BRUTE_FORCE),
        IMPACT_CONTROL(Attribute.BODY,2,9,"Impacto controlado","Golpe contundente demora brevemente la respuesta rival",HEAVY_FRAME),
        SURVIVOR(Attribute.BODY,1,20,"Superviviente","Ración concede absorción I durante 15 s; recarga 20 s",EMERGENCY_PROTOCOL,PAIN_EDITOR),
        QUICK_HANDS(Attribute.REFLEXES,0,4,"Respuesta rápida","+8% velocidad de ataque",null),
        CARGO_RUNNER(Attribute.REFLEXES,1,4,"Mensajero","+4% movimiento con carga recogida",null),
        DASH(Attribute.REFLEXES,0,9,"Impulso","Desplazamiento horizontal terrestre, recarga 4 s",QUICK_HANDS),
        STREET_LEGS(Attribute.REFLEXES,1,9,"Corredor urbano","+8% movimiento al esprintar",CARGO_RUNNER),
        SOFT_LANDING(Attribute.REFLEXES,0,15,"Aterrizaje controlado","+3 bloques de caída segura",DASH),
        CARGO_BALANCE(Attribute.REFLEXES,1,15,"Carga estabilizada","+2 bloques de caída segura con carga recogida",STREET_LEGS),
        AIR_DASH(Attribute.REFLEXES,0,20,"Impulso aéreo","Un impulso aéreo por salto con implante de impulso vertical instalado",SOFT_LANDING,STREET_LEGS),
        BLADE_FLOW(Attribute.REFLEXES,2,4,"Flujo de cuchilla","Cuchilla: +0,75 daño y recuperación más corta",QUICK_HANDS),
        BURST_CONTROL(Attribute.REFLEXES,2,9,"Control de ráfaga","Repetidor consume 4 menos de energía",BLADE_FLOW),
        QUICK_RELOAD(Attribute.REFLEXES,2,15,"Recarga entrenada","Recarga de armas del distrito 8 ticks menor",BURST_CONTROL),
        EXPRESS(Attribute.REFLEXES,1,20,"Entrega exprés","Impulso recarga 2 s con carga recogida",CARGO_BALANCE,DASH),
        SALVAGE_PRO(Attribute.TECHNICAL,0,4,"Desmontaje preciso","Extracción -3 ticks; mínimo 20",null),
        TOOL_PATCH(Attribute.TECHNICAL,1,4,"Reparación improvisada","Consume 2 chatarra para recuperar 10% de armadura equipada",null),
        ELECTRONICS_SPECIALIST(Attribute.TECHNICAL,0,9,"Microsoldadura","Extracción electrónica -5 ticks adicionales",SALVAGE_PRO),
        FIELD_TECH(Attribute.TECHNICAL,1,9,"Técnico de campo","Kits implantados reparan 30%; reparación improvisada recupera 15%",TOOL_PATCH),
        KIT_FABRICATION(Attribute.TECHNICAL,2,9,"Receta de mantenimiento","Fabrica 1 kit con 3 chatarra y 1 electrónica junto al banco de Taro",TOOL_PATCH),
        BENCH_CALIBRATION(Attribute.TECHNICAL,0,15,"Banco calibrado","Fabricación de encargos 20% más rápida",ELECTRONICS_SPECIALIST),
        MATERIAL_EFFICIENCY(Attribute.TECHNICAL,2,15,"Despiece experto","Reparación improvisada consume 1 chatarra en vez de 2",KIT_FABRICATION),
        CHROME_TUNING(Attribute.TECHNICAL,1,15,"Ajuste de cromo","Recarga de implantes no informáticos -10%",FIELD_TECH),
        BARRIER_TUNING(Attribute.TECHNICAL,3,4,"Calibración de barrera","Proyector equipado: mitiga 60% del impacto en vez de 45%; consume celda",TOOL_PATCH),
        PULSE_ENGINEER(Attribute.TECHNICAL,3,9,"Bobina calibrada","Carga del Inductor T-4 8 ticks menor",ELECTRONICS_SPECIALIST),
        CELL_EFFICIENCY(Attribute.TECHNICAL,3,15,"Ciclo eficiente","Inductor T-4 consume 1 celda en vez de 2",PULSE_ENGINEER),
        BOLT_CONTROL(Attribute.TECHNICAL,4,15,"Pulso sincronizado","TECH: activa dentro de la ventana de carga completa para +15% de efecto",PULSE_ENGINEER),
        BARRIER_CAPACITOR(Attribute.TECHNICAL,3,20,"Condensador defensivo","Proyector recarga en 3 s en vez de 5; consume una celda cada impacto protegido",CELL_EFFICIENCY,BARRIER_TUNING),
        INDUSTRIAL_FOCUS(Attribute.TECHNICAL,0,20,"Producción industrial","Fabricación 35% más rápida; exige ambas ramas",BENCH_CALIBRATION,FIELD_TECH),
        CHROME_OVERDRIVE(Attribute.TECHNICAL,1,20,"Sobremarcha","Pulsos temporales no informáticos duran 20% más",CHROME_TUNING,ELECTRONICS_SPECIALIST),
        FIELD_ENGINEER(Attribute.TECHNICAL,2,20,"Ingeniero de campo","Reparación improvisada recupera 25% de durabilidad",MATERIAL_EFFICIENCY,FIELD_TECH),
        SIGNAL_READER(Attribute.INTELLIGENCE,0,4,"Interfaz neural","Con un cyberdeck instalado: sondea nodos físicos visibles por 2 RAM",null),
        SMART_LINK(Attribute.INTELLIGENCE,2,4,"Enlace inteligente","SMART: fijación y pulso guiado con cyberdeck y manos cibernéticas; RAM por uso",SIGNAL_READER),
        BUFFER(Attribute.INTELLIGENCE,1,4,"Buffer optimizado","+2 RAM máxima con cyberdeck",null),
        NETWORK_MAPPING(Attribute.INTELLIGENCE,0,9,"Análisis de señales","+4 alcance de sondeo; requiere cyberdeck",SIGNAL_READER),
        REBOOT(Attribute.INTELLIGENCE,1,9,"Reinicio de firmware","Reduce 25% de la recarga vigente de un implante, consume 3 RAM",BUFFER),
        SMART_ACQUISITION(Attribute.INTELLIGENCE,4,9,"Adquisición neural","SMART: fija objetivo en 8 ticks en lugar de 16",SMART_LINK),
        PACKET_FILTER(Attribute.INTELLIGENCE,2,9,"Filtro de paquetes","Sondeo cuesta 1 RAM en vez de 2",SIGNAL_READER),
        ICE_OPTIMIZATION(Attribute.INTELLIGENCE,0,15,"Optimización ICE","Recarga de escaneo y diagnóstico implantados -15%",NETWORK_MAPPING),
        MEMORY_RECOVERY(Attribute.INTELLIGENCE,1,15,"Recuperación de memoria","RAM regenera cada 6 s en vez de 10",REBOOT),
        FIRMWARE_CACHE(Attribute.INTELLIGENCE,2,15,"Caché de firmware","Reinicio cuesta 2 RAM",REBOOT),
        DATA_BREACH(Attribute.INTELLIGENCE,3,9,"Extracción de firmware","Cyberdeck: resuelve un circuito de un nodo electrónico; extrae firmware en vez de electrónica, 2 RAM",SIGNAL_READER),
        BUFFER_DUMP(Attribute.INTELLIGENCE,3,15,"Carga de memoria","Consume un chip de firmware para restaurar hasta 3 RAM",DATA_BREACH),
        DEEP_SCAN(Attribute.INTELLIGENCE,0,20,"Sondeo industrial","Con óptica Sabueso instalada: sondeo de nodos registrados sin visión directa",ICE_OPTIMIZATION,PACKET_FILTER),
        OVERCLOCK(Attribute.INTELLIGENCE,1,20,"Sobrecarga neural","Reinicio reduce 40% de recarga restante a cambio de 2 puntos de salud",MEMORY_RECOVERY,FIRMWARE_CACHE),
        CIRCUIT_MASTERY(Attribute.INTELLIGENCE,3,20,"Ruteo adaptativo","Circuito: admite un error de símbolo por 1 RAM y concede 10 s adicionales",BUFFER_DUMP,MEMORY_RECOVERY),
        PRECISE_HANDS(Attribute.COOL,0,4,"Mano firme","Segunda interacción durante extracción: ventana de precisión",null),
        COMPOSURE(Attribute.COOL,1,4,"Autocontrol","Al permanecer quieto 2 s acumula concentración; protege un golpe físico",null),
        AIM_DISCIPLINE(Attribute.COOL,3,4,"Disciplina de tiro","Consume concentración preparada: armas laterales y tecnológicas +25% daño",COMPOSURE),
        OPTICAL_SYNC(Attribute.COOL,3,9,"Sincronía óptica","Vigía P-6 con óptica implantada: +1 daño al consumir concentración",AIM_DISCIPLINE),
        POWER_RELAY(Attribute.COOL,3,15,"Enlace de rebote","POWER: permite redirigir un pulso en reflector del distrito hacia el rival reservado; requiere óptica y manos implantadas",OPTICAL_SYNC),
        MEASURED_CUT(Attribute.COOL,0,9,"Corte medido","Ventana de precisión se amplía; éxito adelanta hasta 6 ticks",PRECISE_HANDS),
        RECOVERY_NERVE(Attribute.COOL,1,9,"Sangre fría","Concentración protege 15% del daño físico en vez de 10%",COMPOSURE),
        PATIENT_OPERATOR(Attribute.COOL,2,9,"Operador paciente","Precisión: +3 XP de oficio; incompatible con corte medido",PRECISE_HANDS),
        FINISHING_TOUCH(Attribute.COOL,0,15,"Acabado limpio","Precisión adelanta hasta 9 ticks; conserva el suelo de 20 ticks",MEASURED_CUT),
        CONTROLLED_BREATH(Attribute.COOL,1,15,"Respiración controlada","Acumula concentración en 1 s de quietud",RECOVERY_NERVE),
        EXPERT_HAND(Attribute.COOL,2,15,"Pulso experto","Precisión: +5 XP de oficio en lugar de +3",PATIENT_OPERATOR),
        PERFECT_TIMING(Attribute.COOL,0,20,"Sin margen de error","Ventana mayor y precisión adelanta hasta 12 ticks",FINISHING_TOUCH,COMPOSURE),
        UNFLINCHING(Attribute.COOL,1,20,"Inquebrantable","Concentración reduce 25% de un golpe físico bajo media salud",CONTROLLED_BREATH,PRECISE_HANDS),
        MASTER_OPERATOR(Attribute.COOL,2,20,"Manos de especialista","Precisión: +8 XP de oficio, nunca duplica el botín",EXPERT_HAND,COMPOSURE);
        final Attribute attribute;final int branch,rank;final String label,description;final Talent prerequisite,secondary;
        Talent(Attribute attribute,int branch,int rank,String label,String description,Talent prerequisite){this(attribute,branch,rank,label,description,prerequisite,null);}
        Talent(Attribute attribute,int branch,int rank,String label,String description,Talent prerequisite,Talent secondary){
            this.attribute=attribute;this.branch=branch;this.rank=rank;this.label=label;this.description=description;this.prerequisite=prerequisite;this.secondary=secondary;
        }
        boolean requirements(EnumSet<Talent> current){return (prerequisite==null||current.contains(prerequisite))&&(secondary==null||current.contains(secondary));}
        boolean exclusive(Talent other){return (this==MEASURED_CUT&&other==PATIENT_OPERATOR)||(this==PATIENT_OPERATOR&&other==MEASURED_CUT);}
        int cost(){return rank==20?2:1;}
        String required(){return prerequisite==null?"":prerequisite.label+(secondary==null?"":" + "+secondary.label);}
        static Talent parse(String id){try{return valueOf(id.toUpperCase(java.util.Locale.ROOT));}catch(RuntimeException ex){return null;}}
    }
    enum Result { OK, INVALID, OWNED, PREREQUISITE, ATTRIBUTE, NO_POINTS, MAXED, EXCLUSIVE, OFFLINE }
    private static final class Build {
        final EnumMap<Attribute,Integer> attributes=new EnumMap<>(Attribute.class);
        final EnumSet<Talent> perks=EnumSet.noneOf(Talent.class);
        final EnumMap<Talent,Long> ready=new EnumMap<>(Talent.class);
        final String[] bindings={"","",""};
        int ram=-1;long ramAt;
    }
    private static final Factory<DistrictTalents> FACTORY=new Factory<>(DistrictTalents::new,DistrictTalents::load,null);
    private final Map<UUID,Build> players=new HashMap<>();
    static DistrictTalents get(ServerLevel level){return level.getDataStorage().computeIfAbsent(FACTORY,"cyberspace_district_talents");}
    static int xp(WorkshopLedger ledger,UUID id){
        int xp=25*ledger.completedDistrictJobs(id)+ledger.combat.xp(id);
        for(var profession:WorkshopLedger.Profession.values())xp+=ledger.profession(id,profession).xp();
        return xp;
    }
    static int level(WorkshopLedger ledger,UUID id){return Math.min(MAX_LEVEL,1+xp(ledger,id)/XP_PER_LEVEL);}
    private Build build(UUID id){return players.computeIfAbsent(id,k->new Build());}
    int attribute(UUID id,Attribute a){var b=players.get(id);return b==null?BASE:b.attributes.getOrDefault(a,BASE);}
    EnumSet<Talent> purchased(UUID id){var b=players.get(id);return b==null?EnumSet.noneOf(Talent.class):b.perks.clone();}
    int attributeSpent(UUID id){int n=0;for(var a:Attribute.values())n+=attribute(id,a)-BASE;return n;}
    int attributePoints(WorkshopLedger l,UUID id){return Math.max(0,START_ATTRIBUTES+level(l,id)-1-attributeSpent(id));}
    int perkPoints(WorkshopLedger l,UUID id){return Math.max(0,level(l,id)-purchased(id).stream().mapToInt(Talent::cost).sum());}
    boolean valid(WorkshopLedger l,UUID id){
        return l.mapBound()&&attributeSpent(id)<=START_ATTRIBUTES+level(l,id)-1&&purchased(id).stream().mapToInt(Talent::cost).sum()<=level(l,id);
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
        if(current.stream().anyMatch(t::exclusive))return Result.EXCLUSIVE;
        return perkPoints(l,id)>=t.cost()?Result.OK:Result.NO_POINTS;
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
    int ramMax(WorkshopLedger l,UUID id){return 4+Math.max(0,attribute(id,Attribute.INTELLIGENCE)-3)/4+(active(l,id).contains(Talent.BUFFER)?2:0);}
    int ram(WorkshopLedger l,UUID id){
        if(!valid(l,id))return 0;
        var b=build(id);int max=ramMax(l,id);long now=l.activeTicks();int interval=active(l,id).contains(Talent.MEMORY_RECOVERY)?120:200;
        int before=b.ram;long previous=b.ramAt;
        if(b.ram<0){b.ram=max;b.ramAt=now;}
        else{long steps=Math.max(0,now-b.ramAt)/interval;b.ram=(int)Math.min(max,b.ram+steps);if(steps>0)b.ramAt+=steps*interval;if(b.ram==max&&before<max)b.ramAt=now;}
        if(before!=b.ram||previous!=b.ramAt)setDirty();return b.ram;
    }
    boolean spendRam(WorkshopLedger l,UUID id,int cost){
        if(cost<=0||ram(l,id)<cost)return false;
        var b=build(id);if(b.ram==ramMax(l,id))b.ramAt=l.activeTicks();b.ram-=cost;setDirty();return true;
    }
    boolean restoreRam(WorkshopLedger l,UUID id,int amount){
        int current=ram(l,id),max=ramMax(l,id);if(amount<=0||current>=max)return false;
        var b=build(id);b.ram=Math.min(max,current+amount);b.ramAt=l.activeTicks();setDirty();return true;
    }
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
        root.putInt("Schema",4);
        var all=new CompoundTag();
        players.forEach((id,b)->{
            var row=new CompoundTag();var attrs=new CompoundTag();var perks=new CompoundTag();
            b.attributes.forEach((a,n)->attrs.putInt(a.name(),n));b.perks.forEach(t->perks.putBoolean(t.name(),true));
            var cooldowns=new CompoundTag();b.ready.forEach((ability,ready)->cooldowns.putLong(ability.name(),ready));row.put("Attributes",attrs);row.put("Perks",perks);row.putInt("Ram",b.ram);row.putLong("RamAt",b.ramAt);row.put("Cooldowns",cooldowns);for(int i=0;i<3;i++)row.putString("Slot"+i,b.bindings[i]);all.put(id.toString(),row);
        });root.put("Players",all);return root;
    }
    static DistrictTalents load(CompoundTag root,HolderLookup.Provider provider){
        var result=new DistrictTalents();
        // V1 was an incompatible experimental tree: reset choices, preserve ledger-derived progression.
        int schema=root.getInt("Schema");if(schema!=2&&schema!=3&&schema!=4)return result;
        var all=root.getCompound("Players");
        for(String key:all.getAllKeys()){
            UUID id;try{id=UUID.fromString(key);}catch(IllegalArgumentException ex){continue;}
            var row=all.getCompound(key);var attrs=row.getCompound("Attributes");var perks=row.getCompound("Perks");var b=new Build();
            for(var a:Attribute.values())if(attrs.contains(a.name()))b.attributes.put(a,Math.max(BASE,Math.min(MAX,attrs.getInt(a.name()))));
            for(var t:Talent.values())if((schema>=4||t.rank<20)&&perks.getBoolean(t.name())&&b.attributes.getOrDefault(t.attribute,BASE)>=t.rank&&t.requirements(b.perks)&&b.perks.stream().noneMatch(t::exclusive))b.perks.add(t);
            var cooldowns=row.getCompound("Cooldowns");for(var ability:Talent.values())if(cooldowns.contains(ability.name()))b.ready.put(ability,Math.max(0,cooldowns.getLong(ability.name())));
            if(schema>=4){b.ram=Math.max(-1,Math.min(10,row.getInt("Ram")));b.ramAt=Math.max(0,row.getLong("RamAt"));}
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
