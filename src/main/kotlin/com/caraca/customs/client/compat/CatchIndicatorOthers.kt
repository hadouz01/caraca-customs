package com.caraca.customs.client.compat

import com.caraca.CaracaCustoms
import com.cobblemon.mod.common.pokemon.Pokemon
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation

/**
 * Catch Indicator's mark for species only another player caught: a Citrine Ball next to the name, where a species you
 * caught yourself gets a Poké Ball. The species come from [com.caraca.customs.network.CaughtByOthersPayload].
 *
 * Only reached through [com.caraca.customs.mixin.catchindicator.CatchIndicatorDecorateMixin].
 *
 * @author hadouz01
 * @since 1.10.10
 */
object CatchIndicatorOthers {

    private const val CATCH_INDICATOR_ID = "catchindicator"
    private const val CACHE_CLASS = "com.levelsfr.catchindicator.client.PokemonNameCache"
    private const val GLYPH = "ꀀ"

    private val FONT: ResourceLocation = CaracaCustoms.id("catch_indicator")

    private var species: Set<ResourceLocation> = emptySet()

    /**
     * Keeps the species caught by others and makes Catch Indicator rebuild the names it already cached.
     *
     * @param ids Species caught by any other player.
     */
    fun update(ids: Set<ResourceLocation>) {
        species = ids
        refreshNames()
    }

    /**
     * Forgets the species, on disconnect.
     */
    fun clear() {
        species = emptySet()
    }

    /**
     * Picks the mark Catch Indicator draws: its own when you caught the species, ours when only someone else did.
     *
     * @param pokemon Pokémon whose name is being built.
     * @param icon Mark Catch Indicator chose, `null` when you haven't caught the species.
     * @return The mark to draw, or `null` for none.
     */
    @JvmStatic
    fun iconFor(pokemon: Pokemon?, icon: Component?): Component? {
        if (icon != null || pokemon == null) return icon
        if (pokemon.species.resourceIdentifier !in species) return null
        return Component.literal(GLYPH).withStyle { it.withFont(FONT).withColor(0xFFFFFF) }
    }

    private fun refreshNames() {
        if (!FabricLoader.getInstance().isModLoaded(CATCH_INDICATOR_ID)) return
        runCatching { Class.forName(CACHE_CLASS).getMethod("markAllDirty").invoke(null) }
    }
}
