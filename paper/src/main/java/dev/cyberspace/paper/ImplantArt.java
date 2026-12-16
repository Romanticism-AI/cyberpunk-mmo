package dev.cyberspace.paper;
import java.util.*;
import dev.cyberspace.cyberware.Cyberware;

/** Cosmetic IDs are independent of the ledger catalog ordinals. */
final class ImplantArt {
    static int model(String id){return switch(id){
        case "arm_r1" -> 725001;
        case "leg_r1" -> 725002;
        case "eye_scrap" -> 725003;
        case "hands_civil" -> 725004;
        case "os_deck" -> 725005;
        case "arm_r2" -> 725006;
        case "leg_r2" -> 725007;
        case "hands_scrap" -> 725008;
        case "skeleton_mil" -> 725009;
        case "os_scrap" -> 725010;
        case "os_mil" -> 725011;
        case "circulatory_chem" -> 725012;
        default -> throw new IllegalArgumentException("Unsupported implant");
    };}
    record Mount(double side,double height,double forward,float scale,boolean head){}
    static Mount mount(String id){return switch(id){
        case "arm_r1","arm_r2" -> new Mount(.36,1.12,0,.64f,false);
        case "leg_r1","leg_r2" -> new Mount(.13,.44,0,.78f,false);
        case "eye_scrap" -> new Mount(.07,1.65,.25,.27f,true);
        case "hands_civil","hands_scrap" -> new Mount(.37,.87,.015,.27f,false);
        default -> null;
    };}
    static Map<Cyberware.Slot,String> exterior(Cyberware.Profile profile){
        Map<Cyberware.Slot,String> result=new EnumMap<>(Cyberware.Slot.class);
        profile.installed().forEach((slot,id)->{if(mount(id)!=null)result.put(slot,id);});
        return Map.copyOf(result);
    }
}
