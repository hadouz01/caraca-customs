package com.caraca.customs.progression

import com.cobblemon.mod.common.api.pokemon.PokemonProperties
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies
import com.cobblemon.mod.common.pokemon.FormData
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.pokemon.Species
import com.cobblemon.mod.common.pokemon.requirements.LevelRequirement

/**
 * Lowest level a species can have in the wild: the level its pre-evolution evolves into it at, so a wild Butterfree is
 * never below 10 and a wild Charizard never below 36. Species that don't evolve from anything, or evolve some other
 * way (stones, trades, friendship), have no floor.
 *
 * Works out the same floor Cobblemon gives alphas, from the direct pre-evolution only.
 *
 * @author hadouz01
 * @since 1.10.7
 */
object EvolutionLevels {

    /**
     * Level floor of a Pokémon.
     *
     * @param pokemon Pokémon to check.
     */
    fun minimumOf(pokemon: Pokemon): Int = minimumOf(pokemon.species, pokemon.form)

    /**
     * Level floor of the Pokémon a spawn makes, from its species and form. A form that can't be found counts as the
     * species' own.
     *
     * @param properties Properties of the spawn.
     */
    fun minimumOf(properties: PokemonProperties): Int {
        val speciesId = properties.species?.let(SpawnGroupRegistry::parseSpecies) ?: return 1
        val species = PokemonSpecies.getByIdentifier(speciesId) ?: return 1
        val form = properties.form?.let { name ->
            species.forms.firstOrNull { it.formOnlyShowdownId().equals(name, true) || it.name.equals(name, true) }
        }
        return minimumOf(species, form ?: species.standardForm)
    }

    /**
     * Level floor of a species' form.
     *
     * @param species Species to check.
     * @param form Its form.
     * @return The highest level requirement of the evolution into it, or 1 when there's none.
     */
    fun minimumOf(species: Species, form: FormData): Int {
        val preEvolution = form.preEvolution ?: return 1
        val standard = form == species.standardForm
        val levels = preEvolution.form.evolutions.filter { evolution ->
            val result = evolution.result
            val resultSpecies = result.species ?: return@filter false
            val sameSpecies = resultSpecies.equals(species.resourceIdentifier.path, true) ||
                resultSpecies.equals(species.resourceIdentifier.toString(), true)
            val resultForm = result.form
            val sameForm = if (resultForm == null) standard else
                resultForm.equals(form.formOnlyShowdownId(), true) || resultForm.equals(form.name, true)
            sameSpecies && sameForm
        }.map { evolution ->
            evolution.requirements.filterIsInstance<LevelRequirement>().maxOfOrNull { it.minLevel } ?: 1
        }
        return levels.minOrNull() ?: 1
    }
}
