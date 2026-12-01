package dev.cyberspace.core;

/** Fictional game state machine, with no real-world ballistics parameters. */
public final class TechnologyRules {
    private TechnologyRules(){}
    public enum Route { DIRECT, REFLECTOR, PHASE_SCREEN }
    public static final int GUIDED_DELAY=8, LOCK_GRACE=10;
    public static int acquisition(boolean trained){return trained?8:16;}
    public static boolean locked(long now,long acquiredAt,long lastSeen,boolean trained){
        return now>=acquiredAt&&now-acquiredAt>=acquisition(trained)&&now>=lastSeen&&now-lastSeen<=LOCK_GRACE;
    }
    public static boolean synchronizedPulse(long now,long ready,boolean trained){return trained&&now>=ready&&now-ready<=6;}
    public static float factor(Route route,boolean synchronizedPulse){
        return (route==Route.REFLECTOR?.75f:route==Route.PHASE_SCREEN?.80f:1f)*(synchronizedPulse?1.15f:1f);
    }
}
