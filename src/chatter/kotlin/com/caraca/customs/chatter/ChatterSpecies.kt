package com.caraca.customs.chatter

import com.cobblemon.mod.common.api.pokemon.PokemonSpecies
import com.cobblemon.mod.common.api.types.ElementalTypes
import com.cobblemon.mod.common.pokemon.Species
import com.google.gson.JsonObject

/**
 * How a species talks: its age group, its temperaments (the mood or habits most of its kind share) and the sounds it
 * makes. Species without a file of their own get one worked out from their evolution line and name ([defaultsOf]).
 *
 * @property age Age group: baby, child, teen, adult or elder.
 * @property temperaments Temperament groups, like `sleepy`, `hungry` or `grumpy`.
 * @property sounds Sounds it makes, like "Chi", "Chiko" and "Rita"; the first one is its shortest.
 * @property bodies Body groups, like `canine`, `feline`, `serpent` or `fish`, for lines about how its kind lives
 * (a dog digging, a snake shedding its skin). Empty unless its file says so.
 * @property groups Species groups, like `starter`, `pseudo_legendary` or `common_bird`: its file's `groups` plus the ones
 * its labels give ([labelGroupsOf]).
 * @property voice How its kind talks: `pokemon` for every Pokémon, or another voice, like `mob` for Mobmon's mobs,
 * that only says the lines written for it ([ChatterLine.voices]).
 *
 * @author hadouz01
 * @since 1.8.0
 */
data class ChatterSpecies(
    val age: String,
    val temperaments: Set<String>,
    val sounds: List<String>,
    val bodies: Set<String> = emptySet(),
    val groups: Set<String> = emptySet(),
    val voice: String = POKEMON_VOICE
) {

    companion object {
        const val POKEMON_VOICE = "pokemon"
        private const val BABY = "baby"
        private const val CHILD = "child"
        private const val TEEN = "teen"
        private const val ADULT = "adult"
        private val SPECIAL_LABELS = setOf("legendary", "mythical", "restricted", "ultra_beast")
        private const val STARTER = "starter"
        private val LABEL_GROUPS = setOf("legendary", "mythical", "ultra_beast", "paradox", "fossil", "baby")
        private val VOWELS = "aeiouy"
        private val SYLLABLE = Regex("[^aeiouy]*[aeiouy]+")

        /**
         * Reads a species file, filling what it leaves out with the species' defaults.
         *
         * @param species Species it's for.
         * @param json The file as written.
         */
        fun of(species: Species, json: JsonObject): ChatterSpecies {
            val defaults = defaultsOf(species)
            return ChatterSpecies(
                age = json.get("age")?.asString?.lowercase() ?: defaults.age,
                temperaments = json.getAsJsonArray("temperaments")?.mapTo(HashSet()) { it.asString.lowercase() } ?: defaults.temperaments,
                sounds = json.getAsJsonArray("sounds")?.map { it.asString }?.takeIf { it.isNotEmpty() } ?: defaults.sounds,
                bodies = json.getAsJsonArray("bodies")?.mapTo(HashSet()) { it.asString.lowercase() }.orEmpty(),
                groups = json.getAsJsonArray("groups")?.mapTo(HashSet()) { it.asString.lowercase() }.orEmpty() + defaults.groups,
                voice = json.get("voice")?.asString?.lowercase() ?: POKEMON_VOICE
            )
        }

        /**
         * Works out a species' defaults:
         *
         * - Age: babies (the `baby` label) and the first stage of a three stage line are babies, the first stage of a two
         *   stage line a child (a Ghost type one too, even with three stages), a middle stage a teen, and final stages,
         *   lone species and legendaries adults. Baby ancestors don't count as a stage, so Pikachu is a child.
         * - Sounds: from its English name: the first syllable, the first two, the last two, and the first one stretched,
         *   like "Chi", "Chiko", "Rita" and "Chii" for Chikorita.
         * - Groups: the ones its labels give ([labelGroupsOf]).
         *
         * @param species Species to work out.
         */
        fun defaultsOf(species: Species): ChatterSpecies {
            val age = when {
                BABY in species.labels -> BABY
                species.labels.any { it in SPECIAL_LABELS } -> ADULT
                else -> {
                    val before = ancestorsOf(species)
                    val after = descendantsOf(species, HashSet())
                    when {
                        before == 0 && after == 0 -> ADULT
                        before == 0 && after >= 2 -> if (ElementalTypes.GHOST in species.types) CHILD else BABY
                        before == 0 -> CHILD
                        after > 0 -> TEEN
                        else -> ADULT
                    }
                }
            }
            return ChatterSpecies(age, emptySet(), soundsOf(species.name), groups = labelGroupsOf(species))
        }

        /**
         * Groups a species gets from Cobblemon's labels: `starter` for every stage of a starter's line (only the first
         * stage has the label), and `legendary`, `mythical`, `ultra_beast`, `paradox`, `fossil` and `baby` for their own.
         *
         * @param species Species to look at.
         */
        fun labelGroupsOf(species: Species): Set<String> {
            val groups = species.labels.filterTo(HashSet()) { it in LABEL_GROUPS }
            var root = species
            var steps = 0
            while (steps++ < 5) root = root.preEvolution?.species ?: break
            if (STARTER in root.labels) groups += STARTER
            return groups
        }

        private fun ancestorsOf(species: Species): Int {
            var count = 0
            var current = species.preEvolution?.species
            while (current != null && count < 5) {
                if (BABY !in current.labels) count++
                current = current.preEvolution?.species
            }
            return count
        }

        private fun descendantsOf(species: Species, seen: MutableSet<String>): Int {
            if (!seen.add(species.name)) return 0
            return species.standardForm.evolutions
                .mapNotNull { evolution -> evolution.result.species?.let { PokemonSpecies.getByName(it.substringAfter(':')) } }
                .maxOfOrNull { 1 + descendantsOf(it, seen) } ?: 0
        }

        /**
         * Sounds made from a name: syllables are cut at every group of vowels, so "chikorita" is chi-ko-ri-ta.
         */
        fun soundsOf(name: String): List<String> {
            val word = name.lowercase().split(' ', '-', '.', '\'').firstOrNull { it.isNotEmpty() }?.filter { it.isLetter() }.orEmpty()
            if (word.isEmpty()) return listOf(name)
            val syllables = SYLLABLE.findAll(word).map { it.value }.toMutableList()
            val rest = word.substring(syllables.sumOf { it.length })
            if (syllables.isEmpty()) return listOf(word.capitalized())
            syllables[syllables.lastIndex] = syllables.last() + rest
            val first = syllables.first()
            val stretched = first + first.last { it in VOWELS }
            val sounds = mutableListOf(first.capitalized(), stretched.capitalized())
            if (syllables.size >= 2) sounds += (syllables[0] + syllables[1]).capitalized()
            if (syllables.size >= 3) sounds += syllables.takeLast(2).joinToString("").capitalized()
            return sounds.distinct()
        }

        private fun String.capitalized(): String = replaceFirstChar { it.uppercase() }
    }
}
