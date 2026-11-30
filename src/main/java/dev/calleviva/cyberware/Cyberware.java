package dev.calleviva.cyberware;

import java.util.*;

/** Pure, immutable domain rules. Server owns all mutations; no client-provided stats. */
public final class Cyberware {
    private Cyberware(){}
    public static final int CAPACITY=10;
    public enum Slot { ARM_LEFT, ARM_RIGHT, LEG_LEFT, LEG_RIGHT, EYES, NERVOUS, CIRCULATORY, SKELETON, SKIN, OS }
    public enum Stat { WORK_SPEED, MOVE_SPEED, ARMOR }
    public enum Ability { NONE, LOW_LIGHT }
    public record Part(String id,String label,Slot slot,int capacity,int price,Stat stat,double amount,Ability ability,String appearance){
        public Part {
            Objects.requireNonNull(id);Objects.requireNonNull(label);Objects.requireNonNull(slot);Objects.requireNonNull(ability);Objects.requireNonNull(appearance);
            if(capacity<=0||capacity>CAPACITY||price<0||!Double.isFinite(amount)||amount<0)throw new IllegalArgumentException("Invalid part");
        }
    }
    public static final List<Part> CATALOG=List.of(
        new Part("arm_r1","Brazo de recuperación R1",Slot.ARM_RIGHT,4,90,Stat.WORK_SPEED,.20,Ability.NONE,"arm_r1"),
        new Part("arm_l1","Brazo de recuperación L1",Slot.ARM_LEFT,4,90,Stat.WORK_SPEED,.20,Ability.NONE,"arm_l1"),
        new Part("leg_r1","Pierna de asistencia R1",Slot.LEG_RIGHT,4,100,Stat.MOVE_SPEED,.12,Ability.NONE,"leg_r1"),
        new Part("eye_l1","Óptica de baja luz L1",Slot.EYES,3,75,null,0,Ability.LOW_LIGHT,"eye_l1"),
        new Part("dermal_1","Placas subdérmicas",Slot.SKIN,5,110,Stat.ARMOR,2,Ability.NONE,"")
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
        public double stat(Stat stat){return installed.values().stream().map(Cyberware::find).map(Optional::orElseThrow).filter(p->p.stat()==stat).mapToDouble(Part::amount).sum();}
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
            if(!has(Ability.LOW_LIGHT))return new Change(Result.NO_ABILITY,this);
            if(tick<0||tick<readyAt)return new Change(Result.COOLDOWN,this);
            return new Change(Result.OK,new Profile(installed,Math.addExact(tick,600),Math.incrementExact(revision)));
        }
    }
}
