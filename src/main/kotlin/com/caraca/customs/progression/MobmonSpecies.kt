package com.caraca.customs.progression

import com.cobblemon.mod.common.api.pokedex.Dexes
import com.cobblemon.mod.common.api.pokedex.def.PokedexDef
import net.minecraft.resources.ResourceLocation

/**
 * Species Gunch's Mobmon adds for its mobs, read from the Pokédex it registers (`cobblemon:mobdex`). They never count
 * towards the player tiers and stay off the Caracatron's progression page, but keep their tier spawn levels
 * ([MobmonLevels]). Without Mobmon there's no such Pokédex and nothing is a mob.
 *
 * @author hadouz01
 * @since 1.10.3
 */
object MobmonSpecies {

    private val MOBDEX = ResourceLocation.fromNamespaceAndPath("cobblemon", "mobdex")

    private var cachedDex: PokedexDef? = null
    private var cachedSpecies: Set<ResourceLocation> = emptySet()

    /**
     * Every species of Mobmon's Pokédex, read again whenever Cobblemon reloads its Pokédexes.
     */
    fun all(): Set<ResourceLocation> {
        val dex = Dexes.dexEntryMap[MOBDEX] ?: return emptySet()
        if (dex !== cachedDex) {
            cachedSpecies = dex.getEntries().mapTo(HashSet()) { it.speciesId }
            cachedDex = dex
        }
        return cachedSpecies
    }

    /**
     * Whether a species is one of Mobmon's mobs.
     *
     * @param species Species identifier, like `cobblemon:zombie`.
     */
    fun isMob(species: ResourceLocation): Boolean = species in all()
}
