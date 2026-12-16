package dev.cyberspace.paper;
import java.util.*;
/** Deterministic fictional encounter, with interruptible warning and finite magazine.
 * State is transient: an unloaded opponent retains its ledger health, not a target lock. */
final class InterventionTactics {
    enum Profile { ENFORCER(2.6,30,35,3,0,0),PULSE(8,40,45,3.5,3,70);
        final double range,damage;final int warning,recovery,capacity,reload;
        Profile(double range,int warning,int recovery,double damage,int capacity,int reload){this.range=range;this.warning=warning;this.recovery=recovery;this.damage=damage;this.capacity=capacity;this.reload=reload;}
    }
    enum Phase { CHASE, WARNING, RECOVER, RELOAD }
    record Frame(Phase phase,boolean strike,boolean move,int remaining){}
    private final Profile profile;
    private Phase phase=Phase.CHASE;private int due,magazine,last=-1;
    InterventionTactics(Profile profile){this.profile=Objects.requireNonNull(profile);magazine=profile.capacity;}
    int magazine(){return magazine;}
    Frame tick(int tick,boolean eligible,boolean visible,double distance){
        if(tick<0||tick>Integer.MAX_VALUE-100||tick<last||!eligible||!Double.isFinite(distance)||distance<0){
            // Never complete a warning after a discontinuity; no free reload.
            phase=Phase.CHASE;due=0;last=tick;return new Frame(phase,false,false,0);
        }
        if(last>=0&&tick-last>20){phase=Phase.CHASE;due=0;}
        last=tick;
        boolean reachable=visible&&distance<=profile.range;
        if(phase==Phase.RECOVER&&tick>=due)phase=Phase.CHASE;
        if(phase==Phase.RELOAD&&tick>=due){magazine=profile.capacity;phase=Phase.CHASE;}
        if(phase==Phase.WARNING&&tick>=due){
            if(profile.capacity>0)magazine--;
            phase=Phase.RECOVER;due=tick+profile.recovery;
            return new Frame(phase,reachable,false,profile.recovery);
        }
        if(phase==Phase.CHASE){
            if(profile.capacity>0&&magazine==0){phase=Phase.RELOAD;due=tick+profile.reload;}
            else if(reachable){phase=Phase.WARNING;due=tick+profile.warning;}
        }
        return new Frame(phase,false,phase==Phase.CHASE,Math.max(0,due-tick));
    }
}
