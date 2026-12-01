package dev.cyberspace.core;
import dev.cyberspace.core.CombatRules.Weapon;

/** MMO equipment progression. Technology, form and quality are independent axes. */
public final class WeaponProgression {
    private WeaponProgression(){}
    public enum Tier {
        STREET(1,1,1), SERVICE(2,6,2), SPECIALIST(3,12,3), ELITE(4,20,4), ICONIC(5,27,5);
        public final int number,level,rank;
        Tier(int number,int level,int rank){this.number=number;this.level=level;this.rank=rank;}
        public static Tier of(int n){return values()[Math.clamp(n,1,5)-1];}
    }
    public static Tier base(Weapon w){return switch(w){
        case BATON,CUTTER,SIDEARM->Tier.STREET;
        case COMPACT,INDUSTRIAL_RAM,MONO->Tier.SERVICE;
        case REPEATER,SCATTER,TECH,SMART,SHOCK->Tier.SPECIALIST;
        case PRECISION,ION_DRIVER->Tier.ELITE;
    };}
    /** Only explicitly serviceable chassis can advance one grade. */
    public static boolean serviceable(Weapon w){return switch(w){case SIDEARM,COMPACT,TECH,SMART,ION_DRIVER->true;default->false;};}
    public static Tier maximum(Weapon w){return Tier.of(base(w).number+(serviceable(w)?1:0));}
    public static Tier validated(Weapon w,int saved){return Tier.of(Math.clamp(saved,base(w).number,maximum(w).number));}
    public static boolean mayUse(Weapon w,int tier,int level){return level>=validated(w,tier).level;}
    public static boolean mayFabricate(Weapon w,int level,int rank,boolean blueprint){var t=base(w);return blueprint&&level>=t.level&&rank>=Math.max(t.rank,w.mechanicRank);}
    public static boolean mayUpgrade(Weapon w,int tier,int level,int rank,boolean blueprint,int familiarity){
        var next=Tier.of(tier+1);
        return tier==base(w).number&&serviceable(w)&&next.number<=maximum(w).number&&level>=next.level&&rank>=next.rank&&blueprint&&familiarity>=next.number;
    }
    /** A civilian workshop supplies common equipment only. Specialist players retain the high-tier market. */
    public static boolean mayCommission(Weapon w,int level,boolean blueprint,int completedJobs){
        var tier=base(w);
        return w.sponsor()==null&&tier.number<=3&&level>=tier.level&&blueprint&&completedJobs>=(tier.number-1)*3;
    }
    public static int commissionFee(Weapon w){return 8*base(w).number+4;}
    public static int commissionTicks(Weapon w){return 60+40*base(w).number;}
    public static int fabricationScrap(Weapon w){return w.scrap*base(w).number;}
    public static int fabricationElectronics(Weapon w){return w.electronics*base(w).number;}
    public static int upgradeScrap(Weapon w){return 2*w.scrap+3*maximum(w).number;}
    public static int upgradeElectronics(Weapon w){return 2*w.electronics+2*maximum(w).number;}
    /** Not every model has a socket, and a serviceable street model needs an upgrade first. */
    public static boolean socket(Weapon w,int tier){
        return !w.melee()&&serviceable(w)&&validated(w,tier).number>=3
            ||w==Weapon.SIDEARM&&validated(w,tier)==Tier.SERVICE
            ||w==Weapon.PRECISION;
    }
    public static float qualityFactor(Weapon w,int tier){return 1f+.05f*(validated(w,tier).number-base(w).number);}
    /** Existing upstream model identifiers verified in the official source tree.
     * Null means no accepted presentation, never substitute an original prototype. */
    public static String stockAsset(Weapon w){return switch(w){
        case SIDEARM->"tacz:glock_17";case COMPACT->"tacz:ump45";case REPEATER->"tacz:m4a1";
        case SCATTER->"tacz:m870";case PRECISION->"tacz:m700";default->null;
    };}
}
