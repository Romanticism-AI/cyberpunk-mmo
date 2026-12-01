package dev.cyberspace.cyberware;

import java.util.*;

/** Stable, curated equipment by occupation. Not a new affiliation or a source of item loot. */
public final class NpcCyberware {
    private NpcCyberware(){}
    private static Cyberware.Profile build(String... ids){
        var p=Cyberware.Profile.empty();
        for(String id:ids){var change=p.install(id);if(change.result()!=Cyberware.Result.OK)throw new IllegalArgumentException("Invalid NPC loadout "+id);p=change.profile();}
        return p;
    }
    public static Cyberware.Profile worker(String role){return switch(role){
        case "LIO" -> build("arm_r2","hands_scrap");
        case "SIMA" -> build("eye_l1","hands_civil");
        case "TARO","ADA" -> build("arm_r1","hands_scrap");
        case "ROOK" -> build("leg_r1");
        case "MARA" -> build("cortex_civil");
        default -> Cyberware.Profile.empty();
    };}
    /** Historical A/B laboratory factions remain prototypes, visual styles only until roster approved. */
    public static Cyberware.Profile prototype(String id){return switch(id){
        case "A01" -> build("arm_r2","eye_scrap");
        case "A02" -> build("arm_l2","skin_scrap");
        case "A03" -> build("leg_r2","eye_scrap");
        case "A04" -> build("eye_scrap","hands_scrap");
        case "B01" -> build("arm_r3","skin_chem");
        case "B02" -> build("arm_l3","skeleton_mil");
        case "B03" -> build("leg_r3","eye_mil");
        case "B04" -> build("eye_trauma","nervous_chem");
        default -> Cyberware.Profile.empty();
    };}
    public static String visual(Cyberware.Profile p){return CyberwareNet.encode(p.appearance().values());}
    public static int workTicks(Cyberware.Profile p,int base){return Math.max(20,(int)Math.ceil(base/(1+Math.min(.8,p.stat(Cyberware.Stat.WORK_SPEED)))));}
}
