package com.caraca.customs.chatter

import com.cobblemon.mod.common.api.battles.model.PokemonBattle
import com.cobblemon.mod.common.api.moves.Moves
import com.cobblemon.mod.common.api.types.ElementalType
import com.cobblemon.mod.common.battles.ai.strongBattleAI.AIUtility
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon
import com.cobblemon.mod.common.pokemon.Pokemon

/**
 * How a battle stands for one of the trainer's Pokémon right now, for the lines it says in battle: its foe's health,
 * which side is ahead, how their types hit each other and the stat stages of both. Read again on every line, so a
 * Pokémon that was winning a turn ago can be losing now.
 *
 * @author hadouz01
 * @since 1.10.6
 */
object ChatterBattleState {

    private const val AHEAD_RATIO = 1.5
    private const val LONG_TURNS = 10
    private const val SUPER = 2.0
    private const val RESISTED = 0.5

    /**
     * Showdown ids of the stats stages can change, by the names lines use.
     */
    val STAT_NAMES = mapOf(
        "atk" to "attack", "def" to "defense", "spa" to "sp_attack", "spd" to "sp_defense", "spe" to "speed",
        "accuracy" to "accuracy", "evasion" to "evasion"
    )

    /**
     * The foe in front of a Pokémon: the first active Pokémon of the other side, or its first Pokémon when none is out yet.
     *
     * @param battle Battle it's in.
     * @param mine The trainer's Pokémon.
     */
    fun foeOf(battle: PokemonBattle, mine: BattlePokemon): BattlePokemon? {
        val own = battle.actors.firstOrNull { actor -> actor.pokemonList.any { it.uuid == mine.uuid } } ?: return null
        val opponents = own.getSide().getOppositeSide()
        return opponents.activePokemon.firstNotNullOfOrNull { it.battlePokemon }
            ?: opponents.actors.firstNotNullOfOrNull { it.pokemonList.firstOrNull() }
    }

    /**
     * Values battle lines can ask for:
     *
     * - `foe_health`: the foe's health, in the bands of `health` ([ChatterContext.healthBandOf]).
     * - `battle`: `winning`, `losing` or `even`, by the health share left on each side ([AHEAD_RATIO] apart), plus
     *   `last_stand` when the Pokémon is the last one standing on its side and `foe_last` when the other side has one left
     *   (never in wild battles, where it always does).
     * - `my_hit`, `foe_hit`: how the best of one's types hits the other: `super`, `normal`, `resisted` or `immune`.
     * - `stage`, `foe_stage`: `raised_<stat>` and `lowered_<stat>` for each stat stage changed ([STAT_NAMES]).
     * - `turn`: `start` (first turn), `long` ([LONG_TURNS] turns or more) or `middle`.
     *
     * Without a foe only `battle`, `stage` and `turn` are there.
     *
     * @param battle Battle it's in.
     * @param mine The trainer's Pokémon.
     * @param foe The foe in front of it.
     */
    fun valuesOf(battle: PokemonBattle, mine: BattlePokemon, foe: BattlePokemon?): Map<String, Set<String>> {
        val values = HashMap<String, Set<String>>()
        values["battle"] = standingOf(battle, mine)
        values["stage"] = stagesOf(mine)
        values["turn"] = setOf(
            when {
                battle.turn <= 1 -> "start"
                battle.turn >= LONG_TURNS -> "long"
                else -> "middle"
            }
        )
        if (foe != null) {
            values["foe_health"] = setOf(ChatterContext.healthBandOf(foe.health, foe.maxHealth))
            values["foe_stage"] = stagesOf(foe)
            values["my_hit"] = setOf(bestHitOf(mine.effectedPokemon, foe.effectedPokemon))
            values["foe_hit"] = setOf(bestHitOf(foe.effectedPokemon, mine.effectedPokemon))
        }
        return values
    }

    /**
     * How a move worked against a Pokémon, like `my_hit`, or `null` for a move the game doesn't know.
     *
     * @param move Showdown id of the move, like `sandattack`.
     * @param defender Pokémon it hit.
     */
    fun moveHitOf(move: String, defender: Pokemon): String? = Moves.getByName(move)?.let { hitOf(it.elementalType, defender) }

    /**
     * How a type hits a Pokémon: `super` (2× or more), `normal`, `resisted` (½× or less) or `immune`.
     *
     * @param type Type of the attack.
     * @param defender Pokémon hit.
     */
    fun hitOf(type: ElementalType, defender: Pokemon): String = nameOf(multiplierOf(type, defender))

    private fun bestHitOf(attacker: Pokemon, defender: Pokemon): String =
        nameOf(attacker.types.maxOfOrNull { multiplierOf(it, defender) } ?: 1.0)

    private fun multiplierOf(type: ElementalType, defender: Pokemon): Double =
        defender.types.fold(1.0) { total, defending -> total * AIUtility.getDamageMultiplier(type, defending) }

    private fun nameOf(multiplier: Double): String = when {
        multiplier <= 0.0 -> "immune"
        multiplier >= SUPER -> "super"
        multiplier <= RESISTED -> "resisted"
        else -> "normal"
    }

    private fun standingOf(battle: PokemonBattle, mine: BattlePokemon): Set<String> {
        val own = battle.actors.firstOrNull { actor -> actor.pokemonList.any { it.uuid == mine.uuid } } ?: return emptySet()
        val side = own.getSide()
        val ours = side.actors.flatMap { it.pokemonList }.filter { it.health > 0 }
        val theirs = side.getOppositeSide().actors.flatMap { it.pokemonList }.filter { it.health > 0 }
        val ourShare = ours.sumOf { it.health.toDouble() / it.maxHealth.coerceAtLeast(1) }
        val theirShare = theirs.sumOf { it.health.toDouble() / it.maxHealth.coerceAtLeast(1) }
        val standing = HashSet<String>()
        standing += when {
            ourShare >= theirShare * AHEAD_RATIO -> "winning"
            theirShare >= ourShare * AHEAD_RATIO -> "losing"
            else -> "even"
        }
        if (ours.size == 1 && ours.first().uuid == mine.uuid) standing += "last_stand"
        if (!battle.isPvW && theirs.size == 1) standing += "foe_last"
        return standing
    }

    private fun stagesOf(pokemon: BattlePokemon): Set<String> = pokemon.statChanges.mapNotNullTo(HashSet()) { (stat, value) ->
        val name = STAT_NAMES[stat.showdownId] ?: return@mapNotNullTo null
        when {
            value > 0 -> "raised_$name"
            value < 0 -> "lowered_$name"
            else -> null
        }
    }
}
