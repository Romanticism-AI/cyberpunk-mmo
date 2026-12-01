package dev.cyberspace.workshop;

import dev.cyberspace.core.CombatRules;
import dev.cyberspace.core.Rules;
import java.util.*;
import net.minecraft.nbt.CompoundTag;

/** Ledger-owned private records: contracts, actual victories, weapon familiarity and finite stamina. */
final class CombatRecords {
    record Contract(Rules.Role sponsor,long expires,String target){}
    enum Resolution { COMPLETED, WITHDRAWN, CANCELLED, EXPIRED }
    record Outcome(Resolution result,Rules.Role sponsor,long tick){}
    private static final class Account {
        Contract contract;Outcome outcome;long next,ready,staminaAt,defenseReady,effortReady;int stamina=100,xp,wins,losses,a,b;
        final EnumMap<CombatRules.Family,Integer> mastery=new EnumMap<>(CombatRules.Family.class);
    }
    private final Map<UUID,Account> accounts=new HashMap<>();
    private final Map<String,UUID> claims=new HashMap<>();
    private record Deadline(UUID owner,long tick){}
    private final PriorityQueue<Deadline> deadlines=new PriorityQueue<>(Comparator.comparingLong(Deadline::tick));
    private void schedule(UUID id,Contract c){deadlines.add(new Deadline(id,c.expires()));}
    /** Process only due deadlines, not the whole historical account registry. */
    void expire(long now){
        while(!deadlines.isEmpty()&&deadlines.peek().tick()<=now){
            var d=deadlines.remove();var a=accounts.get(d.owner());
            if(a!=null&&a.contract!=null&&a.contract.expires()==d.tick())expireOne(d.owner(),a,now);
        }
    }
    private void expireOne(UUID id,Account a,long now){
        var c=a.contract;if(c==null||now<c.expires())return;
        release(id,a);a.contract=null;a.next=c.expires()+CombatRules.REST_TICKS;
        a.outcome=new Outcome(Resolution.EXPIRED,c.sponsor(),c.expires());
    }
    private Account get(UUID id){return accounts.computeIfAbsent(id,k->new Account());}
    Contract contract(UUID id,long now){var a=accounts.get(id);return a!=null&&a.contract!=null&&now<a.contract.expires()?a.contract:null;}
    long restRemaining(UUID id,long now){
        var a=accounts.get(id);if(a==null)return 0;
        long next=a.next;if(a.contract!=null&&now>=a.contract.expires())next=Math.max(next,a.contract.expires()+CombatRules.REST_TICKS);
        return Math.max(0,next-now);
    }
    boolean accept(UUID id,Rules.Role side,long now){
        if(side==null||side==Rules.Role.C||contract(id,now)!=null)return false;
        var a=get(id);expireOne(id,a,now);if(now<a.next)return false;
        release(id,a);a.contract=new Contract(side,now+CombatRules.CONTRACT_TICKS,"");schedule(id,a.contract);return true;
    }
    private void release(UUID id,Account a){if(a.contract!=null&&!a.contract.target().isEmpty())claims.remove(a.contract.target(),id);}
    UUID claimant(String target,long now){
        var id=claims.get(target);if(id==null)return null;
        var c=contract(id,now);if(c==null||!c.target().equals(target)){claims.remove(target,id);return null;}return id;
    }
    boolean canClaim(UUID id,String target,long now){
        var c=contract(id,now);if(c==null||target==null||target.length()>16||target.isBlank()||!c.target().isEmpty()&&!c.target().equals(target))return false;
        var owner=claimant(target,now);return owner==null||owner.equals(id);
    }
    boolean claim(UUID id,String target,long now){
        if(!canClaim(id,target,now))return false;var a=get(id);a.contract=new Contract(a.contract.sponsor(),a.contract.expires(),target);claims.put(target,id);return true;
    }
    boolean cancel(UUID id,long now){
        var c=contract(id,now);if(c==null)return false;var a=get(id);release(id,a);a.contract=null;a.next=now+CombatRules.REST_TICKS;a.outcome=new Outcome(Resolution.CANCELLED,c.sponsor(),now);return true;
    }
    boolean win(UUID id,Rules.Role defeated,String target,CombatRules.Family family,long now){
        var c=contract(id,now);if(c==null||!CombatRules.rival(c.sponsor(),defeated)||!c.target().equals(target)||!id.equals(claimant(target,now)))return false;
        var a=get(id);release(id,a);a.contract=null;a.next=now+CombatRules.REST_TICKS;
        a.outcome=new Outcome(Resolution.COMPLETED,c.sponsor(),now);a.wins=Math.min(10000,a.wins+1);a.xp=Math.min(10000,a.xp+30);
        a.mastery.merge(family,1,(old,n)->Math.min(100,old+n));
        if(c.sponsor()==Rules.Role.A){a.a=Math.min(100,a.a+2);a.b=Math.max(-100,a.b-3);}
        else{a.b=Math.min(100,a.b+2);a.a=Math.max(-100,a.a-3);}
        return true;
    }
    boolean lose(UUID id,long now){if(!cancel(id,now))return false;var a=get(id);a.outcome=new Outcome(Resolution.WITHDRAWN,a.outcome.sponsor(),now);a.losses=Math.min(10000,a.losses+1);return true;}
    Outcome outcome(UUID id){var a=accounts.get(id);return a==null?null:a.outcome;}
    int xp(UUID id){var a=accounts.get(id);return a==null?0:a.xp;}
    int wins(UUID id){var a=accounts.get(id);return a==null?0:a.wins;}
    int losses(UUID id){var a=accounts.get(id);return a==null?0:a.losses;}
    int reputation(UUID id,Rules.Role role){var a=accounts.get(id);return a==null?0:role==Rules.Role.A?a.a:role==Rules.Role.B?a.b:0;}
    boolean blueprint(UUID id,CombatRules.Weapon w){if(w.sponsor()==null)return true;int tier=dev.cyberspace.core.WeaponProgression.base(w).number;return reputation(id,w.sponsor())>=(tier>=4?8:2)&&mastery(id,w.family)>=(tier>=4?3:1);}
    int mastery(UUID id,CombatRules.Family family){var a=accounts.get(id);return a==null?0:a.mastery.getOrDefault(family,0);}
    int stamina(UUID id,long now){
        var a=accounts.get(id);if(a==null)return 100;
        long steps=Math.max(0,now-a.staminaAt)/5;return (int)Math.min(100,a.stamina+steps);
    }
    static final int EFFORT_RESTORE=30,EFFORT_COOLDOWN=1200;
    long effortRemaining(UUID id,long now){var a=accounts.get(id);return a==null?0:Math.max(0,a.effortReady-now);}
    boolean restoreEffort(UUID id,long now){
        if(effortRemaining(id,now)>0||stamina(id,now)>100-EFFORT_RESTORE)return false;
        var a=get(id);a.stamina=stamina(id,now)+EFFORT_RESTORE;a.staminaAt=now;a.effortReady=now+EFFORT_COOLDOWN;return true;
    }
    boolean defenseReady(UUID id,long now){var a=accounts.get(id);return a==null||now>=a.defenseReady;}
    boolean defend(UUID id,long now,int delay){if(delay<1||delay>200||!defenseReady(id,now))return false;get(id).defenseReady=now+delay;return true;}
    boolean ready(UUID id,long now){var a=accounts.get(id);return a==null||now>=a.ready;}
    boolean spend(UUID id,long now,int cost,int delay){
        if(cost<0||cost>100||delay<1||delay>200||!ready(id,now)||stamina(id,now)<cost)return false;
        var a=get(id);a.stamina=stamina(id,now)-cost;a.staminaAt=now;a.ready=now+delay;return true;
    }
    CompoundTag save(){
        var all=new CompoundTag();all.putInt("OrganizationSchema",2);accounts.forEach((id,a)->{
            var row=new CompoundTag();if(a.contract!=null){row.putString("Sponsor",dev.cyberspace.core.DistrictOrganization.combatSide(a.contract.sponsor()).id);row.putLong("Expires",a.contract.expires());row.putString("Target",a.contract.target());}
            if(a.outcome!=null){var o=new CompoundTag();o.putString("Result",a.outcome.result().name());o.putString("Sponsor",dev.cyberspace.core.DistrictOrganization.combatSide(a.outcome.sponsor()).id);o.putLong("Tick",a.outcome.tick());row.put("LastResolution",o);}
            row.putLong("EffortReady",a.effortReady);row.putLong("DefenseReady",a.defenseReady);row.putLong("Next",a.next);row.putLong("Ready",a.ready);row.putLong("StaminaAt",a.staminaAt);row.putInt("Stamina",a.stamina);
            row.putInt("XP",a.xp);row.putInt("Wins",a.wins);row.putInt("Losses",a.losses);row.putInt("Chatarreros",a.a);row.putInt("Quimiobarones",a.b);
            var m=new CompoundTag();a.mastery.forEach((f,n)->m.putInt(f.name(),n));row.put("Mastery",m);all.put(id.toString(),row);
        });return all;
    }
    void load(CompoundTag all,long now){
        boolean current=all.getInt("OrganizationSchema")==2;
        for(String key:all.getAllKeys())try{
            UUID id=UUID.fromString(key);var row=all.getCompound(key);var a=get(id);
            a.next=Math.clamp(row.getLong("Next"),0,now+CombatRules.REST_TICKS);
            a.effortReady=Math.clamp(row.getLong("EffortReady"),0,now+EFFORT_COOLDOWN);a.defenseReady=Math.clamp(row.getLong("DefenseReady"),0,now+200);a.ready=Math.clamp(row.getLong("Ready"),0,now+200);a.staminaAt=Math.clamp(row.getLong("StaminaAt"),0,now);
            a.stamina=Math.clamp(row.getInt("Stamina"),0,100);a.xp=Math.clamp(row.getInt("XP"),0,10000);
            a.wins=Math.clamp(row.getInt("Wins"),0,10000);a.losses=Math.clamp(row.getInt("Losses"),0,10000);
            a.a=current?Math.clamp(row.getInt("Chatarreros"),-100,100):0;a.b=current?Math.clamp(row.getInt("Quimiobarones"),-100,100):0;
            if(current&&row.contains("Sponsor")){var side= switch(row.getString("Sponsor")){case "chatarreros"->Rules.Role.A;case "quimiobarones"->Rules.Role.B;default->Rules.Role.C;};long expires=row.getLong("Expires");if(side!=Rules.Role.C&&expires>now&&expires<=now+CombatRules.CONTRACT_TICKS){String target=row.getString("Target");if(target.length()>16||(!target.isEmpty()&&claims.putIfAbsent(target,id)!=null))target="";a.contract=new Contract(side,expires,target);schedule(id,a.contract);}}
            if(current&&row.contains("LastResolution")){
                var o=row.getCompound("LastResolution");var side=switch(o.getString("Sponsor")){case "chatarreros"->Rules.Role.A;case "quimiobarones"->Rules.Role.B;default->Rules.Role.C;};long tick=o.getLong("Tick");
                try{if(side!=Rules.Role.C&&tick>=0&&tick<=now)a.outcome=new Outcome(Resolution.valueOf(o.getString("Result")),side,tick);}catch(IllegalArgumentException ignored){}
            }
            var m=row.getCompound("Mastery");for(var f:CombatRules.Family.values())a.mastery.put(f,Math.clamp(m.getInt(f.name()),0,100));
        }catch(IllegalArgumentException ignored){}
    }
}
