package dev.cyberspace.paper;
import dev.cyberspace.core.CombatRules.*;
import dev.cyberspace.core.WeaponProgression;
import dev.cyberspace.workshop.PaperDomainAccess;
import java.io.IOException;
import java.util.*;

/** One permanent module on a specific owned chassis; logical state survives
 * transfer. No independent copy of an upgraded item or free retrofit. */
public final class EquipmentTuning{
    public enum Module{
        RECOVERY("Recuperador cinético",Technology.POWER,3,3,2,2,"-3 esfuerzo; +4 ticks"),
        REGULATOR("Regulador de ciclo",Technology.POWER,6,5,3,3,"+3 esfuerzo; -4 ticks"),
        CAPACITOR("Condensador de pulso",Technology.TECH,4,4,3,3,"+3 esfuerzo; -4 ticks carga"),
        BUFFER("Acumulador aislado",Technology.TECH,8,6,4,4,"-3 esfuerzo; +6 ticks carga"),
        COPROCESSOR("Coprocesador neural",Technology.SMART,3,5,3,3,"-4 ticks; 2 RAM"),
        INTERFACE("Interfaz de bajo consumo",Technology.SMART,7,7,4,4,"-2 esfuerzo; +4 ticks");
        public final String label,description;public final Technology technology;public final int scrap,electronics,rank,minTier;
        Module(String label,Technology tech,int ch,int el,int rank,int minTier,String description){this.label=label;technology=tech;scrap=ch;electronics=el;this.rank=rank;this.minTier=minTier;this.description=description;}
    }
    private final ResidentStore s;private final ResidentEconomy e;private final StreetEquipment gear;
    public EquipmentTuning(ResidentStore s,ResidentEconomy e,StreetEquipment gear){this.s=s;this.e=e;this.gear=gear;}
    static String tierKey(Weapon w){return "tier_"+w.id;}
    static String moduleKey(Weapon w){return "module_"+w.id;}
    static int tier(ResidentStore s,UUID p,Weapon w){return WeaponProgression.validated(w,s.get(p,tierKey(w))).number;}
    static Module module(ResidentStore s,UUID p,Weapon w){
        if(w==null)return null;
        int n=s.get(p,moduleKey(w));if(n<1||n>Module.values().length)return null;
        Module m=Module.values()[n-1];int t=tier(s,p,w);
        return m.technology==w.technology()&&WeaponProgression.socket(w,t)&&t>=m.minTier?m:null;
    }
    public int tier(UUID p,Weapon w){return tier(s,p,w);}
    public Module module(UUID p,Weapon w){return module(s,p,w);}
    public static int stamina(Module m,int base){return m==Module.RECOVERY||m==Module.BUFFER?Math.max(5,base-3):m==Module.CAPACITOR||m==Module.REGULATOR?base+3:m==Module.INTERFACE?Math.max(5,base-2):base;}
    public static int interval(Module m,int base){return m==Module.RECOVERY||m==Module.INTERFACE?base+4:m==Module.COPROCESSOR||m==Module.REGULATOR?Math.max(10,base-4):base;}
    public static int charge(Module m,int base){return m==Module.CAPACITOR?Math.max(8,base-4):m==Module.BUFFER?base+6:base;}
    public static int ram(Module m){return m==Module.COPROCESSOR?2:1;}
    private boolean bench(UUID p,Weapon w,int tick){
        return w!=null&&gear.owns(p,w)&&e.intro(p)==ResidentEconomy.CLAIMED&&e.career(p)==ResidentEconomy.Career.MECHANIC&&gear.equipped(p)!=w&&gear.storedMagazine(p,w)==0&&tick>=gear.ready(p)&&s.global("gear_reserved")==0&&s.global("mechanic_reserved")==0;
    }
    public int familiarity(UUID p,Weapon w){return s.get(p,"mastery_"+w.family.name());}
    public record Upgrade(UUID player,Weapon weapon,int oldTier,int targetTier,int rawTier,int scrap,int electronics){}
    public Upgrade upgradeQuote(UUID p,Weapon w,int tick){
        synchronized(s){
            if(!bench(p,w,tick))return null;int old=tier(p,w),target=old+1;
            if(!WeaponProgression.mayUpgrade(w,old,PaperDomainAccess.level(e.xp(p)),e.rank(p),gear.blueprint(p,w),familiarity(p,w)))return null;
            int ch=WeaponProgression.upgradeScrap(w),el=WeaponProgression.upgradeElectronics(w);
            if(!materials(p,ch,el,target,new HashMap<>(),new HashMap<>()))return null;
            return new Upgrade(p,w,old,target,s.get(p,tierKey(w)),ch,el);
        }
    }
    private boolean materials(UUID p,int ch,int el,int tier,Map<String,Integer> b,Map<String,Integer> a){
        return IndustrialMaterials.take(s,p,"scrap",ch,Math.min(ch,2*Math.max(0,tier-2)),0,b,a)&&IndustrialMaterials.take(s,p,"component",el,Math.min(el,Math.max(0,tier-1)),tier>=4?1:0,b,a);
    }
    public boolean upgrade(UUID p,Upgrade q,int tick)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(upgradeQuote(p,q.weapon,tick)))return false;
            Map<String,Integer> b=new HashMap<>(),a=new HashMap<>();
            if(!materials(p,q.scrap,q.electronics,q.targetTier,b,a))return false;
            b.put(tierKey(q.weapon),q.rawTier);a.put(tierKey(q.weapon),q.targetTier);
            return s.transact(p,b,a,Map.of(),Map.of());
        }
    }
    public record Installation(UUID player,Weapon weapon,Module module,int rawTier){}
    public Installation moduleQuote(UUID p,Weapon w,Module m,int tick){
        synchronized(s){
            if(m==null||!bench(p,w,tick)||w.technology()!=m.technology||e.rank(p)<m.rank||tier(p,w)<m.minTier||!WeaponProgression.socket(w,tier(p,w))||s.get(p,moduleKey(w))!=0||!materials(p,m.scrap,m.electronics,m.minTier,new HashMap<>(),new HashMap<>()))return null;
            return new Installation(p,w,m,s.get(p,tierKey(w)));
        }
    }
    public boolean install(UUID p,Installation q,int tick)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(moduleQuote(p,q.weapon,q.module,tick)))return false;
            Map<String,Integer> b=new HashMap<>(),a=new HashMap<>();
            if(!materials(p,q.module.scrap,q.module.electronics,q.module.minTier,b,a))return false;
            b.put(moduleKey(q.weapon),0);a.put(moduleKey(q.weapon),q.module.ordinal()+1);
            return s.transact(p,b,a,Map.of(),Map.of());
        }
    }
}
