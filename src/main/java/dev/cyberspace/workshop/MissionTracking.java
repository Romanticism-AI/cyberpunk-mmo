package dev.cyberspace.workshop;

import java.util.Optional;
import java.util.UUID;
import static dev.cyberspace.workshop.MissionJournal.*;

/** Navigation only; never grants permission, rewards or inventory. */
public final class MissionTracking {
    private MissionTracking(){}
    public record Pin(Kind kind,String identity){
        public Pin{if(kind==null||identity==null||identity.isBlank())throw new IllegalArgumentException("Invalid pin");}
        public Optional<Entry> resolve(MissionJournal journal){
            if(!journal.bound())return Optional.empty();
            return journal.find(kind).filter(e->MissionTracking.identity(e).map(identity::equals).orElse(false));
        }
    }
    private static Optional<String> identity(Entry e){
        if(!e.owned())return Optional.empty();
        try{
            if(e.kind()==Kind.MARKET||e.kind()==Kind.INCIDENT){
                var fields=e.token().split("-", -1);
                if(fields.length!=4||!fields[0].matches("c[0-9]+")||Long.parseLong(fields[3])<=0)return Optional.empty();
                return Optional.of(fields[0]+":"+fields[3]);
            }
            if(e.kind()==Kind.DELIVERY){
                if(e.token().length()<=36||e.token().charAt(36)!='-')return Optional.empty();
                return Optional.of(UUID.fromString(e.token().substring(0,36)).toString());
            }
            return Optional.of(UUID.fromString(e.token()).toString());
        }catch(IllegalArgumentException ex){return Optional.empty();}
    }
    public static Optional<Pin> pin(Entry e){return identity(e).map(id->new Pin(e.kind(),id));}
    public enum Direction { AHEAD, AHEAD_RIGHT, RIGHT, BEHIND_RIGHT, BEHIND, BEHIND_LEFT, LEFT, AHEAD_LEFT }
    public record Bearing(Direction direction,long blocks,int vertical,boolean near){}
    public static Bearing bearing(Entry e,double x,double y,double z,float yaw){
        double dx=e.x()+.5-x,dy=e.y()-y,dz=e.z()+.5-z;
        double distance=Math.sqrt(dx*dx+dy*dy+dz*dz);
        double angle=Math.toDegrees(Math.atan2(-dx,dz))-yaw;
        int sector=Math.floorMod((int)Math.floor((angle+22.5)/45.0),8);
        return new Bearing(Direction.values()[sector],Math.round(distance),(int)Math.round(dy),distance<=3.0);
    }
}
