package dev.cyberspace.paper;
import java.util.*;
import java.util.regex.*;
/** Workshop finish is independent of the technological chassis tier.
 * Only actual consumed advanced material grades contribute. */
final class WeaponCraftQuality {
    enum Finish {
        STANDARD("Estándar",0),SELECTED("Seleccionado",1),SUPERIOR("Superior",2);
        final String label;final int saving;
        Finish(String label,int saving){this.label=label;this.saving=saving;}
    }
    private static final Pattern MATERIAL=Pattern.compile("(scrap|component)_t([23])_g([123])(?:_retail)?");
    static Finish saved(int raw){return raw>=1&&raw<=3?Finish.values()[raw-1]:Finish.STANDARD;}
    static Finish calculate(Map<String,Integer> inputs,int tier,int mechanicRank){
        if(tier<2||mechanicRank<3)return Finish.STANDARD;
        long count=0,points=0;
        for(var row:inputs.entrySet()){
            var m=MATERIAL.matcher(row.getKey());if(!m.matches()||row.getValue()<=0)continue;
            count+=row.getValue();points+=(long)Integer.parseInt(m.group(3))*row.getValue();
        }
        if(count<2)return Finish.STANDARD;
        if(mechanicRank>=5&&2*points>=5*count)return Finish.SUPERIOR;
        return 2*points>=3*count?Finish.SELECTED:Finish.STANDARD;
    }
    static int effort(Finish finish,int base){return Math.max(5,base-finish.saving);}
    private WeaponCraftQuality(){}
}
