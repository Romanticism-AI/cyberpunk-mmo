package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;
/** Fixed, shared encounter; all durable progress belongs to the containment serial.
 * No additional loot generation, no reset of health on unload. */
final class BlackwaterBoss {
    static final int HP2=240,VALVE_WINDOW=240;
    static final int[] HOME={116,50,117},NORTH={113,50,113},SOUTH={119,50,120};
    enum Valve { NORTH,SOUTH }
    record State(int serial,int hp,int unlock,int valve,int valveDue){}
    private final ResidentStore s;private final ContainmentOperation operation;
    BlackwaterBoss(ResidentStore s,ContainmentOperation operation){this.s=s;this.operation=operation;}
    State state(){return new State(s.global("bw_boss_active"),s.global("bw_boss_hp"),s.global("bw_boss_unlock"),s.global("bw_valve_side"),s.global("bw_valve_due"));}
    static boolean defeated(ResidentStore s,int serial){return serial>0&&s.global("bw_boss_active")==serial&&s.global("bw_boss_hp")==0&&s.global("bw_boss_unlock")==2;}
    static boolean arena(double x,double y,double z){return x>=111&&x<121&&y>=50&&y<55&&z>=113&&z<121;}
    boolean running(int tick){var q=operation.state();var b=state();return q.due()>tick&&q.serial()==b.serial&&b.serial>0&&b.hp>0;}
    static int floor(int unlock){return unlock==0?160:unlock==1?80:0;}
    static boolean shield(State b){return b.hp>0&&b.unlock<2&&b.hp==floor(b.unlock);}
    static String status(ResidentStore s,int serial,int tick){
        int hp=s.global("bw_boss_hp"),unlock=s.global("bw_boss_unlock");
        if(s.global("bw_boss_active")!=serial||serial==0)return "Núcleo inactivo";
        if(defeated(s,serial))return "Núcleo neutralizado";
        return "Núcleo "+hp/2.0+" VIT"+(hp==floor(unlock)?" · blindado":"");
    }
    boolean activate(UUID p,ContainmentOperation.State expected,int tick)throws IOException{
        synchronized(s){
            var q=operation.state();var b=state();
            if(!q.equals(expected)||!operation.permitted(p)||tick<0||q.due()<=tick||ContainmentOperation.west(q.mask())<2||ContainmentOperation.east(q.mask())<2||operation.contributors(q)<2||b.serial!=0)return false;
            return s.transact(p,Map.of(),Map.of(),Map.of("bw_boss_active",0,"bw_boss_hp",0,"containment_serial",q.serial(),"containment_due",q.due()),Map.of("bw_boss_active",q.serial(),"bw_boss_hp",HP2));
        }
    }
    int hit(UUID p,int serial,int damage2,int tick,boolean teamPresent,dev.cyberspace.core.CombatRules.Family family)throws IOException{
        synchronized(s){
            State b=state();if(!running(tick)||!operation.permitted(p)||b.serial!=serial||damage2<=0||family==null||!teamPresent||shield(b))return -1;
            int hp=Math.max(floor(b.unlock),b.hp-Math.min(b.hp,damage2));
            if(hp==b.hp)return -1;
            Map<String,Integer> before=new HashMap<>(),after=new HashMap<>();BlackwaterRewards.contribute(s,p,serial,b.hp-hp,before,after);BlackwaterRewards.damageFamily(s,p,serial,family,b.hp-hp,before,after);
            return s.transact(p,before,after,Map.of("bw_boss_active",b.serial,"bw_boss_hp",b.hp,"bw_boss_unlock",b.unlock),Map.of("bw_boss_hp",hp))?hp:-1;
        }
    }
    /** First valve records a serial-bound owner token. Second valve requires a
     * different account and opposite valve within 12 active seconds. */
    boolean valve(UUID p,Valve side,State expected,int tick)throws IOException{
        synchronized(s){
            State b=state();if(side==null||!b.equals(expected)||!running(tick)||!operation.permitted(p)||!shield(b)||tick<0||tick>Integer.MAX_VALUE-VALVE_WINDOW)return false;
            int mark=side.ordinal()+1,token=b.unlock+1;
            // Store an account-local serial and stage instead of a UUID in global ints.
            boolean window=b.valve!=0&&tick<b.valveDue;
            if(window){
                if(mark==b.valve||s.get(p,"bw_valve_serial")==b.serial&&s.get(p,"bw_valve_stage")==token&&s.get(p,"bw_valve_owner_due")==b.valveDue)return false;
                UUID first=s.accountsWith("bw_valve_owner_due").stream().filter(id->s.get(id,"bw_valve_serial")==b.serial&&s.get(id,"bw_valve_stage")==token&&s.get(id,"bw_valve_owner_due")==b.valveDue).findFirst().orElse(null);
                if(first==null||first.equals(p))return false;
                Map<String,Integer> pb=new HashMap<>(),pa=new HashMap<>(),fb=new HashMap<>(),fa=new HashMap<>();
                BlackwaterRewards.contribute(s,p,b.serial,BlackwaterRewards.VALVE_POINTS,pb,pa);
                BlackwaterRewards.contribute(s,first,b.serial,BlackwaterRewards.VALVE_POINTS,fb,fa);
                return s.transactPair(p,pb,pa,first,fb,fa,Map.of("bw_boss_active",b.serial,"bw_boss_unlock",b.unlock,"bw_valve_side",b.valve,"bw_valve_due",b.valveDue),Map.of("bw_boss_unlock",b.unlock+1,"bw_valve_side",0,"bw_valve_due",0));
            }
            return s.transact(p,Map.of(),Map.of("bw_valve_serial",b.serial,"bw_valve_stage",token,"bw_valve_owner_due",tick+VALVE_WINDOW),Map.of("bw_boss_active",b.serial,"bw_boss_unlock",b.unlock,"bw_valve_side",b.valve,"bw_valve_due",b.valveDue),Map.of("bw_valve_side",mark,"bw_valve_due",tick+VALVE_WINDOW));
        }
    }
}
