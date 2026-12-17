package dev.cyberspace.paper;
import java.util.UUID;
/** Fixed impact area after a warning; cancelled on interruption or unload.
 * Native AI cannot apply a second, untelegraphed attack. */
final class MutantAttack {
    static final int WARNING=40,RECOVERY=60;
    static final double RADIUS=2.2,DAMAGE=4.0;
    record Point(double x,double y,double z){
        double horizontal(Point b){return Math.hypot(x-b.x,z-b.z);}
    }
    record Frame(Point centre,int remaining,boolean impact){}
    private int last=-1,due,ready;private Point centre;
    static boolean territory(int slot,Point home,Point p){
        return slot>=0&&slot<8&&Math.abs(home.y-p.y)<1.5&&home.horizontal(p)<=7
            &&(slot<4?p.x<92:p.x>=92);
    }
    static boolean inside(Frame f,Point p){return Math.abs(f.centre.y-p.y)<1.5&&f.centre.horizontal(p)<=RADIUS;}
    Frame tick(int tick,boolean active,Point actor,boolean enemyNear){
        if(tick<0||tick>Integer.MAX_VALUE-RECOVERY||!active||actor==null||last>=0&&(tick<last||tick-last>20)){
            centre=null;ready=tick>=0&&tick<=Integer.MAX_VALUE-RECOVERY?tick+RECOVERY:Integer.MAX_VALUE;last=tick;return null;
        }
        last=tick;
        if(centre!=null){
            if(centre.horizontal(actor)>.65||Math.abs(centre.y-actor.y)>.65){centre=null;ready=tick+RECOVERY;return null;}
            if(tick<due)return new Frame(centre,due-tick,false);
            Frame f=new Frame(centre,0,true);centre=null;ready=tick+RECOVERY;return f;
        }
        if(enemyNear&&tick>=ready){centre=actor;due=tick+WARNING;return new Frame(centre,WARNING,false);}
        return null;
    }
}
