package dev.cyberspace.workshop;

import java.util.*;
import net.minecraft.nbt.CompoundTag;

/** Independent goodwill and one voluntary allegiance. Only settled server actions award points. */
final class FactionAffinity {
    enum Faction {
        MILITECH("Militech"), CHATARREROS("Chatarreros"), QUIMIOBARONES("Quimiobarones");
        final String label; Faction(String label){this.label=label;}
    }
    enum Standing { HOSTIL, NEUTRAL, CONOCIDO, ALIADO, MIEMBRO }
    static final int MAX=100, DAILY=12, KNOWN=12, ALLY=30, JOIN=60;
    private static final class Account {
        final int[] score=new int[Faction.values().length], earned=new int[Faction.values().length];
        final long[] day={-1,-1,-1};
        Faction member; long rejoin;
    }
    private final Map<UUID,Account> accounts=new HashMap<>();
    int score(UUID id,Faction f){var a=accounts.get(id);return a==null?0:a.score[f.ordinal()];}
    Faction member(UUID id){var a=accounts.get(id);return a==null?null:a.member;}
    Standing standing(UUID id,Faction f){
        int n=score(id,f);
        if(n<=-12)return Standing.HOSTIL;
        if(member(id)==f&&n>=ALLY)return Standing.MIEMBRO;
        return n>=ALLY?Standing.ALIADO:n>=KNOWN?Standing.CONOCIDO:Standing.NEUTRAL;
    }
    boolean award(UUID id,Faction f,int points,long day){
        if(id==null||f==null||points<=0||points>DAILY||day<0)return false;
        var a=accounts.computeIfAbsent(id,k->new Account());int i=f.ordinal();
        if(day<a.day[i])return false;
        if(day!=a.day[i]){a.day[i]=day;a.earned[i]=0;}
        int gain=Math.min(Math.min(points,DAILY-a.earned[i]),MAX-a.score[i]);
        if(gain<=0)return false;
        a.score[i]+=gain;a.earned[i]+=gain;return true;
    }
    boolean penalize(UUID id,Faction f,int points){
        if(id==null||f==null||points<=0||points>12)return false;
        var a=accounts.computeIfAbsent(id,k->new Account());int i=f.ordinal();
        int next=Math.max(-MAX,a.score[i]-points);if(next==a.score[i])return false;a.score[i]=next;return true;
    }
    boolean canJoin(UUID id,Faction f,long day){
        var a=accounts.get(id);return a!=null&&f!=null&&day>=a.rejoin&&a.member==null&&score(id,f)>=JOIN;
    }
    boolean join(UUID id,Faction f,long day){if(!canJoin(id,f,day))return false;accounts.get(id).member=f;return true;}
    boolean leave(UUID id,long day){
        var a=accounts.get(id);if(a==null||a.member==null||day<0)return false;
        a.member=null;a.rejoin=day+2;return true;
    }
    boolean rivalContract(UUID id,Faction f,CombatRecords.Contract c){
        if(c==null)return false;
        return f==Faction.MILITECH||f==Faction.CHATARREROS&&c.sponsor()==dev.cyberspace.core.Rules.Role.B||f==Faction.QUIMIOBARONES&&c.sponsor()==dev.cyberspace.core.Rules.Role.A;
    }
    boolean friendly(UUID id,Faction f,CombatRecords.Contract c){return score(id,f)>=ALLY&&!rivalContract(id,f,c);}
    CompoundTag save(){
        var root=new CompoundTag();accounts.forEach((id,a)->{
            var t=new CompoundTag();t.putIntArray("Score",a.score);t.putIntArray("Earned",a.earned);t.putLongArray("Day",a.day);
            if(a.member!=null)t.putString("Member",a.member.name());t.putLong("Rejoin",a.rejoin);root.put(id.toString(),t);
        });return root;
    }
    void load(CompoundTag root,long today){
        accounts.clear();
        for(String key:root.getAllKeys())try{
            var id=UUID.fromString(key);var t=root.getCompound(key);var s=t.getIntArray("Score");var e=t.getIntArray("Earned");var d=t.getLongArray("Day");
            if(s.length!=3||e.length!=3||d.length!=3)continue;var a=new Account();
            for(int i=0;i<3;i++){a.score[i]=Math.max(-MAX,Math.min(MAX,s[i]));a.earned[i]=Math.max(0,Math.min(DAILY,e[i]));a.day[i]=Math.max(-1,Math.min(today,d[i]));}
            if(t.contains("Member"))a.member=Faction.valueOf(t.getString("Member"));
            a.rejoin=Math.max(0,Math.min(today+2,t.getLong("Rejoin")));accounts.put(id,a);
        }catch(IllegalArgumentException ignored){}
    }
}
