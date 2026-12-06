package com.caraca.customs.client.compat

import com.caraca.customs.balls.CustomBallRegistry
import com.caraca.customs.balls.modifiers.DynamicCatchRateModifier
import com.caraca.customs.balls.modifiers.ElementalBallCatchRateModifier
import com.caraca.customs.balls.modules.ModularPokeBall
import com.catchrate.BallMultiplierCalculator.BallResult
import com.catchrate.BallTranslations
import com.catchrate.api.BallApiResult
import com.catchrate.api.CatchRateBallRegistry
import com.cobblemon.mod.common.api.pokemon.status.Statuses
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies
import com.cobblemon.mod.common.api.types.ElementalTypes
import com.cobblemon.mod.common.api.types.ElementalType
import com.cobblemon.mod.common.pokemon.status.PersistentStatus
import com.cobblemon.mod.common.util.cobblemonResource
import net.minecraft.resources.ResourceLocation

/**
 * catchrate-display integration. Every custom ball is registered through its [CatchRateBallRegistry], so they show up in
 * the comparison panel with their own names and the HUD uses the balls' real catch logic.
 *
 * Only load this when catchrate-display is installed.
 *
 * @author hadouz01
 * @since 1.0.0
 */
object CatchRateDisplayCompat {

    /**
     * Registers a [CatchRateBallRegistry] provider for every custom Poké Ball.
     */
    fun register() {
        CustomBallRegistry.getRegisteredBalls().forEach { ball ->
            CatchRateBallRegistry.registerBall(ball.id) { ctx ->
                evaluate(ball, ctx.primaryType, ctx.secondaryType, ctx.statusPath, ctx.speciesId, ctx.pokemonAspects)
            }
        }
    }

    /**
     * Evaluates a bare ball id (path without namespace) as forwarded by catchrate-display's held-ball HUD.
     *
     * @param ballId Ball path, like `poke_ball`.
     * @param primaryType Name of the Pokémon's first type.
     * @param secondaryType Name of its second type, if any.
     * @param statusPath Path of its status, if any.
     * @param speciesId Id of its species.
     * @param aspects Its aspects, which pick the regional form.
     * @return The ball result, or `null` when the id isn't a custom Poké Ball.
     */
    fun evaluateBareId(
        ballId: String,
        primaryType: String,
        secondaryType: String?,
        statusPath: String?,
        speciesId: String,
        aspects: Set<String>
    ): BallResult? {
        val ball = CustomBallRegistry.getBallByName(ballId) ?: return null
        val result = evaluate(ball, primaryType, secondaryType, statusPath, speciesId, aspects) ?: return null
        return BallResult(result.multiplier, result.conditionMet, result.reason, result.isGuaranteed)
    }

    /**
     * Works out a ball's multiplier for the target's types, taken from its regional form when the aspects name one.
     */
    private fun evaluate(
        ball: ModularPokeBall,
        primaryType: String,
        secondaryType: String?,
        statusPath: String?,
        speciesId: String,
        aspects: Set<String>
    ): BallApiResult? {
        return when (val modifier = ball.modifier) {
            is ElementalBallCatchRateModifier -> {
                val targetTypes = typesOf(speciesId, aspects) ?: listOfNotNull(primaryType, secondaryType).mapNotNull(ElementalTypes::get)
                val status = statusPath?.let { Statuses.getStatus(cobblemonResource(it)) as? PersistentStatus }
                BallApiResult(
                    multiplier = modifier.resolveMultiplier(targetTypes, status),
                    conditionMet = modifier.isConditionMet(targetTypes, status),
                    reason = BallTranslations.multiplierAlways()
                )
            }

            is DynamicCatchRateModifier -> BallApiResult(
                multiplier = modifier.resolveMultiplier(),
                conditionMet = true,
                reason = BallTranslations.multiplierAlways()
            )

            else -> null
        }
    }

    /**
     * Types of the form the aspects pick, since catchrate-display reads the species' own types in battle.
     *
     * @param speciesId Id of the species.
     * @param aspects Aspects of the Pokémon.
     * @return The form's types, or `null` when there are no aspects or the species is unknown.
     */
    private fun typesOf(speciesId: String, aspects: Set<String>): List<ElementalType>? {
        if (aspects.isEmpty()) return null
        val species = PokemonSpecies.getByIdentifier(ResourceLocation.parse(speciesId)) ?: return null
        return species.getForm(aspects).types.toList()
    }
}
