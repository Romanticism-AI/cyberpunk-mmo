package dev.cyberspace.paper;
import java.util.UUID;
import dev.cyberspace.core.TechnologyRules;

/** Session-only lock. Requires repeated current line-of-sight observations. */
public record NeuralLock(UUID target,int acquired,int seen) {
    public static NeuralLock observe(NeuralLock old,UUID target,int tick){
        if(target==null||tick<0)return null;
        return old==null||!target.equals(old.target)||tick<old.seen||tick-old.seen>TechnologyRules.LOCK_GRACE?new NeuralLock(target,tick,tick):new NeuralLock(target,old.acquired,tick);
    }
    public boolean ready(UUID target,int tick){return ready(target,tick,false);}
    public boolean ready(UUID target,int tick,boolean trained){return this.target.equals(target)&&TechnologyRules.locked(tick,acquired,seen,trained);}
}
