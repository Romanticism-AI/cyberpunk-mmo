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
        System.out.println("CombatRulesTest OK");
    }
}
