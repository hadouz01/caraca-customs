package com.caraca.customs.progression

import com.caraca.customs.config.DynamicConfig
import com.caraca.customs.config.Feature
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.util.party
import net.minecraft.server.level.ServerPlayer
import kotlin.math.max
import kotlin.random.Random

/**
 * Spawn level window of a tier, in levels.
 *
 * @property levels Every level a natural spawn can have, from [TierSpawnLevels.MINIMUM_LEVEL] to the tier's maximum.
 * @property average Levels that spawn the most.
 *
 * @author hadouz01
 * @since 1.4.0
 */
data class SpawnLevelWindow(val levels: IntRange, val average: IntRange)

/**
 * Levels of natural spawns around a player, following the player's strongest party Pokémon inside the tier's limits.
 *
 * Spawns go from level [MINIMUM_LEVEL] up to the tier's level cap plus a quarter of it, never past Cobblemon's max
 * level. The levels up to [ConfigData.averageSpawnLevelRange] below and above the strongest party Pokémon are the most
 * common and get at least [ConfigData.averageSpawnLevelChance] of the spawns. Outside them they fade down to
 * [EDGE_WEIGHT] the same way on both sides. A level 12 Pokémon in tier 1 (cap 20) gets spawns from 3 to 25, mostly 6 to
 * 18. The window is the one of the tier the strongest party Pokémon is in when that's lower than the player's tier (user
 * rule: tier 3 with a level 25 Pokémon, caps 15, 30 and 45, uses tier 2's window). Pokémon of earlier tiers than that
 * have the band around the cap of the tier before it: with the strongest in tier 3, tier 1 and 2 ones spawn near 30;
 * with it in tier 2, tier 1 ones spawn near 15 and tier 2 and 3 ones around the strongest. A band that ends under a
 * species' evolution level moves up to start at it (a Charizard never spawns under 36).
 * No Pokémon spawns below the level it evolves at ([EvolutionLevels]).
 *
 * @author hadouz01
 * @since 1.4.0
 */
object TierSpawnLevels {

    /**
     * Lowest level anything spawns at, in every tier (user rule).
     */
    const val MINIMUM_LEVEL = 3

    /**
     * Weight of the minimum and maximum spawn levels compared to the closest level of the average band.
     */
    private const val EDGE_WEIGHT = 0.1

    /**
     * Share of the level cap a spawn can go above it.
     */
    private const val ABOVE_CAP_SHARE = 0.25

    /**
     * Highest level a tier with a given level cap can spawn.
     *
     * @param levelCap The tier's level cap.
     * @return The cap plus a quarter of it, at most Cobblemon's max level.
     */
    fun maximumLevelFor(levelCap: Int): Int {
        val highest = levelCap + (levelCap * ABOVE_CAP_SHARE).toInt()
        return highest.coerceIn(max(1, levelCap), max(levelCap, PlayerTiers.maxLevel))
    }

    /**
     * Every level a tier can spawn.
     *
     * @param tier Tier from 1 to [PlayerTiers.tierCount].
     */
    fun levelsFor(tier: Int): IntRange {
        val highest = maximumLevelFor(PlayerTiers.levelCapFor(tier.coerceIn(1, PlayerTiers.tierCount)))
        return MINIMUM_LEVEL.coerceAtMost(highest)..highest
    }

    /**
     * Tier a level falls in: the first one whose level cap reaches it, the last tier past every cap.
     *
     * @param level Level to place.
     */
    fun tierOfLevel(level: Int): Int =
        (1..PlayerTiers.tierCount).firstOrNull { level <= PlayerTiers.levelCapFor(it) } ?: PlayerTiers.tierCount

    /**
     * Tier the spawn levels follow: the player's tier, or the tier the strongest party Pokémon is in when that's lower
     * (user rule: a trainer in tier 3 whose strongest Pokémon is level 25 gets the levels of tier 2).
     *
     * @param tier Tier of the player.
     * @param strongest Level of the strongest party Pokémon, `null` for an empty party.
     */
    fun effectiveTierFor(tier: Int, strongest: Int?): Int = minOf(tier, tierOfLevel(strongest ?: MINIMUM_LEVEL)).coerceAtLeast(1)

    /**
     * Builds the spawn level window around the strongest party Pokémon, inside the tier that Pokémon is in
     * ([effectiveTierFor]).
     *
     * @param tier Tier from 1 to [PlayerTiers.tierCount].
     * @param strongest Level of the strongest party Pokémon, `null` for an empty party (counts as [MINIMUM_LEVEL]).
     * @param pokemonTier Tier the Pokémon belongs to, `null` when it has none. One from an earlier tier than the effective
     * one gets its average band around the level cap of the tier before it instead of around the strongest party Pokémon.
     * @return The level window.
     */
    fun windowFor(tier: Int, strongest: Int?, pokemonTier: Int? = null): SpawnLevelWindow {
        val effective = effectiveTierFor(tier, strongest)
        val levels = levelsFor(effective)
        val behind = pokemonTier != null && pokemonTier < effective
        val center = (if (behind) PlayerTiers.levelCapFor(effective - 1) else strongest ?: levels.first).coerceIn(levels)
        val range = DynamicConfig.data.averageSpawnLevelRange
        val average = (center - range).coerceIn(levels)..(center + range).coerceIn(levels)
        return SpawnLevelWindow(levels, average)
    }

    /**
     * Chance of each level of a window being rolled.
     *
     * @param window Window to roll in.
     * @return Every level of the window with its chance, adding up to 1.
     */
    fun chancesFor(window: SpawnLevelWindow): List<Pair<Int, Double>> {
        val average = window.average
        val below = window.levels.first until average.first
        val above = average.last + 1..window.levels.last

        val belowWeights = below.map { level -> level to fadeWeight(average.first - level, below.count()) }
        val aboveWeights = above.map { level -> level to fadeWeight(level - average.last, above.count()) }
        val tails = belowWeights + aboveWeights
        val tailWeight = tails.sumOf { it.second }

        val averageWeight = average.count().toDouble()
        val minimumShare = DynamicConfig.data.averageSpawnLevelChance.toDouble()
        val naturalShare = averageWeight / (averageWeight + tailWeight)
        val tailScale = when {
            tailWeight <= 0.0 || naturalShare >= minimumShare -> 1.0
            minimumShare >= 1.0 -> 0.0
            else -> (1 - minimumShare) / minimumShare * averageWeight / tailWeight
        }
        val total = averageWeight + tailWeight * tailScale
        val averageChances = average.map { it to 1.0 / total }
        val tailChances = tails.map { (level, weight) -> level to weight * tailScale / total }
        return (averageChances + tailChances).sortedBy { it.first }
    }

    /**
     * Weight of a level outside the average band, fading from the band down to [EDGE_WEIGHT] at the
     * window's edge.
     *
     * @param distance Levels between this one and the band.
     * @param tailSize Levels on this side of the band.
     */
    private fun fadeWeight(distance: Int, tailSize: Int): Double {
        val progress = (tailSize - distance).toDouble() / tailSize
        return EDGE_WEIGHT + (1 - EDGE_WEIGHT) * progress * progress
    }

    /**
     * Rolls the level of a natural spawn. Levels under [floor] are left out of the roll, and a floor past the tier's
     * highest level wins over it.
     *
     * @param tier Tier the Pokémon spawns for.
     * @param strongest Level of the strongest party Pokémon around, `null` for none.
     * @param floor Lowest level the species can have ([EvolutionLevels]).
     * @param pokemonTier Tier the Pokémon belongs to ([windowFor]), `null` for none.
     * @param random Random source.
     * @return The spawn level.
     */
    fun rollLevel(tier: Int, strongest: Int?, floor: Int = 1, pokemonTier: Int? = null, random: Random = Random.Default): Int {
        var window = windowFor(tier, strongest, pokemonTier)
        if (floor > window.levels.last) return floor
        if (floor > window.average.last) {
            val range = DynamicConfig.data.averageSpawnLevelRange
            window = SpawnLevelWindow(window.levels, floor..(floor + range).coerceAtMost(window.levels.last))
        }
        val chances = chancesFor(window).filter { it.first >= floor }
        var roll = random.nextDouble(chances.sumOf { it.second })
        for ((level, chance) in chances) {
            roll -= chance
            if (roll < 0) return level
        }
        return chances.last().first
    }

    /**
     * Level of the strongest Pokémon in a player's party.
     *
     * @param player Player to check.
     * @return The level, or `null` for an empty party.
     */
    fun strongestLevelOf(player: ServerPlayer): Int? = runCatching { player.party().maxOfOrNull { it.level } }.getOrNull()

    /**
     * Level of a wild alpha around a player: always the highest level of the player's tier, or the species' evolution
     * level when that's higher. Cobblemon levels alphas again near a player, from the strongest party Pokémon and the
     * species' evolution level, so that level goes through here too.
     *
     * @param pokemon The alpha.
     * @param player Player the alpha matches its level to.
     * @param level Level Cobblemon picked, `null` when it keeps the current one.
     * @return The level while spawn levels are on, otherwise [level].
     */
    @JvmStatic
    fun alphaLevelFor(pokemon: Pokemon, player: ServerPlayer, level: Int?): Int? {
        if (!Feature.SPAWN_LEVELS.isEnabled) return level
        return max(highestLevelFor(PlayerTiers.cachedTier(player.uuid)), EvolutionLevels.minimumOf(pokemon))
    }

    /**
     * Highest spawn level of a tier, the one every alpha spawns at.
     *
     * @param tier Tier of the player the Pokémon spawns around.
     */
    fun highestLevelFor(tier: Int): Int = levelsFor(tier).last
}
