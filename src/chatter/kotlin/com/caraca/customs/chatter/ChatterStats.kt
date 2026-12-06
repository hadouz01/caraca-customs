package com.caraca.customs.chatter

import com.cobblemon.mod.common.api.pokemon.stats.Stat
import com.cobblemon.mod.common.api.pokemon.stats.Stats
import com.cobblemon.mod.common.pokemon.Pokemon

/**
 * How a Pokémon was born (IVs) and how it trained (EVs), in words, never numbers, for the `iv` and `ev` conditions:
 *
 * - `iv`: `<stat>_<band>` per stat, bands `perfect` (31), `great` (26 to 30), `good` (20 to 25), `average` (11 to 19),
 *   `below` (6 to 10), `poor` (1 to 5) and `none` (0); `iv_any` has every band it has in some stat; `iv_all` is
 *   `perfect` or `none` when every stat is.
 * - `ev`: `<stat>_<band>` per stat, bands `max` (252), `high` (170 or more), `good` (85 or more), `some` and `none`;
 *   `ev_any` like `iv_any`; `ev_total` is `max` at 510, `none` at 0, `partial` otherwise.
 *
 * Stats are `hp`, `attack`, `defense`, `sp_attack`, `sp_defense` and `speed`. Lines with `iv_any` or `ev_any` name one
 * stat in that band with `{iv_stat}` or `{ev_stat}` ([nameOf]).
 *
 * @author hadouz01
 * @since 1.8.0
 */
object ChatterStats {

    private const val MAX_IV = 31
    private const val GREAT_IV = 26
    private const val GOOD_IV = 20
    private const val AVERAGE_IV = 11
    private const val BELOW_IV = 6
    private const val HIGH_EV = 170
    private const val GOOD_EV = 85
    private const val PERFECT = "perfect"
    private const val NONE = "none"
    private const val MAX_EV = 252
    private const val MAX_TOTAL_EVS = 510
    private val STATS = listOf(
        Stats.HP to "hp",
        Stats.ATTACK to "attack",
        Stats.DEFENCE to "defense",
        Stats.SPECIAL_ATTACK to "sp_attack",
        Stats.SPECIAL_DEFENCE to "sp_defense",
        Stats.SPEED to "speed"
    )
    private val NAMES = mapOf(
        "hp" to ("stamina" to "energia vital"),
        "attack" to ("physical strength" to "força física"),
        "defense" to ("toughness" to "defesa"),
        "sp_attack" to ("energy attacks" to "força especial"),
        "sp_defense" to ("guard against energy attacks" to "defesa especial"),
        "speed" to ("speed" to "velocidade")
    )

    /**
     * What `iv`, `iv_any`, `iv_all`, `ev`, `ev_any` and `ev_total` conditions can ask about a Pokémon.
     *
     * @param pokemon Pokémon to read.
     */
    fun valuesOf(pokemon: Pokemon): Map<String, Set<String>> {
        val ivs = STATS.associate { (stat, name) -> name to ivBand(pokemon.ivs[stat] ?: 0) }
        val evs = STATS.associate { (stat, name) -> name to evBand(pokemon.evs[stat] ?: 0) }
        val total = STATS.sumOf { (stat, _) -> pokemon.evs[stat] ?: 0 }
        return mapOf(
            "iv" to ivs.mapTo(HashSet()) { (name, band) -> "${name}_$band" },
            "iv_any" to ivs.values.toSet(),
            "iv_all" to setOf(ivs.values.toSet().singleOrNull()?.takeIf { it == PERFECT || it == NONE } ?: "mixed"),
            "ev" to evs.mapTo(HashSet()) { (name, band) -> "${name}_$band" },
            "ev_any" to evs.values.toSet(),
            "ev_total" to setOf(
                when {
                    total >= MAX_TOTAL_EVS -> "max"
                    total == 0 -> "none"
                    else -> "partial"
                }
            )
        )
    }

    /**
     * Stats of a Pokémon whose IVs or EVs fall in some bands.
     *
     * @param pokemon Pokémon to read.
     * @param ev Whether to read EVs instead of IVs.
     * @param bands Bands that fit.
     */
    fun statsIn(pokemon: Pokemon, ev: Boolean, bands: Set<String>): List<String> = STATS.filter { (stat, _) ->
        bandOf(pokemon, stat, ev) in bands
    }.map { it.second }

    /**
     * A stat's name in words, like "physical strength" or "força física"; Portuguese names are all feminine, so lines can
     * agree with them.
     *
     * @param stat Stat name, like `attack`.
     * @param language Language code of the trainer's client.
     */
    fun nameOf(stat: String, language: String): String {
        val (english, portuguese) = NAMES[stat] ?: return stat
        return if (language.lowercase().startsWith("pt_")) portuguese else english
    }

    private fun bandOf(pokemon: Pokemon, stat: Stat, ev: Boolean): String =
        if (ev) evBand(pokemon.evs[stat] ?: 0) else ivBand(pokemon.ivs[stat] ?: 0)

    private fun ivBand(value: Int): String = when {
        value >= MAX_IV -> PERFECT
        value >= GREAT_IV -> "great"
        value >= GOOD_IV -> "good"
        value >= AVERAGE_IV -> "average"
        value >= BELOW_IV -> "below"
        value >= 1 -> "poor"
        else -> NONE
    }

    private fun evBand(value: Int): String = when {
        value >= MAX_EV -> "max"
        value >= HIGH_EV -> "high"
        value >= GOOD_EV -> "good"
        value >= 1 -> "some"
        else -> NONE
    }
}
