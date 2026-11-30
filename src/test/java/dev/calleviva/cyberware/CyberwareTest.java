package dev.calleviva.cyberware;
import java.util.*;
public final class CyberwareTest {
    private static int checks;
    private static void check(boolean value,String name){if(!value)throw new AssertionError(name);checks++;}
    public static void main(String[] args){
        var p=Cyberware.Profile.empty();
        check(p.used()==0&&p.appearance().isEmpty(),"neutral");
        check(p.install("unknown").result()==Cyberware.Result.UNKNOWN,"unknown");
        var arm=p.install("arm_r1");check(arm.result()==Cyberware.Result.OK&&arm.profile().used()==4,"arm");
        p=arm.profile();check(p.install("arm_r1").result()==Cyberware.Result.OCCUPIED,"slot conflict");
        check(p.stat(Cyberware.Stat.WORK_SPEED)==.20,"arm stat");
        check(p.appearance().get(Cyberware.Slot.ARM_RIGHT).equals("arm_r1"),"public visual");
        var q=p.install("leg_r1").profile();check(q.used()==8&&q.stat(Cyberware.Stat.MOVE_SPEED)==.12,"leg");
        check(q.install("eye_l1").result()==Cyberware.Result.CAPACITY,"capacity");
        check(q.remove(Cyberware.Slot.LEG_LEFT).result()==Cyberware.Result.MISSING,"missing");
        check(q.activate(0).result()==Cyberware.Result.NO_ABILITY,"no ability");
        q=q.remove(Cyberware.Slot.LEG_RIGHT).profile().install("eye_l1").profile();
        check(q.used()==7&&q.has(Cyberware.Ability.LOW_LIGHT),"eye");
        var activated=q.activate(100);check(activated.result()==Cyberware.Result.OK&&activated.profile().readyAt()==700,"activation");
        q=activated.profile();check(q.activate(699).result()==Cyberware.Result.COOLDOWN,"cooldown");
        check(q.activate(700).result()==Cyberware.Result.OK,"boundary");
        q=q.remove(Cyberware.Slot.EYES).profile().install("eye_l1").profile();
        check(q.activate(200).result()==Cyberware.Result.COOLDOWN,"no reinstall exploit");
        check(q.remove(Cyberware.Slot.ARM_RIGHT).profile().stat(Cyberware.Stat.WORK_SPEED)==0,"remove");
        check(p.installed().size()==1,"immutable");
        try{p.installed().clear();throw new AssertionError("mutable");}catch(UnsupportedOperationException ok){checks++;}
        try{new Cyberware.Profile(Map.of(Cyberware.Slot.EYES,"arm_r1"),0,0);throw new AssertionError("wrong slot");}catch(IllegalArgumentException ok){checks++;}
        try{new Cyberware.Profile(Map.of(Cyberware.Slot.EYES,"eye_l1",Cyberware.Slot.ARM_RIGHT,"arm_r1",Cyberware.Slot.LEG_RIGHT,"leg_r1"),0,0);throw new AssertionError("over capacity");}catch(IllegalArgumentException ok){checks++;}
        System.out.println("CV_CORE_PASS cyberware checks="+checks);
    }
}
