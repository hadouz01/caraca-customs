package com.caraca.customs.chatter

import com.cobblemon.mod.common.api.pokemon.stats.Stat
import com.cobblemon.mod.common.api.pokemon.stats.Stats
import com.cobblemon.mod.common.pokemon.Pokemon
import net.minecraft.nbt.CompoundTag
import net.minecraft.resources.ResourceLocation
import java.util.UUID

/**
 * What a Pokémon remembers of its last battle, kept in its own saved data (`caraca_chatter`), so it's still there after
 * a restart and follows the Pokémon to other players: the foe, how it compared to this Pokémon, how the battle ended and
 * whether the foe was caught afterwards.
 *
 * @property foe Species of the foe.
 * @property foeId Id of the foe, to notice when it's caught.
 * @property traits How the foe compared, like `more_speed` or `smaller` ([ChatterTraits]).
 * @property won Whether this Pokémon's side won.
 * @property caught Whether the trainer caught the foe afterwards.
 * @property time Game time of the battle's end.
 * @property recalls How many times the Pokémon already talked about it.
 *
 * @author hadouz01
 * @since 1.8.0
 */
data class ChatterMemory(
    val foe: ResourceLocation,
    val foeId: UUID,
    val traits: Set<String>,
    val won: Boolean,
    val caught: Boolean,
    val time: Long,
    val recalls: Int
) {

    /**
     * Writes it into a Pokémon's saved data.
     *
     * @param pokemon Pokémon remembering it.
     */
    fun save(pokemon: Pokemon) {
        val tag = CompoundTag()
        tag.putString("foe", foe.toString())
        tag.putUUID("foe_id", foeId)
        tag.putString("traits", traits.joinToString(","))
        tag.putBoolean("won", won)
        tag.putBoolean("caught", caught)
        tag.putLong("time", time)
        tag.putInt("recalls", recalls)
        pokemon.persistentData.put(KEY, tag)
    }

    companion object {
        private const val KEY = "caraca_chatter"

        /**
         * Reads a Pokémon's memory.
         *
         * @param pokemon Pokémon to read.
         * @return Its memory, or `null` when it has none.
         */
        fun of(pokemon: Pokemon): ChatterMemory? {
            if (!pokemon.persistentData.contains(KEY)) return null
            val tag = pokemon.persistentData.getCompound(KEY)
            return runCatching {
                ChatterMemory(
                    ResourceLocation.parse(tag.getString("foe")),
                    tag.getUUID("foe_id"),
                    tag.getString("traits").split(',').filter { it.isNotEmpty() }.toSet(),
                    tag.getBoolean("won"),
                    tag.getBoolean("caught"),
                    tag.getLong("time"),
                    tag.getInt("recalls")
                )
            }.getOrNull()
        }

        /**
         * Forgets a Pokémon's memory.
         *
         * @param pokemon Pokémon to clear.
         */
        fun forget(pokemon: Pokemon) {
            pokemon.persistentData.remove(KEY)
        }
    }
}

/**
 * How a foe compares to the Pokémon that faced it, for the `foe` condition of lines: `more_<stat>` / `less_<stat>` for
 * each stat (`hp`, `attack`, `defense`, `sp_attack`, `sp_defense`, `speed`) at least a quarter apart, `bigger` /
 * `smaller` at half again the height, and `higher_level` / `lower_level` at [LEVEL_GAP] levels.
 *
 * @author hadouz01
 * @since 1.8.0
 */
object ChatterTraits {

    private const val STAT_RATIO = 1.25
    private const val SIZE_RATIO = 1.5
    private const val LEVEL_GAP = 5

    private val STATS: Map<Stat, String> = mapOf(
        Stats.HP to "hp",
        Stats.ATTACK to "attack",
        Stats.DEFENCE to "defense",
        Stats.SPECIAL_ATTACK to "sp_attack",
        Stats.SPECIAL_DEFENCE to "sp_defense",
        Stats.SPEED to "speed"
    )

    /**
     * Compares a foe to a Pokémon.
     *
     * @param self Pokémon remembering the foe, as it was in battle.
     * @param foe The foe, as it was in battle.
     */
    fun compare(self: Pokemon, foe: Pokemon): Set<String> {
        val traits = HashSet<String>()
        STATS.forEach { (stat, name) ->
            val mine = self.getStat(stat).coerceAtLeast(1).toDouble()
            val theirs = foe.getStat(stat).coerceAtLeast(1).toDouble()
            if (theirs >= mine * STAT_RATIO) traits += "more_$name"
            if (mine >= theirs * STAT_RATIO) traits += "less_$name"
        }
        val myHeight = heightOf(self)
        val theirHeight = heightOf(foe)
        if (theirHeight >= myHeight * SIZE_RATIO) traits += "bigger"
        if (myHeight >= theirHeight * SIZE_RATIO) traits += "smaller"
        if (foe.level - self.level >= LEVEL_GAP) traits += "higher_level"
        if (self.level - foe.level >= LEVEL_GAP) traits += "lower_level"
        return traits
    }

    private fun heightOf(pokemon: Pokemon): Double = (pokemon.form.height * pokemon.scaleModifier).toDouble().coerceAtLeast(0.1)
}

/**
 * Events lines can be about, in their `when.event`.
 *
 * @author hadouz01
 * @since 1.8.0
 */
object ChatterEvents {

    /**
     * Right after winning a battle.
     */
    const val JUST_WON = "just_won"

    /**
     * Later, remembering a foe it beat that stood out in something ([ChatterTraits]).
     */
    const val REMEMBER_WON = "remember_won"

    /**
     * Right after losing a battle.
     */
    const val JUST_LOST = "just_lost"

    /**
     * Back on its feet after losing to a foe that wasn't caught.
     */
    const val LOST_UNCAUGHT = "lost_uncaught"

    /**
     * Back on its feet after losing to a foe the trainer then caught.
     */
    const val LOST_CAUGHT = "lost_caught"

    /**
     * A couple of levels from evolving by level.
     */
    const val NEAR_EVOLUTION = "near_evolution"

    /**
     * Just sent out of its ball, out of battle.
     */
    const val SENT_OUT = "sent_out"

    /**
     * Sent out for the first time since it was healed (potion, Healing Machine, berry...).
     */
    const val SENT_OUT_HEALED = "sent_out_healed"

    /**
     * Sent out for the first time since it fainted and got back on its feet.
     */
    const val SENT_OUT_REVIVED = "sent_out_revived"

    /**
     * Just sent out into a battle, with the opponent in front of it as `{foe}`.
     */
    const val SENT_INTO_BATTLE = "sent_into_battle"

    /**
     * At the start of a turn, talking about how the battle is going, with the foe in front of it as `{foe}`
     * ([ChatterBattleState]).
     */
    const val IN_BATTLE = "in_battle"
}

/**
 * What happened to a Pokémon's health since it last went out of its ball, kept in its saved data
 * (`caraca_chatter_recovery`) until the next send-out reads it: fainted in battle, healed or brought back from fainting.
 * Fainting or being revived is never overwritten by a plain heal.
 *
 * @author hadouz01
 * @since 1.8.0
 */
object ChatterRecovery {

    private const val KEY = "caraca_chatter_recovery"

    /**
     * Fainted at the end of a battle.
     */
    const val FAINTED = "fainted"

    /**
     * Brought back from fainting by an item or a heal.
     */
    const val REVIVED = "revived"

    /**
     * Healed while hurt or with a status.
     */
    const val HEALED = "healed"

    /**
     * Marks what happened to a Pokémon.
     *
     * @param pokemon Pokémon it happened to.
     * @param kind [FAINTED], [REVIVED] or [HEALED].
     */
    fun mark(pokemon: Pokemon, kind: String) {
        val current = pokemon.persistentData.getString(KEY)
        if (kind == HEALED && (current == FAINTED || current == REVIVED)) return
        pokemon.persistentData.putString(KEY, kind)
    }

    /**
     * Reads and clears what happened to a Pokémon.
     *
     * @param pokemon Pokémon being sent out.
     * @return What happened, or `null` for nothing.
     */
    fun take(pokemon: Pokemon): String? {
        val kind = pokemon.persistentData.getString(KEY).takeIf { it.isNotEmpty() }
        pokemon.persistentData.remove(KEY)
        return kind
    }
}
