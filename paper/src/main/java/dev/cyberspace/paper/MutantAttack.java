package dev.cyberspace.paper;
import java.util.UUID;
/** Fixed impact area after a warning; cancelled on interruption or unload.
 * Native AI cannot apply a second, untelegraphed attack. */
final class MutantAttack {
    static final int WARNING=40,RECOVERY=60;
    static final double RADIUS=2.2,DAMAGE=4.0;
    enum Kind {
        BITE(2,2.2,4,40,60,"Mordedor"),SPORE(5,1.8,3,60,80,"Portaesporas");
        final double trigger,radius,damage;final int warning,recovery;final String label;
        Kind(double trigger,double radius,double damage,int warning,int recovery,String label){this.trigger=trigger;this.radius=radius;this.damage=damage;this.warning=warning;this.recovery=recovery;this.label=label;}
    }
    static Kind kind(int slot){if(slot<0||slot>=8)throw new IllegalArgumentException("slot");return slot<4?Kind.BITE:Kind.SPORE;}
    record Point(double x,double y,double z){
        double horizontal(Point b){return Math.hypot(x-b.x,z-b.z);}
    }
    record Frame(Kind kind,Point centre,int remaining,boolean impact){}
    private int last=-1,due,ready;private Point centre,origin;
    private final Kind kind;
    MutantAttack(){this(Kind.BITE);}
    MutantAttack(Kind kind){this.kind=java.util.Objects.requireNonNull(kind);}
    static boolean territory(int slot,Point home,Point p){
        return slot>=0&&slot<8&&Math.abs(home.y-p.y)<1.5&&home.horizontal(p)<=7
            &&(slot<4?p.x<92:p.x>=92);
    }
    static boolean inside(Frame f,Point p){return Math.abs(f.centre.y-p.y)<1.5&&f.centre.horizontal(p)<=f.kind.radius;}
    Frame tick(int tick,boolean active,Point actor,Point enemy){
        if(tick<0||tick>Integer.MAX_VALUE-kind.recovery||!active||actor==null||last>=0&&(tick<last||tick-last>20)){
            centre=null;origin=null;ready=tick>=0&&tick<=Integer.MAX_VALUE-kind.recovery?tick+kind.recovery:Integer.MAX_VALUE;last=tick;return null;
        }
        last=tick;
        if(centre!=null){
            if(origin.horizontal(actor)>.65||Math.abs(origin.y-actor.y)>.65){centre=null;origin=null;ready=tick+kind.recovery;return null;}
            if(tick<due)return new Frame(kind,centre,due-tick,false);
            Frame f=new Frame(kind,centre,0,true);centre=null;origin=null;ready=tick+kind.recovery;return f;
        }
        if(enemy!=null&&Math.abs(enemy.y-actor.y)<1.5&&enemy.horizontal(actor)<=kind.trigger&&tick>=ready){origin=actor;centre=kind==Kind.BITE?actor:enemy;due=tick+kind.warning;return new Frame(kind,centre,kind.warning,false);}
        return null;
    }
}
