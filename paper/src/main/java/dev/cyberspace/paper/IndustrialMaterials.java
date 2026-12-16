package dev.cyberspace.paper;
import java.util.*;
import dev.cyberspace.workshop.PaperDomainAccess;

/** Original and retail grades remain separate, but either can be consumed by a recipe. */
final class IndustrialMaterials {
    private IndustrialMaterials(){}
    static List<String> keys(String family){
        if(!family.equals("scrap")&&!family.equals("component"))throw new IllegalArgumentException("Material family");
        List<String> keys=new ArrayList<>(List.of(family+"_retail",family));
        for(int tier=2;tier<=3;tier++)for(int grade=1;grade<=3;grade++){String key=family+"_t"+tier+"_g"+grade;keys.add(key+"_retail");keys.add(key);}
        return List.copyOf(keys);
    }
    static boolean explicit(ResidentStore s,UUID p,String family,int total,int advanced,int selected,Map<String,Integer> input,Map<String,Integer> before,Map<String,Integer> after){
        List<String> keys=keys(family);long quantity=0,advancedQty=0,selectedQty=0;
        for(int i=0;i<keys.size();i++){
            String key=keys.get(i);int n=input.getOrDefault(key,0),held=s.get(p,key);
            if(n<0||n>held)return false;
            quantity+=n;if(i>=2)advancedQty+=n;if(i>=2&&1+(i-2)/2%3>=2)selectedQty+=n;
            if(n>0){before.put(key,held);after.put(key,held-n);}
        }
        return quantity==total&&advancedQty>=advanced&&selectedQty>=selected;
    }
    static boolean take(ResidentStore s,UUID p,String family,int total,int advanced,int selected,Map<String,Integer> before,Map<String,Integer> after){
        List<String> keys=keys(family);
        int[] tiers=new int[keys.size()],grades=tiers.clone(),stock=tiers.clone();
        for(int i=0;i<keys.size();i++){tiers[i]=i<2?1:2+(i-2)/6;grades[i]=i<2?1:1+(i-2)/2%3;stock[i]=s.get(p,keys.get(i));}
        int[] take=PaperDomainAccess.industrialPlan(tiers,grades,stock,total,advanced,selected);
        if(take==null)return false;
        for(int i=0;i<keys.size();i++)if(take[i]>0){before.put(keys.get(i),stock[i]);after.put(keys.get(i),stock[i]-take[i]);}
        return true;
    }
    /** Upgrade only already selected advanced inputs, within their family and tier.
     * Never substitutes a lower grade or changes the recipe's quantity. */
    static void premium(ResidentStore s,UUID p,Map<String,Integer> before,Map<String,Integer> after){
        for(String family:List.of("scrap","component"))for(int tier=2;tier<=3;tier++)
            for(int grade=1;grade<3;grade++)for(String provenance:List.of("_retail","")){
                String key=family+"_t"+tier+"_g"+grade+provenance;
                int held=s.get(p,key),used=held-after.getOrDefault(key,held);
                if(used<=0)continue;
                for(int better=3;better>grade&&used>0;better--)for(String origin:List.of("_retail","")){
                    String high=family+"_t"+tier+"_g"+better+origin;
                    int n=s.get(p,high),remaining=after.getOrDefault(high,n),swap=Math.min(used,remaining);
                    if(swap<=0)continue;
                    before.put(high,n);after.put(high,remaining-swap);
                    after.put(key,after.get(key)+swap);used-=swap;
                }
            }
    }
    static boolean fits(ResidentEconomy e,UUID p,Map<String,Integer> before,Map<String,Integer> after){
        int slots=e.used(p);for(String key:before.keySet())slots+=e.slots(after.get(key))-e.slots(before.get(key));return slots<=e.capacity(p);
    }
}
