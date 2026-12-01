package dev.cyberspace.workshop;
import java.util.List;
import java.util.UUID;
import static dev.cyberspace.workshop.MissionJournal.*;
import static dev.cyberspace.workshop.MissionTracking.*;

public final class MissionTrackingTest{
    static void check(boolean yes,String message){if(!yes)throw new AssertionError(message);}
    static Entry row(Kind k,State s,String token,Target target,int x,int y,int z){return new Entry(k,s,token,1,1,1,1,4,2,100,target,x,y,z);}
    static MissionJournal journal(Entry e){return new MissionJournal(true,1,0,List.of(e));}
    public static void main(String[] args){
        var a=row(Kind.MARKET,State.COLLECTING,"c1-3-3-30000",Target.MARKET_BIN,36,65,80);
        var p=pin(a).orElseThrow();
        var b=row(Kind.MARKET,State.READY,"c1-0-3-30000",Target.NELA,42,65,76);
        check(p.resolve(journal(b)).orElseThrow().target()==Target.NELA,"Same assignment changes destination");
        check(p.resolve(journal(row(Kind.MARKET,State.COLLECTING,"c1-1-1-40000",Target.MARKET_BIN,36,65,80))).isEmpty(),"New reservation is not tracked");
        check(p.resolve(journal(row(Kind.MARKET,State.AVAILABLE,"c1-1-0-0",Target.NELA,42,65,76))).isEmpty(),"Unowned offer cannot be tracked");
        check(p.resolve(MissionJournal.absent()).isEmpty(),"No tracking across world reset");
        var id=UUID.randomUUID().toString();
        var lot=pin(row(Kind.DELIVERY,State.RESERVED,id+"-RESERVED",Target.NELA,42,65,76)).orElseThrow();
        check(lot.resolve(journal(row(Kind.DELIVERY,State.IN_TRANSIT,id+"-PICKED_UP",Target.TARO,43,65,111))).isPresent(),"Cargo transitions retain identity");
        check(lot.resolve(journal(row(Kind.DELIVERY,State.RESERVED,UUID.randomUUID()+"-RESERVED",Target.NELA,42,65,76))).isEmpty(),"Different lot rejected");
        check(bearing(a,36.5,65,70.5,0).direction()==Direction.AHEAD,"South ahead at yaw zero");
        check(bearing(a,46.5,65,80.5,0).direction()==Direction.RIGHT,"West right facing south");
        check(bearing(a,26.5,65,80.5,0).direction()==Direction.LEFT,"East left facing south");
        check(bearing(a,36.5,65,90.5,0).direction()==Direction.BEHIND,"North behind");
        check(bearing(a,46.5,65,80.5,90).direction()==Direction.AHEAD,"Yaw rotation");
        check(bearing(a,36.5,61,80.5,0).vertical()==4&&!bearing(a,36.5,61,80.5,0).near(),"Vertical separation");
        check(bearing(a,36.5,65,80.5,0).near(),"Arrival radius");
        System.out.println("Mission tracking: 13 checks passed");
    }
}
