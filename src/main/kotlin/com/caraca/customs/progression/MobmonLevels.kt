package com.caraca.customs.progression

import com.caraca.customs.config.Feature
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.boss.enderdragon.EnderDragon
import net.minecraft.world.entity.boss.wither.WitherBoss
import net.minecraft.world.entity.monster.warden.Warden

/**
 * Levels of Gunch's Mobmon mobs: the Pokémon paired with a mob gets a level from the spawn levels of the players around
 * it ([TierSpawnLevels]), the same tier and strongest party Pokémon a Poké Snack would use ([SnackSpawnTier]), or the
 * world's tier while players share tiers. Bosses (the Ender Dragon, the Wither and the Warden) keep Mobmon's level, and so does everything
 * while tier spawn levels are off.
 *
 * @author hadouz01
 * @since 1.10.3
 */
object MobmonLevels {

    /**
     * Level of the Pokémon paired with a mob.
     *
     * @param mob Mob it's paired with.
     * @param mobmonLevel Level Mobmon picked.
     */
    @JvmStatic
    fun levelFor(mob: Mob, mobmonLevel: Int): Int {
        if (!Feature.SPAWN_LEVELS.isEnabled || isBoss(mob)) return mobmonLevel
        val level = mob.level() as? ServerLevel ?: return mobmonLevel
        val around = SnackSpawnTier(level, mob.blockPosition())
        return TierSpawnLevels.rollLevel(around.current(), around.strongestLevel())
    }

    private fun isBoss(mob: Mob): Boolean = mob is EnderDragon || mob is WitherBoss || mob is Warden
}
