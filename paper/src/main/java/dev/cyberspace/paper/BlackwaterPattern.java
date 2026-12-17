package dev.cyberspace.paper;
import java.util.*;
/** Stationary industrial organism. Warnings specify a fixed impact area;
 * participants may dodge, use cover, or leave the arena. No target chasing. */
final class BlackwaterPattern {
    enum Attack { SWEEP, SPORE }
    record Point(double x,double z){}
    record Frame(Attack attack,Point centre,int remaining,boolean impact){}
    private int last=-1,due,ready,sequence;private Attack attack;private Point centre;
    static double radius(Attack a){return a==Attack.SWEEP?3.2:2.3;}
    static double damage(Attack a){return a==Attack.SWEEP?5:4;}
    Frame tick(int tick,boolean eligible,boolean enraged,Point home,Point target){
        if(tick<0||tick>Integer.MAX_VALUE-150||tick<last||!eligible||target==null||last>=0&&tick-last>20){
            attack=null;centre=null;ready=tick+30;last=tick;return null;
        }
        last=tick;
        if(attack!=null){
            if(tick<due)return new Frame(attack,centre,due-tick,false);
            Frame f=new Frame(attack,centre,0,true);attack=null;centre=null;ready=tick+(enraged?35:60);return f;
        }
        if(tick<ready)return null;
        attack=(sequence++%2==0)?Attack.SPORE:Attack.SWEEP;
        centre=attack==Attack.SWEEP?home:target;
        due=tick+(enraged?30:45);
        return new Frame(attack,centre,due-tick,false);
    }
    static boolean inside(Frame f,double x,double z){return f!=null&&Math.hypot(x-f.centre.x,z-f.centre.z)<=radius(f.attack);}
}
