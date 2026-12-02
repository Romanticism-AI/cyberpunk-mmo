package dev.cyberspace.workshop;

import dev.cyberspace.core.CombatRules.Weapon;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Temporary game audio: distinct palette per weapon family, shared by NPC and player. */
final class CombatEffects {
    private CombatEffects(){}
    static void play(ServerLevel level,Vec3 origin,Weapon w){
        var sound=switch(w.family){
            case BLUNT->SoundEvents.ANVIL_LAND;case BLADE->SoundEvents.PLAYER_ATTACK_SWEEP;
            case SIDEARM->SoundEvents.FIREWORK_ROCKET_BLAST;case REPEATER->SoundEvents.PISTON_EXTEND;
            case SCATTER->SoundEvents.FIREWORK_ROCKET_LARGE_BLAST;case TECH->SoundEvents.BEACON_POWER_SELECT;case SMART->SoundEvents.AMETHYST_BLOCK_CHIME;
        };
        level.playSound(null,origin.x,origin.y,origin.z,sound,SoundSource.PLAYERS,.28f,w.family==dev.cyberspace.core.CombatRules.Family.TECH?1.4f:1.0f);
    }
}
