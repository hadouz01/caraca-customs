package com.caraca.customs.progression

import com.caraca.customs.config.DynamicConfig
import com.caraca.customs.config.Feature
import com.caraca.customs.constants.ExpDivisionMethod
import com.caraca.customs.constants.ExpShareMethod
import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.events.battles.BattleEndedEvent
import com.cobblemon.mod.common.api.events.pokemon.ExperienceGainedEvent
import com.cobblemon.mod.common.api.events.pokemon.PokemonCapturedEvent
import com.cobblemon.mod.common.api.pokemon.experience.BattleExperienceSource
import com.cobblemon.mod.common.api.pokemon.experience.ExperienceCalculator
import com.cobblemon.mod.common.api.pokemon.experience.SidemodExperienceSource
import com.cobblemon.mod.common.api.pokemon.stats.EvCalculator
import com.cobblemon.mod.common.api.pokemon.stats.Stat
import com.cobblemon.mod.common.api.tags.CobblemonItemTags
import com.cobblemon.mod.common.battles.BattleRegistry
import com.cobblemon.mod.common.battles.actor.PlayerBattleActor
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.pokemon.OriginalTrainerType
import com.cobblemon.mod.common.pokemon.requirements.LevelRequirement
import com.cobblemon.mod.common.util.party
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Exp. Share All: every player-owned party member earns experience when one of them defeats an opponent.
 *
 * The active Pokémon's experience, without its held item boost, is split (equally, or half for the active Pokémon) or
 * copied with a multiplier. Each member's own Lucky Egg or Exp. Share only boosts its own slice, and benched members get
 * no EVs unless they really hold an Exp. Share.
 *
 * `ExpShareAllMixin` lets every member reach the calculator, and every slice still goes through Cobblemon's experience
 * event, so the level cap and Cobblemon's battle rules still apply.
 *
 * A Pokémon captured in a battle also gives its experience to the party, as if it had been defeated (Cobblemon gives
 * nothing for captures), through the same calculator.
 *
 * @author hadouz01
 * @since 1.5.0
 */
object ExpShareAll {

    private const val BALANCED_ACTIVE_SHARE = 0.5

    /**
     * Wraps Cobblemon's experience and EV calculators once the server starts, keeping whatever calculators are already
     * there.
     */
    fun register() {
        ServerLifecycleEvents.SERVER_STARTING.register {
            val currentExperience = Cobblemon.experienceCalculator
            if (currentExperience !is ExpShareAllCalculator) {
                Cobblemon.experienceCalculator = ExpShareAllCalculator(currentExperience)
            }

            val currentEvs = Cobblemon.evYieldCalculator
            if (currentEvs !is ExpShareAllEvCalculator) {
                Cobblemon.evYieldCalculator = ExpShareAllEvCalculator(currentEvs)
            }
        }
        CobblemonEvents.BATTLE_ENDED.subscribe(Priority.NORMAL, ::awardForCaptures)
        CobblemonEvents.POKEMON_CAPTURED.subscribe(Priority.NORMAL, ::awardForFreeCaptures)
        CobblemonEvents.EXPERIENCE_GAINED_EVENT_PRE.subscribe(Priority.HIGHEST, ::awardTrainer)
    }

    /**
     * Gives the trainer Minecraft experience for the experience a Pokémon that fought earns, `trainerExpRate` points for
     * each one. Only Pokémon that faced the opponent count, so the benched ones don't pay the trainer again. It listens
     * before the level cap trims the amount, so a Pokémon at the cap still pays what it would have earned.
     */
    private fun awardTrainer(event: ExperienceGainedEvent.Pre) {
        if (!Feature.EXP_SHARE_ALL.isEnabled || event.experience <= 0) return
        val source = event.source as? BattleExperienceSource ?: return
        if (source.facedPokemon.isEmpty()) return

        val player = event.pokemon.getOwnerPlayer() ?: return
        val points = (event.experience * DynamicConfig.data.defaultExpShareConfig.trainerExpRate).roundToInt()
        if (points > 0) player.giveExperiencePoints(points)
    }

    /**
     * Gives the party the experience of the Pokémon captured in a battle, the same it would give if it had been
     * defeated. Cobblemon only rewards fainted opponents, and a captured one is still alive, so it gets nothing. The
     * experience goes through the same calculator and the same event as a victory, so the division, Lucky Egg, Exp. Share
     * and the level cap work the same way.
     */
    private fun awardForCaptures(event: BattleEndedEvent) {
        if (!event.wasCapture || !Feature.EXP_SHARE_ALL.isEnabled) return

        val captured = event.battle.actors.flatMap { it.pokemonList }.filter { it.gone && it.health > 0 }
        for (target in captured) {
            val wildTeamGone = target.actor.pokemonList.all { it.health <= 0 || it.gone }
            if (!wildTeamGone && !Cobblemon.config.awardExperienceOnBattleLoss) continue

            for (winner in target.actor.getSide().getOppositeSide().actors.filterIsInstance<PlayerBattleActor>()) {
                for (member in winner.pokemonList.filter { it.health > 0 }) {
                    val experience = Cobblemon.experienceCalculator.calculate(member, target, 1.0) * DynamicConfig.data.defaultExpShareConfig.captureExpRate
                    if (experience >= 1) winner.awardExperience(member, experience.roundToInt())
                }
            }
        }
    }

    /**
     * Gives the party the experience of a Pokémon captured outside a battle (user rule), `captureExpRate` of what it would
     * give if it had been defeated: the Pokémon sent out (or the first healthy one) is the one that would have fought, its
     * experience without a held item is the base, and every other healthy member earns that same base, each one boosted by
     * its own Lucky Egg. The trainer earns Minecraft experience once, from that base (user rule), like a fighter that wins.
     * The captured Pokémon doesn't get any, and captures in a battle are left to [awardForCaptures].
     * The level cap trims it through Cobblemon's experience event.
     */
    private fun awardForFreeCaptures(event: PokemonCapturedEvent) {
        if (!Feature.EXP_SHARE_ALL.isEnabled) return
        if (BattleRegistry.getBattleByParticipatingPlayer(event.player) != null) return
        val rate = DynamicConfig.data.defaultExpShareConfig.captureExpRate
        if (rate <= 0.0f) return

        val members = event.player.party().filter { it.currentHealth > 0 && it !== event.pokemon }
        val fighter = members.firstOrNull { it.entity != null } ?: members.firstOrNull() ?: return
        val base = defeatExperience(fighter, event.pokemon, event.player.uuid.toString()) * rate
        val source = SidemodExperienceSource("caraca_customs")
        val points = (base * DynamicConfig.data.defaultExpShareConfig.trainerExpRate).roundToInt()
        if (points > 0) event.player.giveExperiencePoints(points)
        for (member in members) {
            val experience = (base * heldItemMultiplier(member)).roundToInt()
            if (experience > 0) member.addExperienceWithPlayer(event.player, source, experience)
        }
    }

    /**
     * Experience a Pokémon would earn for defeating another one, without a held item boost. It is Cobblemon's standard
     * formula, which needs a battle to read its values from, so it is written again here for a capture with none.
     *
     *  victor Pokémon earning the experience.
     *  defeated Pokémon that would have been defeated.
     *  trainerId UUID of the trainer, as text, to tell the Pokémon's original trainer.
     */
    private fun defeatExperience(victor: Pokemon, defeated: Pokemon, trainerId: String): Double {
        val opponentLevel = defeated.level
        val term1 = defeated.form.baseExperienceYield * opponentLevel / 5.0
        val term3 = ((2.0 * opponentLevel + 10) / (opponentLevel + victor.level + 10)).pow(2.5)
        val nonOtBonus = if (victor.originalTrainerType == OriginalTrainerType.PLAYER && victor.originalTrainer == trainerId) 1.0 else 1.5
        val evolutionMultiplier = if (victor.evolutionProxy.server().any { evolution ->
            val requirements = evolution.requirements.asSequence()
            requirements.any { it is LevelRequirement } && requirements.all { it.check(victor) }
        }) 1.2 else 1.0
        val affectionMultiplier = if (victor.friendship >= 220) 1.2 else 1.0
        return (term1 * term3 + 1) * nonOtBonus * evolutionMultiplier * affectionMultiplier * Cobblemon.config.experienceMultiplier
    }

    /**
     * Whether a Pokémon should be treated as an Exp. Share holder, used by `ExpShareAllMixin`.
     *
     * @param pokemon Party member being rewarded.
     * @return Whether Exp. Share All is enabled and the Pokémon belongs to a player.
     */
    @JvmStatic
    fun appliesTo(pokemon: Pokemon): Boolean = Feature.EXP_SHARE_ALL.isEnabled && pokemon.isPlayerOwned()

    /**
     * Experience multiplier given by a Pokémon's own Lucky Egg.
     *
     * @param pokemon Pokémon holding the item.
     * @return Cobblemon's Lucky Egg multiplier when it holds one, otherwise 1.
     */
    fun heldItemMultiplier(pokemon: Pokemon): Double {
        return if (holdsLuckyEgg(pokemon)) Cobblemon.config.luckyEggMultiplier else 1.0
    }

    /**
     * Experience multiplier given by a held Exp. Share while Exp. Share All is on. Every party member holding a Lucky Egg
     * adds the configured bonus, and the total is split between every member holding an Exp. Share.
     * Ex: 4 Lucky Eggs and 2 Exp. Shares with a 0.5 bonus = +2× split in two, so 2× for each holder.
     *
     * @param battlePokemon Party member holding the item.
     * @return The Exp. Share multiplier, or 1 when it doesn't hold one.
     */
    fun expShareMultiplier(battlePokemon: BattlePokemon): Double {
        if (!holdsExpShare(battlePokemon.effectedPokemon)) return 1.0

        val party = battlePokemon.actor.pokemonList
        val luckyEggs = party.count { holdsLuckyEgg(it.effectedPokemon) }
        val expShares = party.count { holdsExpShare(it.effectedPokemon) }
        return 1.0 + DynamicConfig.data.defaultExpShareConfig.expShareItemBonus * luckyEggs / expShares
    }

    /**
     * Experience a party member earns from a fainted opponent under Exp. Share All.
     *
     * @param battlePokemon Party member being rewarded.
     * @param opponentPokemon Fainted opponent.
     * @param delegate Calculator installed before Exp. Share All.
     * @return The member's experience, or `null` when Cobblemon's own rules should apply.
     */
    fun experienceFor(battlePokemon: BattlePokemon, opponentPokemon: BattlePokemon, delegate: ExperienceCalculator): Int? {
        if (!Feature.EXP_SHARE_ALL.isEnabled) return null
        if (battlePokemon.actor !is PlayerBattleActor) return null

        val faced = battlePokemon.actor.pokemonList.filter { opponentPokemon in it.facedOpponents }
        if (faced.isEmpty()) return null

        val config = DynamicConfig.data.defaultExpShareConfig
        val isActive = battlePokemon in faced
        if (isActive && config.expDivisionMethod == ExpDivisionMethod.MULTIPLIED) {
            val experience = delegate.calculate(battlePokemon, opponentPokemon, 1.0) * expShareMultiplier(battlePokemon)
            return experience.roundToInt().coerceAtLeast(1)
        }

        val base = faced.maxOf { baseExperience(it, opponentPokemon, delegate) }
        val members = rewardedMembers(battlePokemon, opponentPokemon)
        val activeMembers = faced.count { it in members }

        val slice = when (config.expDivisionMethod) {
            ExpDivisionMethod.MULTIPLIED -> base * config.expShareMultiplier
            ExpDivisionMethod.SHARED -> sharedSlice(base, members.size, activeMembers, isActive, config.expShareMethod)
        }
        val boosted = slice * heldItemMultiplier(battlePokemon.effectedPokemon) * expShareMultiplier(battlePokemon)
        return boosted.roundToInt().coerceAtLeast(1)
    }

    /**
     * Whether a benched party member should get no EVs from a fainted opponent: Exp. Share All is on, the member didn't
     * face it and doesn't really hold an Exp. Share.
     *
     * @param battlePokemon Party member being rewarded.
     * @param opponentPokemon Fainted opponent.
     * @return Whether the member's EV yield should be dropped.
     */
    fun skipsEvs(battlePokemon: BattlePokemon, opponentPokemon: BattlePokemon): Boolean {
        val pokemon = battlePokemon.effectedPokemon
        if (!appliesTo(pokemon)) return false
        if (opponentPokemon in battlePokemon.facedOpponents) return false
        return !holdsExpShare(pokemon)
    }

    /**
     * Party members Cobblemon rewards for a fainted opponent at the end of a battle. Fainted members only count with
     * `awardExperienceToFaintedPokemon`, and only when they fainted after the opponent, like Cobblemon's own loop.
     */
    private fun rewardedMembers(battlePokemon: BattlePokemon, opponentPokemon: BattlePokemon): List<BattlePokemon> {
        val awardToFainted = Cobblemon.config.awardExperienceToFaintedPokemon
        val opponentFaintedAt = opponentPokemon.faintedAt
        return battlePokemon.actor.pokemonList.filter { member ->
            when {
                member.health > 0 -> true
                !awardToFainted -> false
                opponentFaintedAt == null -> false
                else -> member.faintedAt.let { it == null || it > opponentFaintedAt }
            }
        }
    }

    /**
     * Experience an active Pokémon would earn at full participation, without its own held item boost.
     */
    private fun baseExperience(active: BattlePokemon, opponentPokemon: BattlePokemon, delegate: ExperienceCalculator): Double {
        return delegate.calculate(active, opponentPokemon, 1.0) / heldItemMultiplier(active.effectedPokemon)
    }

    /**
     * Slice of the base experience the shared division gives to one member. When every member faced the opponent,
     * balanced falls back to splitting the whole base between them.
     */
    private fun sharedSlice(base: Double, memberCount: Int, activeCount: Int, isActive: Boolean, method: ExpShareMethod): Double {
        return when {
            method == ExpShareMethod.EQUALLY -> base / memberCount
            activeCount >= memberCount -> base / activeCount
            isActive -> base * BALANCED_ACTIVE_SHARE / activeCount
            else -> base * (1 - BALANCED_ACTIVE_SHARE) / (memberCount - activeCount)
        }
    }

    private fun holdsLuckyEgg(pokemon: Pokemon): Boolean = pokemon.heldItem().`is`(CobblemonItemTags.LUCKY_EGG)

    private fun holdsExpShare(pokemon: Pokemon): Boolean = pokemon.heldItem().`is`(CobblemonItemTags.EXPERIENCE_SHARE)
}

/**
 * [ExperienceCalculator] applying Exp. Share All on top of the calculator installed before it.
 *
 * @property delegate Calculator used for the base experience and whenever Exp. Share All doesn't apply.
 *
 * @author hadouz01
 * @since 1.5.0
 */
class ExpShareAllCalculator(private val delegate: ExperienceCalculator) : ExperienceCalculator {

    override fun calculate(battlePokemon: BattlePokemon, opponentPokemon: BattlePokemon, participationMultiplier: Double): Int {
        return ExpShareAll.experienceFor(battlePokemon, opponentPokemon, delegate)
            ?: delegate.calculate(battlePokemon, opponentPokemon, participationMultiplier)
    }
}

/**
 * [EvCalculator] that keeps benched party members from getting EVs through Exp. Share All, on top of the calculator
 * installed before it.
 *
 * @property delegate Calculator used for every Pokémon that faced the opponent or really holds an Exp. Share.
 *
 * @author hadouz01
 * @since 1.5.0
 */
class ExpShareAllEvCalculator(private val delegate: EvCalculator) : EvCalculator {

    override fun calculate(battlePokemon: BattlePokemon): Map<Stat, Int> = delegate.calculate(battlePokemon)

    override fun calculate(battlePokemon: BattlePokemon, opponentPokemon: BattlePokemon): Map<Stat, Int> {
        if (ExpShareAll.skipsEvs(battlePokemon, opponentPokemon)) return emptyMap()
        return delegate.calculate(battlePokemon, opponentPokemon)
    }
}
