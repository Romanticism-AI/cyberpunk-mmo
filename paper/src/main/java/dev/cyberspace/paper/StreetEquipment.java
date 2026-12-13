package dev.cyberspace.paper;

import dev.cyberspace.core.CombatRules;
import dev.cyberspace.core.CombatRules.Weapon;
import dev.cyberspace.core.WeaponProgression;
import dev.cyberspace.workshop.PaperDomainAccess;
import java.io.IOException;
import java.util.*;

/** Fictional game equipment. No vanilla item is authority; ownership, chamber,
 * stamina, cooldowns and commissioning all persist in the resident snapshot. */
public final class StreetEquipment {
    public static final List<Weapon> AVAILABLE=List.of(Weapon.BATON,Weapon.CUTTER,Weapon.SIDEARM);
    private final ResidentStore s;private final ResidentEconomy e;
    public StreetEquipment(ResidentStore s,ResidentEconomy e){this.s=s;this.e=e;}
    static String key(Weapon w){return "weapon_"+w.id;}
    public boolean owns(UUID p,Weapon w){return AVAILABLE.contains(w)&&s.get(p,key(w))==1;}
    public Weapon equipped(UUID p){
        int i=s.get(p,"weapon_equipped");
        if(i<1||i>AVAILABLE.size())return null;
        Weapon w=AVAILABLE.get(i-1);return owns(p,w)?w:null;
    }
    public int effort(UUID p,int tick){
        if(s.get(p,"combat_init")==0)return 100;
        return (int)Math.min(100,s.get(p,"combat_effort")+Math.max(0L,(long)tick-s.get(p,"combat_at"))/5);
    }
    public int magazine(UUID p){return s.get(p,"sidearm_mag");}
    public int reserveAmmo(UUID p){return s.get(p,"kinetic_charge");}
    public int cells(UUID p){return s.get(p,"effort_cell");}
    public int ready(UUID p){return s.get(p,"combat_ready");}
    public boolean reloading(UUID p){return s.get(p,"reload_pending")==1;}
    private boolean canAct(UUID p,int tick){return tick>=0&&tick>=ready(p)&&!reloading(p);}
    private void effortChange(UUID p,int tick,int value,int cooldown,Map<String,Integer> prev,Map<String,Integer> next){
        for(String k:List.of("combat_init","combat_effort","combat_at","combat_ready"))prev.put(k,s.get(p,k));
        next.putAll(Map.of("combat_init",1,"combat_effort",value,"combat_at",tick,"combat_ready",cooldown));
    }
    public boolean equip(UUID p,Weapon w,int tick)throws IOException{
        synchronized(s){
            if(w!=null&&(!owns(p,w)||!WeaponProgression.mayUse(w,1,PaperDomainAccess.level(e.xp(p)))))return false;
            if(tick<0||tick>Integer.MAX_VALUE-10)return false;
            int selected=s.get(p,"weapon_equipped"),next=w==null?0:AVAILABLE.indexOf(w)+1;
            if(selected==next||tick<ready(p)&&!reloading(p))return false;
            return s.transact(p,Map.of("weapon_equipped",selected,"reload_pending",s.get(p,"reload_pending"),"combat_ready",ready(p)),
                Map.of("weapon_equipped",next,"reload_pending",0,"combat_ready",Math.max(ready(p),tick+10)),Map.of(),Map.of());
        }
    }
    public record Order(Weapon weapon,int serial,int ready,int due,int fee){}
    public Order order(UUID p){
        int n=s.get(p,"gear_order");
        if(n==0)return null;
        return new Order(AVAILABLE.get(n-1),s.get(p,"gear_serial"),s.get(p,"gear_ready"),s.get(p,"gear_due"),s.get(p,"gear_fee"));
    }
    public int fee(UUID p,Weapon w){return e.career(p)==ResidentEconomy.Career.MECHANIC&&WeaponProgression.mayFabricate(w,PaperDomainAccess.level(e.xp(p)),e.rank(p),true)?0:WeaponProgression.commissionFee(w);}
    private boolean plan(UUID p,int ch,int el,String output,int amount,Map<String,Integer> before,Map<String,Integer> after){
        int occupied=e.used(p);
        for(var m:ResidentEconomy.Material.values()){
            int remaining=m==ResidentEconomy.Material.SCRAP?ch:el;
            for(String key:List.of(m.bought(),m.key)){
                int have=s.get(p,key),n=Math.min(have,remaining);remaining-=n;
                before.put(key,have);after.put(key,have-n);occupied+=e.slots(have-n)-e.slots(have);
            }
            if(remaining!=0)return false;
        }
        int have=s.get(p,output);
        if(have>Integer.MAX_VALUE-amount)return false;
        before.put(output,have);after.put(output,have+amount);occupied+=e.slots(have+amount)-e.slots(have);
        return occupied<=e.capacity(p);
    }
    public boolean canOrder(UUID p,Weapon w,int tick){
        if(!AVAILABLE.contains(w)||owns(p,w)||tick<0||tick>Integer.MAX_VALUE-2400||e.intro(p)!=ResidentEconomy.CLAIMED||
            !WeaponProgression.mayCommission(w,PaperDomainAccess.level(e.xp(p)),true,0)||order(p)!=null||
            s.global("gear_reserved")!=0||s.global("mechanic_reserved")!=0||e.credits(p)<fee(p,w))return false;
        return plan(p,WeaponProgression.fabricationScrap(w),WeaponProgression.fabricationElectronics(w),key(w),1,new HashMap<>(),new HashMap<>());
    }
    public boolean commission(UUID p,Weapon w,int tick)throws IOException{
        synchronized(s){
            if(!canOrder(p,w,tick)||s.get(p,"gear_serial")==Integer.MAX_VALUE)return false;
            int serial=s.get(p,"gear_serial");
            // Bench is reserved, but material ownership stays with the player until completion.
            return s.transact(p,Map.of("gear_order",0,"gear_serial",serial),
                Map.of("gear_order",AVAILABLE.indexOf(w)+1,"gear_serial",serial+1,"gear_ready",tick+WeaponProgression.commissionTicks(w),"gear_due",tick+2400,"gear_fee",fee(p,w)),
                Map.of("gear_reserved",0),Map.of("gear_reserved",1));
        }
    }
    public boolean complete(UUID p,Order q,int tick)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(order(p))||tick<q.ready||tick>=q.due||owns(p,q.weapon)||e.credits(p)<q.fee||s.global("gear_reserved")!=1)return false;
            int cash=e.workshopCash(),balance=e.credits(p);
            if(cash>Integer.MAX_VALUE-q.fee)return false;
            Map<String,Integer> before=new HashMap<>(Map.of("gear_serial",q.serial,"gear_order",AVAILABLE.indexOf(q.weapon)+1,"credits",balance));
            Map<String,Integer> after=new HashMap<>(Map.of("gear_order",0,"gear_ready",0,"gear_due",0,"gear_fee",0,"credits",balance-q.fee));
            if(!plan(p,WeaponProgression.fabricationScrap(q.weapon),WeaponProgression.fabricationElectronics(q.weapon),key(q.weapon),1,before,after))return false;
            return s.transact(p,before,after,Map.of("gear_reserved",1,"workshop_budget",cash),Map.of("gear_reserved",0,"workshop_budget",cash+q.fee));
        }
    }
    public boolean cancel(UUID p,Order q)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(order(p))||s.global("gear_reserved")!=1)return false;
            return s.transact(p,Map.of("gear_serial",q.serial,"gear_order",AVAILABLE.indexOf(q.weapon)+1),Map.of("gear_order",0,"gear_ready",0,"gear_due",0,"gear_fee",0),Map.of("gear_reserved",1),Map.of("gear_reserved",0));
        }
    }
    public void expire(int tick)throws IOException{for(UUID p:s.accountsWith("gear_order")){Order q=order(p);if(q!=null&&tick>=q.due)cancel(p,q);}}
    public boolean fabricateAmmo(UUID p)throws IOException{
        synchronized(s){
            if(e.intro(p)!=ResidentEconomy.CLAIMED||s.global("gear_reserved")!=0||s.global("mechanic_reserved")!=0)return false;
            Map<String,Integer> before=new HashMap<>(),after=new HashMap<>();
            return plan(p,2,1,"kinetic_charge",6,before,after)&&s.transact(p,before,after,Map.of(),Map.of());
        }
    }
    public boolean startReload(UUID p,int tick)throws IOException{
        synchronized(s){
            if(equipped(p)!=Weapon.SIDEARM||!canAct(p,tick)||tick>Integer.MAX_VALUE-Weapon.SIDEARM.reload||magazine(p)>=Weapon.SIDEARM.capacity||reserveAmmo(p)==0)return false;
            return s.transact(p,Map.of("combat_ready",ready(p),"reload_pending",0),
                Map.of("combat_ready",tick+Weapon.SIDEARM.reload,"reload_pending",1),Map.of(),Map.of());
        }
    }
    public boolean finishReload(UUID p,int tick)throws IOException{
        synchronized(s){
            if(!reloading(p)||tick<ready(p)||equipped(p)!=Weapon.SIDEARM)return false;
            int n=CombatRules.loaded(magazine(p),reserveAmmo(p),Weapon.SIDEARM.capacity);
            return s.transact(p,Map.of("reload_pending",1,"sidearm_mag",magazine(p),"kinetic_charge",reserveAmmo(p)),
                Map.of("reload_pending",0,"sidearm_mag",magazine(p)+n,"kinetic_charge",reserveAmmo(p)-n),Map.of(),Map.of());
        }
    }
    public boolean useCell(UUID p,int tick)throws IOException{
        synchronized(s){
            int effort=effort(p,tick),n=cells(p),due=s.get(p,"effort_cell_ready");
            if(tick<0||tick<due||tick>Integer.MAX_VALUE-1200||effort>70||n<1)return false;
            Map<String,Integer> before=new HashMap<>(Map.of("effort_cell",n,"effort_cell_ready",due)),after=new HashMap<>(Map.of("effort_cell",n-1,"effort_cell_ready",tick+1200));
            effortChange(p,tick,effort+30,ready(p),before,after);
            return s.transact(p,before,after,Map.of(),Map.of());
        }
    }
    public record Attack(double damage,int effort,int magazine){}
    public Attack attack(UUID p,boolean ranged,double distance,int tick)throws IOException{
        synchronized(s){
            Weapon w=equipped(p);
            if(!canAct(p,tick)||!Double.isFinite(distance)||distance<0||ranged!=(w!=null&&!w.melee())||tick>Integer.MAX_VALUE-200)return null;
            int effort=effort(p,tick),cost=w==null?5:CombatRules.staminaCost(w,false,false),interval=w==null?20:w.interval;
            int ammo=ranged?CombatRules.ammoCost(w,false):0,mag=magazine(p);
            double damage=w==null?(distance<=3?1:0):CombatRules.damage(w,distance,false,false,false);
            if(effort<cost||mag<ammo||!ranged&&damage<=0)return null;
            Map<String,Integer> before=new HashMap<>(Map.of("sidearm_mag",mag)),after=new HashMap<>(Map.of("sidearm_mag",mag-ammo));
            effortChange(p,tick,effort-cost,tick+interval,before,after);
            return s.transact(p,before,after,Map.of(),Map.of())?new Attack(damage,effort-cost,mag-ammo):null;
        }
    }
}
