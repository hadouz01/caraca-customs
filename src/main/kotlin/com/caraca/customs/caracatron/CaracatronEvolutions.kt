package com.caraca.customs.caracatron

import com.caraca.customs.network.CaracatronEvolutionRequirement
import com.caraca.customs.network.CaracatronEvolutionStep
import com.cobblemon.mod.common.api.conditional.RegistryLikeCondition
import com.cobblemon.mod.common.api.conditional.RegistryLikeIdentifierCondition
import com.cobblemon.mod.common.api.conditional.RegistryLikeTagCondition
import com.cobblemon.mod.common.api.pokemon.PokemonProperties
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies
import com.cobblemon.mod.common.api.pokemon.evolution.Evolution
import com.cobblemon.mod.common.api.pokemon.requirement.Requirement
import com.cobblemon.mod.common.api.spawning.TimeRange
import com.cobblemon.mod.common.pokemon.Species
import com.cobblemon.mod.common.pokemon.evolution.variants.BlockClickEvolution
import com.cobblemon.mod.common.pokemon.evolution.variants.ItemInteractionEvolution
import com.cobblemon.mod.common.pokemon.evolution.variants.TradeEvolution
import com.cobblemon.mod.common.pokemon.requirements.AdvancementRequirement
import com.cobblemon.mod.common.pokemon.requirements.AnyRequirement
import com.cobblemon.mod.common.pokemon.requirements.AttackDefenceRatioRequirement
import com.cobblemon.mod.common.pokemon.requirements.BattleCriticalHitsRequirement
import com.cobblemon.mod.common.pokemon.requirements.BiomeRequirement
import com.cobblemon.mod.common.pokemon.requirements.BlocksTraveledRequirement
import com.cobblemon.mod.common.pokemon.requirements.ChanceRequirement
import com.cobblemon.mod.common.pokemon.requirements.DamageTakenRequirement
import com.cobblemon.mod.common.pokemon.requirements.DefeatRequirement
import com.cobblemon.mod.common.pokemon.requirements.FriendshipRequirement
import com.cobblemon.mod.common.pokemon.requirements.HeldItemRequirement
import com.cobblemon.mod.common.pokemon.requirements.LevelRequirement
import com.cobblemon.mod.common.pokemon.requirements.MoonPhaseRequirement
import com.cobblemon.mod.common.pokemon.requirements.MoveSetRequirement
import com.cobblemon.mod.common.pokemon.requirements.MoveTypeRequirement
import com.cobblemon.mod.common.pokemon.requirements.NegateRequirement
import com.cobblemon.mod.common.pokemon.requirements.OwnerHoldsItemRequirement
import com.cobblemon.mod.common.pokemon.requirements.PartyMemberRequirement
import com.cobblemon.mod.common.pokemon.requirements.PokemonPropertiesRequirement
import com.cobblemon.mod.common.pokemon.requirements.PropertyRangeRequirement
import com.cobblemon.mod.common.pokemon.requirements.RecoilRequirement
import com.cobblemon.mod.common.pokemon.requirements.StatCompareRequirement
import com.cobblemon.mod.common.pokemon.requirements.StatEqualRequirement
import com.cobblemon.mod.common.pokemon.requirements.StructureRequirement
import com.cobblemon.mod.common.pokemon.requirements.TimeRangeRequirement
import com.cobblemon.mod.common.pokemon.requirements.UseMoveRequirement
import com.cobblemon.mod.common.pokemon.requirements.WeatherRequirement
import com.cobblemon.mod.common.pokemon.requirements.WorldRequirement
import net.minecraft.advancements.critereon.ItemPredicate
import net.minecraft.resources.ResourceLocation

/**
 * Reads a species' whole evolution line for the Caracatron's evolution tab: every evolution from the line's first stage
 * on, regional forms included, with how each one happens and what it needs. Cobblemon keeps evolutions on the server
 * only, so they go to the client with the spawn info.
 *
 * @author hadouz01
 * @since 1.10.3
 */
object CaracatronEvolutions {

    private const val MAX_SPECIES = 64
    private const val MAX_PRE_EVOLUTIONS = 8

    /**
     * Lists every evolution of a species' line, in stage order.
     *
     * @param species Any species of the line.
     */
    fun lineOf(species: Species): List<CaracatronEvolutionStep> {
        val visited = LinkedHashSet<Species>()
        val queue = ArrayDeque(listOf(firstStageOf(species)))
        val steps = mutableListOf<CaracatronEvolutionStep>()
        while (queue.isNotEmpty() && visited.size < MAX_SPECIES) {
            val current = queue.removeFirst()
            if (!visited.add(current)) continue
            evolutionsOf(current).forEach { (form, evolution) ->
                val result = speciesOf(evolution.result) ?: return@forEach
                steps += stepOf(current, form, result, evolution)
                if (result !in visited) queue.addLast(result)
            }
        }
        return steps
    }

    /**
     * Items a line's evolutions use or need held, for the "how to get it" tooltips. Tags are left out.
     *
     * @param steps Evolutions of a line.
     */
    fun itemsOf(steps: List<CaracatronEvolutionStep>): List<ResourceLocation> {
        val contexts = steps.filter { it.method == "item_interaction" }.map { it.context }
        val held = steps.flatMap { step -> step.requirements.filter { it.kind == "held_item" || it.kind == "owner_held_item" }.map { it.values.first() } }
        return (contexts + held).filter { it.isNotBlank() && !it.startsWith("#") }.mapNotNull(ResourceLocation::tryParse).distinct()
    }

    private fun firstStageOf(species: Species): Species {
        var current = species
        repeat(MAX_PRE_EVOLUTIONS) { current = current.preEvolution?.species ?: return current }
        return current
    }

    private fun evolutionsOf(species: Species): List<Pair<String, Evolution>> {
        val seen = HashSet<Evolution>()
        val standard = species.evolutions.filter(seen::add).map { "" to it }
        val forms = species.forms.filter { it.name != species.standardForm.name }
            .flatMap { form -> form.evolutions.filter(seen::add).map { form.name to it } }
        return standard + forms
    }

    private fun speciesOf(properties: PokemonProperties): Species? {
        val name = properties.species ?: return null
        return if (':' in name) ResourceLocation.tryParse(name)?.let(PokemonSpecies::getByIdentifier) else PokemonSpecies.getByName(name)
    }

    private fun formOf(species: Species, properties: PokemonProperties): String {
        properties.form?.let { name -> return species.forms.firstOrNull { it.name.equals(name, ignoreCase = true) }?.name ?: name }
        return species.forms.firstOrNull { it.aspects.isNotEmpty() && properties.aspects.containsAll(it.aspects) }?.name.orEmpty()
    }

    private fun stepOf(from: Species, fromForm: String, to: Species, evolution: Evolution): CaracatronEvolutionStep {
        val (method, context) = when (evolution) {
            is ItemInteractionEvolution -> "item_interaction" to itemOf(evolution.requiredContext)
            is TradeEvolution -> "trade" to textOf(evolution.requiredContext)
            is BlockClickEvolution -> "block_click" to conditionOf(evolution.requiredContext)
            else -> "level_up" to ""
        }
        return CaracatronEvolutionStep(
            from = from.resourceIdentifier,
            fromForm = fromForm,
            to = to.resourceIdentifier,
            toForm = formOf(to, evolution.result),
            method = method,
            context = context,
            consumesHeldItem = evolution.consumeHeldItem,
            requirements = evolution.requirements.map(::requirementOf)
        )
    }

    private fun requirementOf(requirement: Requirement): CaracatronEvolutionRequirement {
        fun of(kind: String, vararg values: Any?) = CaracatronEvolutionRequirement(kind, values.map { it?.toString().orEmpty() })
        return when (requirement) {
            is LevelRequirement -> of("level", requirement.minLevel, requirement.maxLevel.takeIf { it != Int.MAX_VALUE })
            is FriendshipRequirement -> of("friendship", requirement.amount)
            is TimeRangeRequirement -> timeOf(requirement.range)
            is HeldItemRequirement -> of("held_item", itemOf(requirement.itemCondition))
            is OwnerHoldsItemRequirement -> of("owner_held_item", itemOf(requirement.itemCondition))
            is BiomeRequirement -> of("biome", requirement.biomeCondition?.let(::conditionOf), requirement.biomeAnticondition?.let(::conditionOf))
            is StructureRequirement -> of("structure", requirement.structureCondition?.let(::conditionOf), requirement.structureAnticondition?.let(::conditionOf))
            is MoonPhaseRequirement -> of("moon_phase", requirement.moonPhase.name.lowercase())
            is MoveSetRequirement -> of("move", requirement.move.name)
            is MoveTypeRequirement -> of("move_type", requirement.type.name)
            is PartyMemberRequirement -> of(if (requirement.contains) "party_member" else "not_party_member", textOf(requirement.target))
            is PokemonPropertiesRequirement -> of("properties", textOf(requirement.target))
            is WeatherRequirement -> of("weather", requirement.isRaining, requirement.isThundering)
            is StatCompareRequirement -> of("stat_compare", requirement.highStat, requirement.lowStat)
            is StatEqualRequirement -> of("stat_equal", requirement.statOne, requirement.statTwo)
            is AttackDefenceRatioRequirement -> of("stat_ratio", requirement.ratio.name.lowercase())
            is BlocksTraveledRequirement -> of("blocks_traveled", requirement.amount)
            is DamageTakenRequirement -> of("damage_taken", requirement.amount)
            is RecoilRequirement -> of("recoil", requirement.amount)
            is BattleCriticalHitsRequirement -> of("critical_hits", requirement.amount)
            is DefeatRequirement -> of("defeat", textOf(requirement.target), requirement.amount)
            is UseMoveRequirement -> of("use_move", requirement.move.name, requirement.amount)
            is PropertyRangeRequirement -> of("property_range", requirement.feature, requirement.range.first, requirement.range.last)
            is WorldRequirement -> of("dimension", requirement.identifier)
            is AdvancementRequirement -> of("advancement", requirement.requiredAdvancement)
            is ChanceRequirement -> of("chance", requirement.chance.getString())
            is AnyRequirement -> CaracatronEvolutionRequirement("any", emptyList(), requirement.possibilities.map(::requirementOf))
            is NegateRequirement -> CaracatronEvolutionRequirement("not", emptyList(), listOf(requirementOf(requirement.inner)))
            else -> of("other", requirement::class.simpleName)
        }
    }

    /**
     * Writes a time range as its Cobblemon name (empty when it has none) followed by each range in ticks, like `0-12000`.
     */
    private fun timeOf(range: TimeRange): CaracatronEvolutionRequirement {
        val name = TimeRange.timeRanges.entries.firstOrNull { it.value == range }?.key.orEmpty()
        return CaracatronEvolutionRequirement("time", listOf(name) + range.ranges.map { "${it.first}-${it.last}" })
    }

    private fun itemOf(predicate: ItemPredicate): String {
        val items = predicate.items().orElse(null) ?: return ""
        items.unwrapKey().orElse(null)?.let { return "#${it.location()}" }
        return items.firstOrNull()?.unwrapKey()?.orElse(null)?.location()?.toString().orEmpty()
    }

    private fun conditionOf(condition: RegistryLikeCondition<*>): String = when (condition) {
        is RegistryLikeIdentifierCondition<*> -> condition.identifier.toString()
        is RegistryLikeTagCondition<*> -> "#${condition.tag.location()}"
        else -> ""
    }

    private fun textOf(properties: PokemonProperties): String = properties.originalString.ifBlank { properties.asString() }
}
