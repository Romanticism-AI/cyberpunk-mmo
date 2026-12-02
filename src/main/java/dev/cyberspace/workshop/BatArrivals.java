package dev.cyberspace.workshop;
import java.util.Arrays;
import java.util.PriorityQueue;
/** Independent 40s vacancy clocks and finite six-animal colony. */
final class BatArrivals {
    static final int CAP=6,REPLACEMENT=800;
    private final PriorityQueue<Long> pending=new PriorityQueue<>();
    void lost(long now){if(pending.size()<CAP)pending.add(now+REPLACEMENT);}
    boolean canArrive(int living,long now){int free=CAP-living;if(free<=0)return false;return free>pending.size()||!pending.isEmpty()&&pending.peek()<=now;}
    void arrived(int prior,long now){if(!canArrive(prior,now))throw new IllegalStateException("bat arrival unavailable");if(CAP-prior<=pending.size())pending.remove();}
    long[] save(){return pending.stream().mapToLong(Long::longValue).sorted().toArray();}
    void load(long[] values,int living,long now){pending.clear();Arrays.stream(values).sorted().limit(Math.max(0,CAP-living)).forEach(t->pending.add(Math.clamp(t,0,now+REPLACEMENT)));}
}
