package dev.cyberspace.workshop;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;

/** The fresh alpha is a designed MMO world, not a vanilla survival sandbox. */
final class AlphaWorldRules {
    private AlphaWorldRules(){}
    static long dayTime(long activeTicks){
        // Phase 0 is pre-dawn rest, phase 1 morning, phase 2 afternoon, phase 3 night.
        return activeTicks+18000L;
    }
    static BlockPos spawn(WorkshopLedger ledger){return ledger.metroEnabled()?MetroLife.SPAWN:new BlockPos(48,65,96);}
    static void configure(ServerLevel level){
        var server=level.getServer();var rules=level.getGameRules();
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false,server);
        rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false,server);
        rules.getRule(GameRules.RULE_SPAWN_RADIUS).set(0,server);
        level.setWeatherParameters(0,0,false,false);
        level.setDefaultSpawnPos(spawn(WorkshopLedger.get(level)),0);
        sync(level,WorkshopLedger.get(level));
    }
    static boolean configured(ServerLevel level,WorkshopLedger ledger){
        var rules=level.getGameRules();
        return !rules.getBoolean(GameRules.RULE_DOMOBSPAWNING)&&!rules.getBoolean(GameRules.RULE_DAYLIGHT)
            &&!rules.getBoolean(GameRules.RULE_WEATHER_CYCLE)&&rules.getInt(GameRules.RULE_SPAWN_RADIUS)==0
            &&level.getSharedSpawnPos().equals(spawn(ledger))&&level.getDayTime()==dayTime(ledger.activeTicks());
    }
    static void sync(ServerLevel level,WorkshopLedger ledger){
        if(ledger.alphaInstalled()&&level.getDayTime()!=dayTime(ledger.activeTicks()))level.setDayTime(dayTime(ledger.activeTicks()));
    }
}
