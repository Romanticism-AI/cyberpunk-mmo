package dev.cyberspace.paper;
import java.util.*;
import dev.cyberspace.workshop.PaperDomainAccess;

/** Original and retail grades remain separate, but either can be consumed by a recipe. */
final class IndustrialMaterials {
    private IndustrialMaterials(){}
    static boolean take(ResidentStore s,UUID p,String family,int total,int advanced,int selected,Map<String,Integer> before,Map<String,Integer> after){
        List<String> keys=new ArrayList<>(List.of(family+"_retail",family));
        for(int tier=2;tier<=3;tier++)for(int grade=1;grade<=3;grade++){String key=family+"_t"+tier+"_g"+grade;keys.add(key+"_retail");keys.add(key);}
        int[] tiers=new int[keys.size()],grades=tiers.clone(),stock=tiers.clone();
        for(int i=0;i<keys.size();i++){tiers[i]=i<2?1:2+(i-2)/6;grades[i]=i<2?1:1+(i-2)/2%3;stock[i]=s.get(p,keys.get(i));}
        int[] take=PaperDomainAccess.industrialPlan(tiers,grades,stock,total,advanced,selected);
        if(take==null)return false;
        for(int i=0;i<keys.size();i++)if(take[i]>0){before.put(keys.get(i),stock[i]);after.put(keys.get(i),stock[i]-take[i]);}
        return true;
    }
    static boolean fits(ResidentEconomy e,UUID p,Map<String,Integer> before,Map<String,Integer> after){
        int slots=e.used(p);for(String key:before.keySet())slots+=e.slots(after.get(key))-e.slots(before.get(key));return slots<=e.capacity(p);
    }
}
