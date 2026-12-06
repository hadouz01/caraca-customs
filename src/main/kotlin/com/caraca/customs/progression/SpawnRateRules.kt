package com.caraca.customs.progression

import com.caraca.customs.config.SpawnGroupConfigEntry

/**
 * Spawn rate multiplier of a [SpawnGroup] for each tier, following its [SpawnGroupConfigEntry]: blocked before the start
 * tier (the interval tiers get the early rate, halved for each tier further back), the max multiplier from it, going down
 * in equal steps to the reduced rate when there's a reduction. Like start tier 4, max 3, interval 2 and a reduction to 1
 * at tier 6: 0, 0.375, 0.75, 3, 2 and 1.
 *
 * @author hadouz01
 * @since 1.2.0
 */
object SpawnRateRules {

    /**
     * Calculates a group's spawn rate multiplier at a tier.
     *
     * @param entry Spawn rules of the group.
     * @param tier Player tier.
     * @return The multiplier applied to the species' original spawn rate. `0` means it can't spawn.
     */
    fun multiplierAt(entry: SpawnGroupConfigEntry, tier: Int): Float {
        val start = entry.startTier
        val max = entry.maxSpawnRateMultiplier

        if (tier < start) {
            val tiersBefore = start - tier
            if (tiersBefore > entry.reducedRateInterval) return 0.0f
            var rate = max * entry.earlyTierSpawnRate
            repeat(tiersBefore - 1) { rate /= 2 }
            return rate
        }

        val reduceTier = entry.reduceSpawnRateTier
        val reduced = entry.maxReducedSpawnRate
        if (reduceTier <= start || reduced <= 0.0f) return max
        if (tier >= reduceTier) return reduced

        val stepReduction = (max - reduced) / (reduceTier - start)
        return max - stepReduction * (tier - start)
    }
}
