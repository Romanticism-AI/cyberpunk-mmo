package dev.calleviva.cyberware;

import java.util.*;

/** Pure, immutable domain rules. Server owns all mutations; no client-provided stats. */
public final class Cyberware {
    private Cyberware(){}
    public static final int CAPACITY=10;
    public enum Slot { ARM_LEFT, ARM_RIGHT, LEG_LEFT, LEG_RIGHT, EYES, NERVOUS, CIRCULATORY, SKELETON, SKIN, OS }
    public enum Stat { WORK_SPEED, MOVE_SPEED, ARMOR }
    public enum Maker {
        CIVIL("Nexo Cívico",0xff81bdcf), CHATARREROS("Chatarreros",0xffd5a158), QUIMIOBARONES("Quimiobarones",0xffb68ad9),
        MILITECH("Militech",0xff9aabb7), TRAUMA("Trauma Team",0xff63d7bb);
        public final String label;public final int color;
        Maker(String label,int color){this.label=label;this.color=color;}
    }
    public enum Ability { NONE, LOW_LIGHT, SALVAGE_SCAN, RUSH, BRACE, STABILIZE }
    public record Pulse(int duration,int cooldown,int exhaustion){
        public Pulse{if(duration<0||cooldown<0||exhaustion<0)throw new IllegalArgumentException();}
    }
    public record Part(String id,String label,Slot slot,int capacity,int price,Map<Stat,Double> stats,Ability ability,Pulse pulse,String appearance,Maker maker,String origin,String tradeoff){
        public Part {
            Objects.requireNonNull(id);Objects.requireNonNull(label);Objects.requireNonNull(slot);Objects.requireNonNull(ability);Objects.requireNonNull(appearance);Objects.requireNonNull(maker);
            stats=Map.copyOf(stats);
            if(capacity<=0||capacity>CAPACITY||price<0||stats.values().stream().anyMatch(v->!Double.isFinite(v)||v<-.25||v>8))throw new IllegalArgumentException("Invalid part");
            if(ability==Ability.NONE&&pulse.cooldown()!=0||ability!=Ability.NONE&&pulse.cooldown()<=0)throw new IllegalArgumentException("Invalid pulse");
        }
        public double stat(Stat s){return stats.getOrDefault(s,0d);}
    }
    private static final Pulse PASSIVE=new Pulse(0,0,0);
    // IDs stay stable for previous saves; names and fictional provenance may evolve.
    public static final List<Part> CATALOG=List.of(
        new Part("arm_r1","Mordaza H-12 · der.",Slot.ARM_RIGHT,4,90,Map.of(Stat.WORK_SPEED,.20),Ability.NONE,PASSIVE,"arm_r1",Maker.CHATARREROS,"Actuador recuperado de una prensa industrial. Mantiene presión estable al desarmar chatarra.","Acelera recuperación, no aumenta botín."),
        new Part("arm_l1","Mordaza H-12 · izq.",Slot.ARM_LEFT,4,90,Map.of(Stat.WORK_SPEED,.20),Ability.NONE,PASSIVE,"arm_l1",Maker.CHATARREROS,"Adaptación izquierda de la prensa H-12, con cableado a la vista.","Consume cuatro unidades de capacidad; no duplica un lote."),
        new Part("leg_r1","Tránsito M-4",Slot.LEG_RIGHT,4,100,Map.of(Stat.MOVE_SPEED,.12),Ability.NONE,PASSIVE,"leg_r1",Maker.CIVIL,"Prótesis de reparto urbano, ligera y mantenible.","Movilidad pasiva; sin salto ni teletransporte."),
        new Part("eye_l1","Lumen C-2",Slot.EYES,3,75,Map.of(),Ability.LOW_LIGHT,new Pulse(200,600,0),"eye_l1",Maker.CIVIL,"Óptica civil de bajo consumo para operarios nocturnos.","Diez segundos de visión; treinta de recarga."),
        new Part("dermal_1","Bastión S-4",Slot.SKIN,5,110,Map.of(Stat.ARMOR,2d),Ability.NONE,PASSIVE,"",Maker.MILITECH,"Placas internas de protección estandarizada.","Ocupa capacidad; no sustituye ropa ni armadura."),
        new Part("eye_scrap","Sabueso S-6",Slot.EYES,4,115,Map.of(),Ability.SALVAGE_SCAN,new Pulse(0,400,0),"eye_scrap",Maker.CHATARREROS,"Lee la firma de nodos recuperables expuestos, diseñado para desguaces.","Escanea nodos reales visibles a 16 bloques; no revela a través de paredes."),
        new Part("eye_mil","Centinela M-7",Slot.EYES,4,145,Map.of(),Ability.LOW_LIGHT,new Pulse(360,900,0),"eye_mil",Maker.MILITECH,"Óptica de guardia para turnos prolongados en instalaciones industriales.","Visión de dieciocho segundos; mayor precio, capacidad y recarga."),
        new Part("circulatory_chem","Pulso V-9",Slot.CIRCULATORY,5,155,Map.of(),Ability.RUSH,new Pulse(100,900,3),"",Maker.QUIMIOBARONES,"Amplificador circulatorio experimental de laboratorio clandestino.","Ráfaga de cinco segundos; consume energía alimentaria y comparte recarga."),
        new Part("skeleton_mil","Anclaje M-6",Slot.SKELETON,5,180,Map.of(Stat.MOVE_SPEED,-.05,Stat.ARMOR,1d),Ability.BRACE,new Pulse(100,800,0),"",Maker.MILITECH,"Refuerzo de impacto que bloquea temporalmente articulaciones.","Resistencia breve; penalización permanente del 5% de movilidad."),
        new Part("circulatory_trauma","Reanimador T-3",Slot.CIRCULATORY,5,175,Map.of(),Ability.STABILIZE,new Pulse(100,1800,2),"",Maker.TRAUMA,"Asistencia autónoma de emergencia para pacientes durante traslado.","Solo por debajo de media salud; no reemplaza al equipo médico.")
    );
    public static Optional<Part> find(String id){return CATALOG.stream().filter(p->p.id().equals(id)).findFirst();}
    public enum Result { OK, UNKNOWN, OCCUPIED, CAPACITY, MISSING, COOLDOWN, NO_ABILITY }
    public record Change(Result result,Profile profile){}
    public record Profile(Map<Slot,String> installed,long readyAt,long revision){
        public Profile {
            installed=Map.copyOf(installed);
            if(readyAt<0||revision<0)throw new IllegalArgumentException("Invalid time or revision");
            int used=0;
            for(var e:installed.entrySet()){
                Part p=find(e.getValue()).orElseThrow(()->new IllegalArgumentException("Unknown part: "+e.getValue()));
                if(p.slot()!=e.getKey())throw new IllegalArgumentException("Wrong slot");
                used+=p.capacity();
            }
            if(used>CAPACITY)throw new IllegalArgumentException("Invalid capacity");
        }
        public static Profile empty(){return new Profile(Map.of(),0,0);}
        public int used(){return installed.values().stream().map(Cyberware::find).map(Optional::orElseThrow).mapToInt(Part::capacity).sum();}
        public double stat(Stat stat){return installed.values().stream().map(Cyberware::find).map(Optional::orElseThrow).mapToDouble(p->p.stat(stat)).sum();}
        public boolean has(Ability a){return a!=Ability.NONE&&installed.values().stream().map(Cyberware::find).map(Optional::orElseThrow).anyMatch(p->p.ability()==a);}
        public Map<Slot,String> appearance(){
            var result=new EnumMap<Slot,String>(Slot.class);
            installed.forEach((slot,id)->{String visual=find(id).orElseThrow().appearance();if(!visual.isEmpty())result.put(slot,visual);});
            return Map.copyOf(result);
        }
        public Change install(String id){
            var maybe=find(id);if(maybe.isEmpty())return new Change(Result.UNKNOWN,this);
            Part p=maybe.get();
            if(installed.containsKey(p.slot()))return new Change(Result.OCCUPIED,this);
            if(used()+p.capacity()>CAPACITY)return new Change(Result.CAPACITY,this);
            var next=new EnumMap<Slot,String>(Slot.class);next.putAll(installed);next.put(p.slot(),id);
            return new Change(Result.OK,new Profile(next,readyAt,Math.incrementExact(revision)));
        }
        public Change remove(Slot slot){
            if(!installed.containsKey(slot))return new Change(Result.MISSING,this);
            var next=new EnumMap<Slot,String>(Slot.class);next.putAll(installed);next.remove(slot);
            // Reinstalling the eye cannot reset its cooldown.
            return new Change(Result.OK,new Profile(next,readyAt,Math.incrementExact(revision)));
        }
        public Change activate(long tick){
            return installed.values().stream().sorted().map(Cyberware::find).map(Optional::orElseThrow).filter(p->p.ability()!=Ability.NONE).findFirst()
                .map(p->activate(p.id(),tick)).orElse(new Change(Result.NO_ABILITY,this));
        }
        public Change activate(String id,long tick){
            var part=find(id);
            if(part.isEmpty()||!installed.containsValue(id)||part.get().ability()==Ability.NONE)return new Change(Result.NO_ABILITY,this);
            if(tick<0||tick<readyAt)return new Change(Result.COOLDOWN,this);
            return new Change(Result.OK,new Profile(installed,Math.addExact(tick,part.get().pulse().cooldown()),Math.incrementExact(revision)));
        }
        public int recoveryTicks(){return Math.max(20,(int)Math.ceil(40/(1+stat(Stat.WORK_SPEED))));}
    }
}
