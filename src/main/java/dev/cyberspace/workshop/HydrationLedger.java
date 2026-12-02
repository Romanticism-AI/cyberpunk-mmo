package dev.cyberspace.workshop;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;

/** Individual survival state: online active seconds only; no death or logout reset. */
final class HydrationLedger {
    static final int MAX=20, WATER=8, RELIEF=6, LIMIT=45;
    record State(int water,int exertion,long reliefDay){
        State{if(water<0||water>MAX||exertion<0||exertion>=LIMIT||reliefDay< -1)throw new IllegalArgumentException("Invalid hydration");}
    }
    private final Map<UUID,State> states=new HashMap<>();
    State state(UUID id){return states.getOrDefault(id,new State(MAX,0,-1));}
    int water(UUID id){return state(id).water();}
    boolean tick(UUID id,boolean sprint){
        var s=state(id);int x=s.exertion()+(sprint?3:1),w=s.water();
        if(x>=LIMIT){x-=LIMIT;w=Math.max(0,w-1);}
        var next=new State(w,x,s.reliefDay());states.put(id,next);return w!=s.water();
    }
    void dirtyDrink(UUID id,boolean sick){var s=state(id);states.put(id,new State(Math.max(0,Math.min(MAX,s.water()+(sick?-1:3))),0,s.reliefDay()));}
    boolean drink(UUID id,int amount){
        var s=state(id);if(amount<=0||s.water()==MAX)return false;
        states.put(id,new State(Math.min(MAX,s.water()+amount),0,s.reliefDay()));return true;
    }
    boolean canRelief(UUID id,long day){return state(id).reliefDay()!=day;}
    boolean relief(UUID id,long day){
        if(!canRelief(id,day))return false;var s=state(id);
        states.put(id,new State(s.water(),s.exertion(),day));return true;
    }
    CompoundTag save(){
        var root=new CompoundTag();states.forEach((id,s)->{var r=new CompoundTag();r.putInt("Water",s.water());r.putInt("Exertion",s.exertion());r.putLong("ReliefDay",s.reliefDay());root.put(id.toString(),r);});return root;
    }
    void load(CompoundTag root,long day){
        states.clear();for(String key:root.getAllKeys())try{var r=root.getCompound(key);var s=new State(r.getInt("Water"),r.getInt("Exertion"),r.getLong("ReliefDay"));if(s.reliefDay()<=day)states.put(UUID.fromString(key),s);}catch(IllegalArgumentException ignored){}
    }
}
