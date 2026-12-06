package com.caraca.customs.chatter

import com.cobblemon.mod.common.api.battles.model.PokemonBattle
import com.cobblemon.mod.common.api.battles.model.actor.BattleActor
import com.cobblemon.mod.common.api.pokemon.stats.Stat
import com.cobblemon.mod.common.battles.BattleRegistry
import com.cobblemon.mod.common.battles.ShowdownInterpreter
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import java.util.UUID

/**
 * Lines a trainer's Pokémon say during their own battles, watched every [CHECK_TICKS] ticks:
 *
 * - `hit`: right after a foe's move hits it. A drop in health, a lowered stat or a new status counts as a hit, and the
 *   last move the battle ran ([ShowdownInterpreter.lastCauser]) tells which foe and move did it. `hit` is `weak` (less
 *   than [WEAK_SHARE] of its health), `strong` ([STRONG_SHARE] or more), `normal`, or `none` when the move did no damage;
 *   `foe_effect` is `lowered_<stat>` for each stat it lowered and the status it gave (`poison`, `burn`, `paralysis`,
 *   `sleep`, `freeze`); `foe_move` the move's id, like `sandattack`; `move_hit` how that move worked against it.
 * - `in_battle`: at the start of a turn, about how the battle is going.
 *
 * Both get how the battle stands right now ([ChatterBattleState]) and `{foe}` is the Pokémon that used the move or the
 * one in front of it. They only come once the fight silence is over
 * ([com.caraca.customs.config.ConfigData.chatterFightCooldownSeconds]), and then only [CHANCE] of the time for hits and
 * [TURN_CHANCE] for turns.
 *
 * @author hadouz01
 * @since 1.8.0
 */
object ChatterBattle {

    /**
     * Event of the lines about a hit.
     */
    const val HIT = "hit"

    private const val CHECK_TICKS = 2
    private const val WEAK_SHARE = 0.1
    private const val STRONG_SHARE = 0.4
    private const val CHANCE = 0.6
    private const val TURN_CHANCE = 0.5
    private const val MOVE_MESSAGE = "move"
    private val STATUSES = mapOf("psn" to "poison", "tox" to "poison", "brn" to "burn", "par" to "paralysis", "slp" to "sleep", "frz" to "freeze")

    private class Snapshot(val health: Int, val status: String?, val stats: Map<Stat, Int>)

    private val snapshots = HashMap<UUID, Snapshot>()
    private val turns = HashMap<UUID, Int>()
    private var ticks = 0

    /**
     * Looks at every battle a player is in, reacting to the hits their Pokémon just took and to new turns.
     *
     * @param server Running server.
     */
    fun tick(server: MinecraftServer) {
        if (++ticks % CHECK_TICKS != 0) return
        val now = server.overworld().gameTime
        val active = HashSet<UUID>()
        val battles = HashSet<UUID>()
        server.playerList.players.forEach { player ->
            val battle = BattleRegistry.getBattleByParticipatingPlayer(player) ?: return@forEach
            val actor = battle.getActor(player) ?: return@forEach
            battles += battle.battleId
            var spoke = false
            actor.activePokemon.mapNotNull { it.battlePokemon }.forEach { mine ->
                active += mine.uuid
                if (checkHit(battle, actor, player, mine, now)) spoke = true
            }
            val turn = battle.turn
            val seen = turns.put(battle.battleId, turn) ?: turn
            if (turn > seen && !spoke) talkAbout(battle, actor, player, now)
        }
        snapshots.keys.retainAll(active)
        turns.keys.retainAll(battles)
    }

    /**
     * Notices whether a Pokémon was just hit and maybe talks about it.
     *
     * @return Whether it said something.
     */
    private fun checkHit(battle: PokemonBattle, actor: BattleActor, player: ServerPlayer, mine: BattlePokemon, now: Long): Boolean {
        val after = Snapshot(mine.health, statusOf(mine), HashMap(mine.statChanges))
        val before = snapshots.put(mine.uuid, after) ?: return false
        val damage = before.health - after.health
        val effects = HashSet<String>()
        after.stats.forEach { (stat, value) ->
            if (value < (before.stats[stat] ?: 0)) ChatterBattleState.STAT_NAMES[stat.showdownId]?.let { effects += "lowered_$it" }
        }
        after.status?.takeIf { it != before.status }?.let { effects += it }
        if (damage <= 0 && effects.isEmpty()) return false
        val cause = ShowdownInterpreter.lastCauser[battle.battleId]?.takeIf { it.id == MOVE_MESSAGE } ?: return false
        val foe = cause.battlePokemon(0, battle)?.takeIf { it.actor != actor } ?: return false
        if (ChatterCooldowns.isQuiet(mine.uuid, now, fight = true)) return false
        if (player.server.overworld().random.nextDouble() >= CHANCE) return false
        val share = damage.toDouble() / mine.maxHealth.coerceAtLeast(1)
        val move = cause.effectAt(1)?.id?.lowercase()
        val values = mapOf(
            "hit" to setOf(
                when {
                    damage <= 0 -> "none"
                    share < WEAK_SHARE -> "weak"
                    share >= STRONG_SHARE -> "strong"
                    else -> "normal"
                }
            ),
            "foe_effect" to effects,
            "foe_move" to setOfNotNull(move),
            "move_hit" to setOfNotNull(move?.let { ChatterBattleState.moveHitOf(it, mine.effectedPokemon) })
        ) + ChatterBattleState.valuesOf(battle, mine, foe)
        return ChatterSpeaker.reactToHit(mine.effectedPokemon, player, foe, values, now)
    }

    /**
     * At the start of a turn, lets one of the trainer's active Pokémon out of its fight silence talk about how the battle
     * is going, [TURN_CHANCE] of the time.
     */
    private fun talkAbout(battle: PokemonBattle, actor: BattleActor, player: ServerPlayer, now: Long) {
        val random = player.server.overworld().random
        if (random.nextDouble() >= TURN_CHANCE) return
        val ready = actor.activePokemon.mapNotNull { it.battlePokemon }
            .filter { it.health > 0 && !ChatterCooldowns.isQuiet(it.uuid, now, fight = true) }
        if (ready.isEmpty()) return
        val mine = ready[random.nextInt(ready.size)]
        val foe = ChatterBattleState.foeOf(battle, mine) ?: return
        ChatterSpeaker.reactToTurn(mine.effectedPokemon, player, foe, ChatterBattleState.valuesOf(battle, mine, foe), now)
    }

    private fun statusOf(pokemon: BattlePokemon): String? =
        pokemon.effectedPokemon.status?.status?.showdownName?.let { STATUSES[it] }
}
