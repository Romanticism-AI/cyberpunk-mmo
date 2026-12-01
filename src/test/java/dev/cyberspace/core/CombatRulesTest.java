package dev.cyberspace.core;
import static dev.cyberspace.core.CombatRules.*;
public final class CombatRulesTest{
    private static void check(boolean v,String m){if(!v)throw new AssertionError(m);}
    public static void main(String[] args){
        check(Weapon.values().length==13,"Seven differentiated families");
        for(var w:Weapon.values()){check(w.stamina>0&&w.range>0&&w.interval>=14,"Bounded balance");check(w.melee()==(w.capacity==0),"Resource type");}
        check(ammoCost(Weapon.REPEATER,false)==3&&ammoCost(Weapon.TECH,false)==2&&ammoCost(Weapon.TECH,true)==1,"Different resource costs");
        check(loaded(4,10,5)==1&&loaded(5,10,5)==0&&loaded(0,2,5)==2,"Reload capacity");
        check(damage(Weapon.SCATTER,5,false,false,false)<damage(Weapon.SCATTER,2,false,false,false),"Dispersal distance");
        check(damage(Weapon.SIDEARM,5,true,false,false)>damage(Weapon.SIDEARM,5,false,false,false),"Focus");
        check(damage(Weapon.TECH,17,true,false,false)==0,"Range bound");
        check(!rival(Rules.Role.C,Rules.Role.A)&&!rival(Rules.Role.A,Rules.Role.A)&&rival(Rules.Role.A,Rules.Role.B),"Neutral and ally restrictions");
        check(staminaCost(Weapon.SCATTER,true,false)<staminaCost(Weapon.SCATTER,false,false),"Heavy specialization");
        check(npcWeapon("A03")==Weapon.REPEATER&&npcWeapon("B04")==Weapon.TECH&&npcWeapon("unknown")==null,"Distinct shared NPC catalog");
        check(!canNpcAct(Weapon.REPEATER,2,100,0)&&canNpcAct(Weapon.REPEATER,3,100,0),"NPC consumes same burst cost");
        check(npcReserve(Weapon.MONO)==0&&canNpcAct(Weapon.MONO,0,100,0),"Melee needs no ammunition");
        check(DistrictOrganization.combatSide(Rules.Role.A)==DistrictOrganization.CHATARREROS&&DistrictOrganization.combatSide(Rules.Role.B)==DistrictOrganization.QUIMIOBARONES,"Canonical organization mapping");
        check(Weapon.SIDEARM.technology()==Technology.POWER&&Weapon.PRECISION.technology()==Technology.POWER&&Weapon.REPEATER.technology()==Technology.POWER,"Power independent from form");
        check(Weapon.TECH.pulseCharge()&&Weapon.ION_DRIVER.pulseCharge()&&!Weapon.TECH.neuralLink(),"Tech charged");
        check(Weapon.SMART.neuralLink()&&!Weapon.SMART.pulseCharge()&&Weapon.MONO.technology()==Technology.MELEE,"Smart and melee distinct");
        for(var w:Weapon.values()){
            var tier=WeaponProgression.base(w);
            check(WeaponProgression.mayUse(w,tier.number,tier.level)&&!WeaponProgression.mayUse(w,tier.number,tier.level-1),"Level gate");
            check(!WeaponProgression.mayFabricate(w,30,5,false),"Blueprint gate");
            check(!WeaponProgression.mayFabricate(w,30,tier.rank-1,true),"Profession gate");
            check(WeaponProgression.validated(w,99)==WeaponProgression.maximum(w),"Bounded persisted tier");
            if(w.melee())check(!WeaponProgression.socket(w,5),"No firearm modules on melee");
        }
        check(!WeaponProgression.socket(Weapon.SIDEARM,1)&&WeaponProgression.socket(Weapon.SIDEARM,2)&&!WeaponProgression.socket(Weapon.SCATTER,3),"Not all equipment has a socket");
        check(!WeaponProgression.mayUpgrade(Weapon.SCATTER,3,30,5,true,100)&&WeaponProgression.mayUpgrade(Weapon.ION_DRIVER,4,27,5,true,5),"Explicit chassis upgrades only");
        check(WeaponProgression.stockAsset(Weapon.SMART)==null&&WeaponProgression.stockAsset(Weapon.TECH)==null,"No fake technology presentation");
        check(!TechnologyRules.locked(15,0,15,false)&&TechnologyRules.locked(16,0,16,false),"Acquisition must finish");
        check(TechnologyRules.locked(8,0,8,true)&&!TechnologyRules.locked(19,0,8,true),"Trained lock and expiration");
        check(!TechnologyRules.synchronizedPulse(99,100,true)&&TechnologyRules.synchronizedPulse(100,100,true)&&TechnologyRules.synchronizedPulse(106,100,true)&&!TechnologyRules.synchronizedPulse(107,100,true),"Precise pulse window");
        check(TechnologyRules.factor(TechnologyRules.Route.REFLECTOR,false)<1&&TechnologyRules.factor(TechnologyRules.Route.PHASE_SCREEN,false)<1,"Special surfaces attenuate game pulse");
        check(WeaponProgression.mayCommission(Weapon.SIDEARM,1,true,0),"Civilian starter service");
        check(!WeaponProgression.mayCommission(Weapon.COMPACT,6,true,2)&&WeaponProgression.mayCommission(Weapon.COMPACT,6,true,3),"Service trust gate");
        check(!WeaponProgression.mayCommission(Weapon.REPEATER,11,true,6)&&WeaponProgression.mayCommission(Weapon.REPEATER,12,true,6),"Service level gate");
        check(!WeaponProgression.mayCommission(Weapon.PRECISION,30,true,100)&&!WeaponProgression.mayCommission(Weapon.ION_DRIVER,30,true,100),"Elite and restricted gear remain specialist only");
        check(WeaponProgression.commissionFee(Weapon.SIDEARM)==12&&WeaponProgression.commissionTicks(Weapon.REPEATER)>WeaponProgression.commissionTicks(Weapon.SIDEARM),"Scaled service costs");
        System.out.println("CombatRulesTest OK");
    }
}
