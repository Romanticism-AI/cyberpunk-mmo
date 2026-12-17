package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;
/** Active district clock, persisted in batches; no progress when no admitted players. */
public final class DistrictClock {
    private static final UUID SYSTEM=new UUID(0,0);
    private final ResidentStore store;
    private int tick;
    public DistrictClock(ResidentStore store){this.store=store;tick=store.global("active_tick");}
    /** Only for a newly created ledger, before any service initializes it. */
    public void startAtOpening()throws IOException{
        if(tick!=0||store.global("economy_version")!=0||store.global("active_tick")!=0)
            throw new IOException("Opening clock requires a new ledger");
        if(!store.transact(SYSTEM,Map.of(),Map.of(),Map.of("active_tick",0),Map.of("active_tick",6000)))
            throw new IOException("Opening clock conflict");
        tick=6000;
    }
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
