package dev.cyberspace.paper;
import java.util.*;
/** Fixed nominal combat experience, allocated by actual effective damage.
 * Gathering remains a separate profession action. */
final class HuntParticipation{
    static int practice(Wildlife.Species species,int damage2){
        if(damage2<=0||damage2>species.hp2||4L*damage2<species.hp2)return 0;
        int pool=species==Wildlife.Species.BAT?4:16;
        return pool*damage2/species.hp2;
    }
    static UUID claim(Map<UUID,Integer> points){
        return points.entrySet().stream().sorted(Map.Entry.<UUID,Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey())).map(Map.Entry::getKey).findFirst().orElseThrow();
    }
    private HuntParticipation(){}
}
