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
    public static final List<Weapon> AVAILABLE=List.of(Weapon.BATON,Weapon.CUTTER,Weapon.SIDEARM,Weapon.COMPACT,Weapon.MONO,Weapon.REPEATER,Weapon.SCATTER,Weapon.TECH,Weapon.SMART,Weapon.SHOCK,Weapon.INDUSTRIAL_RAM,Weapon.ION_DRIVER,Weapon.PRECISION);
    private final ResidentStore s;private final ResidentEconomy e;private final ResidentTalents talents;
    public StreetEquipment(ResidentStore s,ResidentEconomy e){this.s=s;this.e=e;this.talents=new ResidentTalents(s,e);}
    static String key(Weapon w){return "weapon_"+w.id;}
    public int tier(UUID p,Weapon w){return EquipmentTuning.tier(s,p,w);}
    static String finishKey(Weapon w){return "finish_"+w.id;}
    public WeaponCraftQuality.Finish finish(UUID p,Weapon w){return w==null?WeaponCraftQuality.Finish.STANDARD:WeaponCraftQuality.saved(s.get(p,finishKey(w)));}
    public EquipmentTuning.Module module(UUID p,Weapon w){return EquipmentTuning.module(s,p,w);}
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
    private String magazineKey(Weapon w){return w==null||w==Weapon.SIDEARM?"sidearm_mag":"mag_"+w.id;}
    private String ammoKey(Weapon w){return w!=null&&w.energy==CombatRules.Energy.CELL?"pulse_cell":"kinetic_charge";}
    public int magazine(UUID p){Weapon w=equipped(p);return w==null||w.melee()?0:s.get(p,magazineKey(w));}
    public int reserveAmmo(UUID p){return s.get(p,ammoKey(equipped(p)));}
    public int capacity(UUID p){Weapon w=equipped(p);return w==null?0:w.capacity;}
    public boolean deck(UUID p){return "os_deck".equals(new Clinic(s,e).profile(p).installed().get(dev.cyberspace.cyberware.Cyberware.Slot.OS));}
    private boolean perk(UUID p,ResidentTalents.Talent t){return talents.has(p,t);}
    public boolean smartHardware(UUID p){
        var profile=new Clinic(s,e).profile(p);
        return perk(p,ResidentTalents.Talent.SMART_LINK)&&"os_deck".equals(profile.installed().get(dev.cyberspace.cyberware.Cyberware.Slot.OS))&&profile.installed().containsKey(dev.cyberspace.cyberware.Cyberware.Slot.HANDS);
    }
    public int ramMax(UUID p){return deck(p)?talents.ramMax(p):0;}
    public int ram(UUID p,int tick){int max=ramMax(p);return s.get(p,"ram_init")==0?max:(int)Math.min(max,s.get(p,"ram_value")+Math.max(0L,(long)tick-s.get(p,"ram_at"))/talents.ramInterval(p));}
    public boolean trainedLock(UUID p){return perk(p,ResidentTalents.Talent.SMART_ACQUISITION);}
    private boolean efficient(UUID p,Weapon w){return w==Weapon.TECH&&perk(p,ResidentTalents.Talent.CELL_EFFICIENCY);}
    public int chargeTicks(UUID p,Weapon w){return EquipmentTuning.charge(module(p,w),w.charge-(w==Weapon.TECH&&perk(p,ResidentTalents.Talent.PULSE_ENGINEER)?8:0));}
    public int ramCost(UUID p,Weapon w){return EquipmentTuning.ram(module(p,w));}
    private int stamina(UUID p,Weapon w){return WeaponCraftQuality.effort(finish(p,w),EquipmentTuning.stamina(module(p,w),CombatRules.staminaCost(w,perk(p,ResidentTalents.Talent.HEAVY_FRAME),perk(p,ResidentTalents.Talent.BURST_CONTROL))));}
    private void spendRam(UUID p,int tick,int amount,Map<String,Integer> before,Map<String,Integer> after){
        before.put("ram_init",s.get(p,"ram_init"));before.put("ram_value",s.get(p,"ram_value"));before.put("ram_at",s.get(p,"ram_at"));
        after.putAll(Map.of("ram_init",1,"ram_value",ram(p,tick)-amount,"ram_at",tick));
    }
    public boolean signal(UUID p,int tick)throws IOException{
        synchronized(s){
            int cost=perk(p,ResidentTalents.Talent.PACKET_FILTER)?1:2,ready=s.get(p,"signal_ready");
            if(!deck(p)||!perk(p,ResidentTalents.Talent.SIGNAL_READER)||tick<ready||tick<0||tick>Integer.MAX_VALUE-600||ram(p,tick)<cost)return false;
            Map<String,Integer> b=new HashMap<>(Map.of("signal_ready",ready)),a=new HashMap<>(Map.of("signal_ready",tick+600));
            spendRam(p,tick,cost,b,a);return s.transact(p,b,a,Map.of(),Map.of());
        }
    }
    public boolean reboot(UUID p,int tick)throws IOException{
        synchronized(s){
            int ready=s.get(p,"implant_ready"),revision=s.get(p,"implant_revision"),due=s.get(p,"reboot_ready");
            int cost=perk(p,ResidentTalents.Talent.FIRMWARE_CACHE)?2:3;
            if(!deck(p)||!perk(p,ResidentTalents.Talent.REBOOT)||tick<0||tick<due||tick>Integer.MAX_VALUE-600||ready<=tick||revision==Integer.MAX_VALUE||ram(p,tick)<cost)return false;
            Map<String,Integer> b=new HashMap<>(Map.of("implant_ready",ready,"implant_revision",revision,"reboot_ready",due)),a=new HashMap<>(Map.of("implant_ready",ready-(ready-tick)/4,"implant_revision",revision+1,"reboot_ready",tick+600));
            spendRam(p,tick,cost,b,a);return s.transact(p,b,a,Map.of(),Map.of());
        }
    }
    public int chargeReady(UUID p){return s.get(p,"tech_charge_ready");}
    public boolean charge(UUID p,int tick)throws IOException{
        synchronized(s){
            Weapon w=equipped(p);
            if(w==null||!w.pulseCharge()||!canAct(p,tick)||magazine(p)<CombatRules.ammoCost(w,efficient(p,w))||effort(p,tick)<stamina(p,w)||tick>Integer.MAX_VALUE-200)return false;
            int old=chargeReady(p);if(old!=0&&tick<old+60L)return false;
            return s.transact(p,Map.of("tech_charge_ready",old),Map.of("tech_charge_ready",tick+chargeTicks(p,w)),Map.of(),Map.of());
        }
    }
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
            if(w!=null&&(!owns(p,w)||!WeaponProgression.mayUse(w,tier(p,w),PaperDomainAccess.level(e.xp(p)))))return false;
            if(tick<0||tick>Integer.MAX_VALUE-10)return false;
            int selected=s.get(p,"weapon_equipped"),next=w==null?0:AVAILABLE.indexOf(w)+1;
            if(selected==next||tick<ready(p)&&!reloading(p))return false;
            return s.transact(p,Map.of("weapon_equipped",selected,"reload_pending",s.get(p,"reload_pending"),"combat_ready",ready(p)),
                Map.of("weapon_equipped",next,"reload_pending",0,"tech_charge_ready",0,"combat_ready",Math.max(ready(p),tick+10)),Map.of(),Map.of());
        }
    }
    public record Order(Weapon weapon,int serial,int ready,int due,int fee){}
    public Order order(UUID p){
        int n=s.get(p,"gear_order");
        if(n==0)return null;
        return new Order(AVAILABLE.get(n-1),s.get(p,"gear_serial"),s.get(p,"gear_ready"),s.get(p,"gear_due"),s.get(p,"gear_fee"));
    }
    public int fee(UUID p,Weapon w){return e.career(p)==ResidentEconomy.Career.MECHANIC&&WeaponProgression.mayFabricate(w,PaperDomainAccess.level(e.xp(p)),e.rank(p),true)?0:WeaponProgression.commissionFee(w);}
    private boolean plan(UUID p,int ch,int el,String output,int amount,int advancedCH,int advancedEL,int selected,Map<String,Integer> before,Map<String,Integer> after){
        Map<String,Integer> materialBefore=new HashMap<>(),materialAfter=new HashMap<>();
        if(!IndustrialMaterials.take(s,p,"scrap",ch,advancedCH,0,materialBefore,materialAfter)||!IndustrialMaterials.take(s,p,"component",el,advancedEL,selected,materialBefore,materialAfter))return false;
        int have=s.get(p,output);if(have>Integer.MAX_VALUE-amount)return false;
        materialBefore.put(output,have);materialAfter.put(output,have+amount);
        if(!IndustrialMaterials.fits(e,p,materialBefore,materialAfter))return false;
        before.putAll(materialBefore);after.putAll(materialAfter);return true;
    }
    public int advancedCH(Weapon w){return (WeaponProgression.base(w).number-1)*2;}
    public int advancedEL(Weapon w){int t=WeaponProgression.base(w).number;return t==1?0:t==2?1:t==3?3:5;}
    public int selectedEL(Weapon w){return w.energy==CombatRules.Energy.CELL?(WeaponProgression.base(w).number>=4?2:1):0;}
    private boolean weaponPlan(UUID p,Weapon w,Map<String,Integer> before,Map<String,Integer> after){
        return plan(p,WeaponProgression.fabricationScrap(w),WeaponProgression.fabricationElectronics(w),key(w),1,advancedCH(w),advancedEL(w),selectedEL(w),before,after);
    }
    /** Read-only exact consumption plan; excludes the weapon output. */
    public record Recipe(Weapon weapon,Map<String,Integer> inputs,boolean premium,boolean custom,WeaponCraftQuality.Finish finish){
        public Recipe{inputs=Map.copyOf(inputs);}
    }
    public Recipe recipe(UUID p,Weapon w){return recipe(p,w,false);}
    public Recipe recipe(UUID p,Weapon w,boolean premium){
        synchronized(s){if(w==null||!AVAILABLE.contains(w)||owns(p,w))return null;
            Map<String,Integer> before=new HashMap<>(),after=new HashMap<>();
            if(!weaponPlan(p,w,before,after))return null;
            if(premium){if(e.career(p)!=ResidentEconomy.Career.MECHANIC||e.rank(p)<3||WeaponProgression.base(w).number<2)return null;IndustrialMaterials.premium(s,p,before,after);if(!IndustrialMaterials.fits(e,p,before,after))return null;}
            Map<String,Integer> inputs=new TreeMap<>();
            for(var row:before.entrySet()){int used=row.getValue()-after.get(row.getKey());if(used>0)inputs.put(row.getKey(),used);}
            int rank=e.career(p)==ResidentEconomy.Career.MECHANIC?e.rank(p):0;
            return new Recipe(w,inputs,premium,false,WeaponCraftQuality.calculate(inputs,WeaponProgression.base(w).number,rank));
        }
    }
    private boolean customPlan(UUID p,Weapon w,Map<String,Integer> input,Map<String,Integer> before,Map<String,Integer> after){
        if(input==null||e.career(p)!=ResidentEconomy.Career.MECHANIC)return false;
        Set<String> allowed=new HashSet<>(IndustrialMaterials.keys("scrap"));allowed.addAll(IndustrialMaterials.keys("component"));
        for(var row:input.entrySet())if(!allowed.contains(row.getKey())||row.getValue()==null||row.getValue()<=0)return false;
        if(!IndustrialMaterials.explicit(s,p,"scrap",WeaponProgression.fabricationScrap(w),advancedCH(w),0,input,before,after)||
           !IndustrialMaterials.explicit(s,p,"component",WeaponProgression.fabricationElectronics(w),advancedEL(w),selectedEL(w),input,before,after))return false;
        String output=key(w);int held=s.get(p,output);if(held!=0)return false;
        before.put(output,held);after.put(output,1);
        return IndustrialMaterials.fits(e,p,before,after);
    }
    public Recipe customRecipe(UUID p,Weapon w,Map<String,Integer> input){
        synchronized(s){
            if(w==null||!AVAILABLE.contains(w)||owns(p,w)||!customPlan(p,w,input,new HashMap<>(),new HashMap<>()))return null;
            return new Recipe(w,input,false,true,WeaponCraftQuality.calculate(input,WeaponProgression.base(w).number,e.rank(p)));
        }
    }
    public boolean blueprint(UUID p,Weapon w){
        if(w.sponsor()==null)return true;
        var sponsor=w.sponsor()==dev.cyberspace.core.Rules.Role.A?TerritorialContracts.Sponsor.SALVAGE:TerritorialContracts.Sponsor.CHEMICAL;
        int encoded=s.get(p,"intervention_rep_"+sponsor.name()),rep=encoded==0?0:encoded-101,t=WeaponProgression.base(w).number;
        return rep>=(t>=4?8:2)&&s.get(p,"mastery_"+w.family.name())>=(t>=4?3:1)&&s.get(p,"faction_member")!=sponsor.rival().side.ordinal()+1;
    }
    private boolean eligible(UUID p,Weapon w){
        int level=PaperDomainAccess.level(e.xp(p));boolean known=blueprint(p,w);
        return e.career(p)==ResidentEconomy.Career.MECHANIC&&WeaponProgression.mayFabricate(w,level,e.rank(p),known)||
            WeaponProgression.mayCommission(w,level,known,e.completedJobs(p));
    }
    public boolean mayReceive(UUID p,Weapon w){return w!=null&&mayReceive(p,w,WeaponProgression.base(w).number);}
    public boolean mayReceive(UUID p,Weapon w,int tier){
        if(w==null||!AVAILABLE.contains(w)||e.intro(p)!=ResidentEconomy.CLAIMED||!WeaponProgression.mayUse(w,tier,PaperDomainAccess.level(e.xp(p))))return false;
        if(w.sponsor()==null)return true;
        var sponsor=w.sponsor()==dev.cyberspace.core.Rules.Role.A?TerritorialContracts.Sponsor.SALVAGE:TerritorialContracts.Sponsor.CHEMICAL;
        return Factions.score(s,p,sponsor.side)>=12&&s.get(p,"faction_member")!=sponsor.rival().side.ordinal()+1;
    }
    public int storedMagazine(UUID p,Weapon w){return w==null||w.melee()?0:s.get(p,magazineKey(w));}
    public boolean unload(UUID p,int tick)throws IOException{
        synchronized(s){
            Weapon w=equipped(p);int mag=magazine(p);
            if(w==null||w.melee()||mag<=0||!canAct(p,tick)||tick>Integer.MAX_VALUE-10)return false;
            String key=ammoKey(w);int held=s.get(p,key);
            if(held>Integer.MAX_VALUE-mag||!e.fitsExtra(p,key,mag))return false;
            return s.transact(p,Map.of(magazineKey(w),mag,key,held),Map.of(magazineKey(w),0,key,held+mag,"tech_charge_ready",0,"combat_ready",tick+10),Map.of(),Map.of());
        }
    }
    public boolean canOrder(UUID p,Weapon w,int tick){
        if(!AVAILABLE.contains(w)||owns(p,w)||tick<0||tick>Integer.MAX_VALUE-2400||e.intro(p)!=ResidentEconomy.CLAIMED||
            !eligible(p,w)||order(p)!=null||s.global("gear_reserved")!=0||s.global("mechanic_reserved")!=0||e.credits(p)<fee(p,w))return false;
        return weaponPlan(p,w,new HashMap<>(),new HashMap<>());
    }
    public boolean commission(UUID p,Weapon w,int tick)throws IOException{
        synchronized(s){
            if(!canOrder(p,w,tick)||s.get(p,"gear_serial")==Integer.MAX_VALUE)return false;
            int serial=s.get(p,"gear_serial");
            // Bench is reserved, but material ownership stays with the player until completion.
            return s.transact(p,Map.of("gear_order",0,"gear_serial",serial),
                Map.of("gear_order",AVAILABLE.indexOf(w)+1,"gear_serial",serial+1,"gear_ready",tick+talents.fabrication(p,WeaponProgression.commissionTicks(w)),"gear_due",tick+2400,"gear_fee",fee(p,w)),
                Map.of("gear_reserved",0),Map.of("gear_reserved",1));
        }
    }
    public boolean complete(UUID p,Order q,int tick)throws IOException{
        synchronized(s){return complete(p,q,tick,q==null?null:recipe(p,q.weapon));}
    }
    public boolean complete(UUID p,Order q,int tick,Recipe expected)throws IOException{
        return complete(p,q,tick,expected,(int)Math.floorDiv(System.currentTimeMillis(),86_400_000L));
    }
    public int crafted(UUID p,Weapon w){return s.get(p,"crafted_"+w.id);}
    private boolean selfFabricates(UUID p,Weapon w){return e.career(p)==ResidentEconomy.Career.MECHANIC&&WeaponProgression.mayFabricate(w,PaperDomainAccess.level(e.xp(p)),e.rank(p),blueprint(p,w));}
    int nominalCraftXp(UUID p,Weapon w,WeaponCraftQuality.Finish finish){
        if(!selfFabricates(p,w))return 0;
        int nominal=30*WeaponProgression.base(w).number+8*finish.ordinal()+new ProfessionalSpecialization(s,e).mechanicXp(p);
        return crafted(p,w)==0?nominal:nominal/2;
    }
    public boolean complete(UUID p,Order q,int tick,Recipe expected,int today)throws IOException{
        synchronized(s){
            if(today<0||q==null||!q.equals(order(p))||tick<q.ready||tick>=q.due||owns(p,q.weapon)||e.credits(p)<q.fee||s.global("gear_reserved")!=1||expected==null||!expected.equals(expected.custom?customRecipe(p,q.weapon,expected.inputs):recipe(p,q.weapon,expected.premium)))return false;
            int cash=e.workshopCash(),balance=e.credits(p);
            if(cash>Integer.MAX_VALUE-q.fee)return false;
            Map<String,Integer> before=new HashMap<>(Map.of("gear_serial",q.serial,"gear_order",AVAILABLE.indexOf(q.weapon)+1,"credits",balance));
            Map<String,Integer> after=new HashMap<>(Map.of("gear_order",0,"gear_ready",0,"gear_due",0,"gear_fee",0,"credits",balance-q.fee));
            Map<String,Integer> materialBefore=new HashMap<>(),materialAfter=new HashMap<>();
            if(!eligible(p,q.weapon)||!(expected.custom?customPlan(p,q.weapon,expected.inputs,materialBefore,materialAfter):weaponPlan(p,q.weapon,materialBefore,materialAfter)))return false;
            if(expected.premium){IndustrialMaterials.premium(s,p,materialBefore,materialAfter);if(!IndustrialMaterials.fits(e,p,materialBefore,materialAfter))return false;}
            before.putAll(materialBefore);after.putAll(materialAfter);
            before.put(finishKey(q.weapon),s.get(p,finishKey(q.weapon)));after.put(finishKey(q.weapon),expected.finish.ordinal()+1);
            if(q.fee==0&&selfFabricates(p,q.weapon)){
                String countKey="crafted_"+q.weapon.id;int prior=crafted(p,q.weapon);before.put(countKey,prior);after.put(countKey,Math.min(10000,prior+1));
                if(e.professionalXp(p)<18000)e.addProfessionTier(p,today,nominalCraftXp(p,q.weapon,expected.finish),WeaponProgression.base(q.weapon).number,before,after);
                DistrictCampaign.proof(s,e,p,ResidentEconomy.Career.MECHANIC,before,after);
            }
            for(String k:List.of(EquipmentTuning.tierKey(q.weapon),EquipmentTuning.moduleKey(q.weapon),magazineKey(q.weapon))){before.put(k,s.get(p,k));after.put(k,0);}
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
    public boolean fabricateAmmo(UUID p)throws IOException{return fabricateAmmo(p,false);}
    public boolean fabricateAmmo(UUID p,boolean pulse)throws IOException{
        synchronized(s){
            if(e.intro(p)!=ResidentEconomy.CLAIMED||s.global("gear_reserved")!=0||s.global("mechanic_reserved")!=0)return false;
            Map<String,Integer> before=new HashMap<>(),after=new HashMap<>();
            return plan(p,pulse?1:2,pulse?2:1,pulse?"pulse_cell":"kinetic_charge",pulse?4:6,0,0,0,before,after)&&s.transact(p,before,after,Map.of(),Map.of());
        }
    }
    public boolean startReload(UUID p,int tick)throws IOException{
        synchronized(s){
            Weapon w=equipped(p);
            if(w==null||w.melee()||!canAct(p,tick)||tick>Integer.MAX_VALUE-w.reload||magazine(p)>=w.capacity||reserveAmmo(p)==0)return false;
            return s.transact(p,Map.of("combat_ready",ready(p),"reload_pending",0),
                Map.of("combat_ready",tick+Math.max(8,w.reload-(perk(p,ResidentTalents.Talent.QUICK_RELOAD)?8:0)),"reload_pending",1,"tech_charge_ready",0),Map.of(),Map.of());
        }
    }
    public boolean finishReload(UUID p,int tick)throws IOException{
        synchronized(s){
            Weapon w=equipped(p);
            if(!reloading(p)||tick<ready(p)||w==null||w.melee())return false;
            int n=CombatRules.loaded(magazine(p),reserveAmmo(p),w.capacity);
            return s.transact(p,Map.of("reload_pending",1,magazineKey(w),magazine(p),ammoKey(w),reserveAmmo(p)),
                Map.of("reload_pending",0,magazineKey(w),magazine(p)+n,ammoKey(w),reserveAmmo(p)-n),Map.of(),Map.of());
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
    public Attack attack(UUID p,boolean ranged,double distance,int tick)throws IOException{return attack(p,ranged,distance,tick,false);}
    public Attack attack(UUID p,boolean ranged,double distance,int tick,boolean verifiedLock)throws IOException{return attack(p,ranged,distance,tick,verifiedLock,false);}
    public Attack attack(UUID p,boolean ranged,double distance,int tick,boolean verifiedLock,boolean focus)throws IOException{
        synchronized(s){
            Weapon w=equipped(p);
            if(!canAct(p,tick)||w!=null&&!WeaponProgression.mayUse(w,tier(p,w),PaperDomainAccess.level(e.xp(p)))||!Double.isFinite(distance)||distance<0||ranged!=(w!=null&&!w.melee())||tick>Integer.MAX_VALUE-200)return null;
            int effort=effort(p,tick),cost=w==null?5:stamina(p,w),interval=w==null?20:w.interval;
            boolean blade=w!=null&&w.family==CombatRules.Family.BLADE&&perk(p,ResidentTalents.Talent.BLADE_FLOW);
            double speed=new Clinic(s,e).profile(p).stat(dev.cyberspace.cyberware.Cyberware.Stat.ATTACK_SPEED)+(perk(p,ResidentTalents.Talent.QUICK_HANDS)?.08:0);
            interval=Math.max(8,(int)Math.ceil(EquipmentTuning.interval(module(p,w),interval-(blade?2:0))/(1+speed)));
            int ammo=ranged?CombatRules.ammoCost(w,efficient(p,w)):0,mag=magazine(p);
            if(w!=null&&w.pulseCharge()&&(chargeReady(p)==0||tick<chargeReady(p)||tick>=chargeReady(p)+60L))return null;
            if(w!=null&&w.neuralLink()&&(!verifiedLock||!smartHardware(p)||ram(p,tick)<ramCost(p,w)))return null;
            double damage=w==null?(distance<=3?1:0):CombatRules.damage(w,distance,focus&&perk(p,ResidentTalents.Talent.AIM_DISCIPLINE),false,blade);
            if(!ranged&&damage>0&&perk(p,ResidentTalents.Talent.BRUTE_FORCE))damage+=1;
            if(w!=null&&w.pulseCharge()&&dev.cyberspace.core.TechnologyRules.synchronizedPulse(tick,chargeReady(p),perk(p,ResidentTalents.Talent.BOLT_CONTROL)))damage*=1.15;
            if(w!=null)damage*=WeaponProgression.qualityFactor(w,tier(p,w));
            if(effort<cost||mag<ammo||!ranged&&damage<=0)return null;
            Map<String,Integer> before=new HashMap<>(),after=new HashMap<>();
            if(ranged){before.put(magazineKey(w),mag);after.put(magazineKey(w),mag-ammo);}
            if(w!=null&&w.pulseCharge()){before.put("tech_charge_ready",chargeReady(p));after.put("tech_charge_ready",0);}
            if(w!=null&&w.neuralLink())spendRam(p,tick,ramCost(p,w),before,after);
            effortChange(p,tick,effort-cost,tick+interval,before,after);
            return s.transact(p,before,after,Map.of(),Map.of())?new Attack(damage,effort-cost,mag-ammo):null;
        }
    }
}
