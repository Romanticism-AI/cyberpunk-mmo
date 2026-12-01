package dev.cyberspace.core;

/** Fictional game balance: logical families, not real weapon specifications. */
public final class CombatRules {
    private CombatRules(){}
    public enum Family { BLUNT, BLADE, SIDEARM, REPEATER, SCATTER, TECH, SMART }
    public enum Energy { NONE, KINETIC, CELL }
    /** Cyberpunk technology, independent of the physical form/family. */
    public enum Technology { POWER, SMART, TECH, MELEE }
    public enum Weapon {
        BATON("baton","Porra de servicio",Family.BLUNT,Energy.NONE,3.5f,3,18,0,0,12,0,3,0,1),
        CUTTER("cutter","Cuchilla de rescate",Family.BLADE,Energy.NONE,4f,3,14,0,0,15,0,4,1,1),
        SIDEARM("sidearm","Vector C-3",Family.SIDEARM,Energy.KINETIC,4f,12,16,5,24,10,0,5,2,1),
        REPEATER("repeater","Ráfaga R-8",Family.REPEATER,Energy.KINETIC,5f,14,20,9,32,16,0,8,3,2),
        SCATTER("scatter","Martillo M-6",Family.SCATTER,Energy.KINETIC,7f,6,28,4,40,25,0,9,2,2),
        TECH("tech_lance","Inductor T-4",Family.TECH,Energy.CELL,8f,16,26,4,40,20,24,8,4,2),
        SMART("smart_link","Nexo N-2",Family.SMART,Energy.CELL,4.5f,12,22,6,32,12,0,7,4,2),
        INDUSTRIAL_RAM("industrial_ram","Prensa H-3",Family.BLUNT,Energy.NONE,5.5f,3,26,0,0,22,0,8,2,2),
        ION_DRIVER("ion_driver","Inductor Q-9",Family.TECH,Energy.CELL,9f,14,32,3,44,24,30,9,5,3),
        SHOCK("shock_maul","Quebrador industrial",Family.BLUNT,Energy.NONE,6f,3,30,0,0,26,0,10,3,2),
        MONO("mono_cutter","Monofilo industrial",Family.BLADE,Energy.NONE,5f,3,17,0,0,18,0,6,3,2),
        COMPACT("compact","Avispa C-7",Family.REPEATER,Energy.KINETIC,4f,10,16,12,28,13,0,6,3,2),
        PRECISION("precision","Vigía P-6",Family.SIDEARM,Energy.KINETIC,6f,18,28,4,36,18,0,9,4,3);
        public final String id,label;public final Family family;public final Energy energy;
        public final float damage;public final int range,interval,capacity,reload,stamina,charge,scrap,electronics,mechanicRank;
        Weapon(String id,String label,Family family,Energy energy,float damage,int range,int interval,int capacity,int reload,int stamina,int charge,int scrap,int electronics,int mechanicRank){
            this.id=id;this.label=label;this.family=family;this.energy=energy;this.damage=damage;this.range=range;this.interval=interval;this.capacity=capacity;this.reload=reload;this.stamina=stamina;this.charge=charge;this.scrap=scrap;this.electronics=electronics;this.mechanicRank=mechanicRank;
        }
        public boolean melee(){return energy==Energy.NONE;}
        public Technology technology(){return switch(family){case BLUNT,BLADE->Technology.MELEE;case TECH->Technology.TECH;case SMART->Technology.SMART;default->Technology.POWER;};}
        public boolean neuralLink(){return technology()==Technology.SMART;}
        public boolean pulseCharge(){return technology()==Technology.TECH;}
        public Rules.Role sponsor(){return this==INDUSTRIAL_RAM?Rules.Role.A:this==ION_DRIVER?Rules.Role.B:null;}
        public static Weapon parse(String id){for(var w:values())if(w.id.equals(id))return w;return null;}
    }
    public static final int STAMINA_MAX=100,CONTRACT_TICKS=12000,REST_TICKS=2400;
    public static int ammoCost(Weapon w,boolean efficient){return w.melee()?0:w.family==Family.REPEATER?3:w.family==Family.TECH&&!efficient?2:1;}
    public static Weapon npcWeapon(String identity){
        return switch(identity){case "A01"->Weapon.INDUSTRIAL_RAM;case "A02"->Weapon.SCATTER;case "A03"->Weapon.REPEATER;case "A04"->Weapon.SIDEARM;case "B01"->Weapon.MONO;case "B02"->Weapon.SHOCK;case "B03"->Weapon.COMPACT;case "B04"->Weapon.TECH;default->null;};
    }
    public static int npcReserve(Weapon w){return w.melee()?0:w.capacity*2;}
    public static boolean canNpcAct(Weapon w,int magazine,long now,long last){return (w.melee()||magazine>=ammoCost(w,false))&&now-last>=w.interval;}
    public static int loaded(int magazine,int available,int capacity){return Math.max(0,Math.min(available,capacity-magazine));}
    public static float damage(Weapon w,double distance,boolean focus,boolean heavy,boolean blade){
        if(distance<0||distance>w.range)return 0;
        double value=w.damage;
        if(w.family==Family.SCATTER&&distance>3)value*=.65;
        if(w.family==Family.BLUNT&&heavy)value+=1;
        if(w.family==Family.BLADE&&blade)value+=.75;
        if(focus&&(w.family==Family.SIDEARM||w.family==Family.TECH))value*=1.25;
        return (float)value;
    }
    public static boolean rival(Rules.Role sponsor,Rules.Role target){return sponsor!=null&&target!=null&&sponsor.rival(target);}
    public static int staminaCost(Weapon w,boolean heavy,boolean burst){return Math.max(5,w.stamina-(heavy&&(w.family==Family.BLUNT||w.family==Family.SCATTER)?5:0)-(burst&&w.family==Family.REPEATER?4:0));}
}
