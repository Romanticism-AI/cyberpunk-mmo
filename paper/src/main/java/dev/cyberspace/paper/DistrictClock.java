package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;
/** Active district clock, persisted in batches; no progress when no admitted players. */
public final class DistrictClock {
    private static final UUID SYSTEM=new UUID(0,0);
    private final ResidentStore store;
    private int tick;
    public DistrictClock(ResidentStore store){this.store=store;tick=store.global("active_tick");}
    public int tick(){return tick;}
    public int day(){return tick/24000;}
    public int hour(){return (tick%24000)*24/24000;}
    public boolean workHours(){return hour()>=6&&hour()<18;}
    public void advance(int ticks)throws IOException{
        if(ticks<=0||ticks>1200)throw new IllegalArgumentException("tick interval");
        tick=Math.addExact(tick,ticks);
        if(tick/1200!=store.global("active_tick")/1200)flush();
    }
    public void flush()throws IOException{
        int saved=store.global("active_tick");
        if(tick<saved)throw new IOException("Clock regression");
        if(tick!=saved&&!store.transact(SYSTEM,Map.of(),Map.of(),Map.of("active_tick",saved),Map.of("active_tick",tick)))throw new IOException("Clock conflict");
    }
}
