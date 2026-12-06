package com.caraca.customs.progression

import com.caraca.customs.config.Feature
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.player.Player

/**
 * Tier a placed Poké Snack spawns for, used to apply the tier spawn cap to its spawns.
 *
 * - While players share tiers, it's the world's tier, wherever the players are.
 * - Otherwise, it's the highest tier among the players up to [RANGE] blocks (one chunk) away from the snack. When no
 *   player is that close, it's the tier of the nearest player in the snack's dimension, and tier 1 when there's none.
 *
 * Spawn levels follow the strongest party Pokémon of those same players: the ones up to [RANGE] blocks away, or the
 * nearest one (also while players share tiers).
 *
 * Spectators are ignored. Both are worked out once per game tick, since Cobblemon asks for them for every spawn detail
 * of a spawn attempt.
 *
 * @param level Dimension the snack is placed in.
 * @param pos Position of the snack.
 *
 * @author hadouz01
 * @since 1.7.1
 */
class SnackSpawnTier(private val level: ServerLevel, private val pos: BlockPos) {

    companion object {
        private const val RANGE = 16.0
    }

    private var cachedAt = Long.MIN_VALUE
    private var cachedTier = 1
    private var cachedStrongest: Int? = null

    /**
     * Gets the tier the snack spawns for right now.
     *
     * @return The tier, from 1 to the tier count.
     */
    fun current(): Int {
        refresh()
        return cachedTier
    }

    /**
     * Gets the level of the strongest party Pokémon of the players the snack spawns for.
     *
     * @return The level, or `null` when there's no player or no Pokémon.
     */
    fun strongestLevel(): Int? {
        refresh()
        return cachedStrongest
    }

    private fun refresh() {
        val time = level.gameTime
        if (time == cachedAt) return
        val players = playersAround()
        cachedTier = when {
            Feature.SHARED_TIERING.isEnabled -> PlayerTiers.tierFor(SharedPokedex.sharedCount())
            else -> players.maxOfOrNull { PlayerTiers.cachedTier(it.uuid) } ?: 1
        }
        cachedStrongest = players.mapNotNull(TierSpawnLevels::strongestLevelOf).maxOrNull()
        cachedAt = time
    }

    private fun playersAround(): List<ServerPlayer> {
        val center = pos.center
        val players = level.players().filterNot(Player::isSpectator)
        val nearby = players.filter { it.distanceToSqr(center) <= RANGE * RANGE }
        if (nearby.isNotEmpty()) return nearby
        return listOfNotNull(players.minByOrNull { it.distanceToSqr(center) })
    }
}
