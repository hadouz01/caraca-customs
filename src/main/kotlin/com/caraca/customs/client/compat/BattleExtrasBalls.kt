package com.caraca.customs.client.compat

import com.caraca.customs.client.painting.BallPaintClient
import com.cobblemon.mod.common.api.pokeball.PokeBalls
import com.cobblemon.mod.common.client.CobblemonClient
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.util.cobblemonResource
import net.minecraft.client.Minecraft
import net.minecraft.resources.ResourceLocation
import java.util.UUID

/**
 * Ball icons on the team counter of Cobblemon Battle Extras, over the battle HUD. It only keeps each ball's bare name
 * and looks for `cobblemon:textures/gui/ball/<name>.png`, so this mod's balls showed up as missing textures and
 * Colourful Balls lost their paint.
 *
 * The counter reads the slot it draws right before drawing it, so [seeActor] and [seeSlot] keep the latest one and the
 * local player's own slots get their Pokémon back from the party.
 *
 * Only reached through [com.caraca.customs.mixin.battleextras.BattleExtrasCountBallMixin].
 *
 * @author hadouz01
 * @since 1.10.8
 */
object BattleExtrasBalls {

    private const val ICON_FOLDER = "textures/gui/ball/"
    private const val ICON_EXTENSION = ".png"

    private var actor: UUID? = null
    private var slot = -1

    /**
     * Remembers the battle actor of the slot about to be drawn.
     *
     * @param uuid Actor's UUID.
     * @return The same UUID.
     */
    @JvmStatic
    fun seeActor(uuid: UUID?): UUID? {
        actor = uuid
        return uuid
    }

    /**
     * Remembers the team position of the slot about to be drawn.
     *
     * @param index Position in the actor's team.
     * @return The same position.
     */
    @JvmStatic
    fun seeSlot(index: Int): Int {
        slot = index
        return index
    }

    /**
     * Forgets the slot, so balls worked out outside the drawing loop keep their own texture.
     */
    @JvmStatic
    fun forget() {
        actor = null
        slot = -1
    }

    /**
     * Icon of a ball on the counter.
     *
     * @param name Bare ball name the counter keeps, like `azure_ball`.
     * @param original Texture the counter picked.
     * @return This mod's icon or a painted one when it applies, otherwise [original].
     */
    @JvmStatic
    fun iconOf(name: String?, original: ResourceLocation): ResourceLocation {
        val path = name?.lowercase()?.substringAfterLast(':')?.substringAfterLast('/')?.removeSuffix(ICON_EXTENSION)
        if (path.isNullOrBlank()) return original
        val pokemon = slotPokemon(path)
        if (pokemon != null) return BallPaintClient.partyIconOf(pokemon, iconPath(pokemon.caughtBall.name))
        if (PokeBalls.getPokeBall(cobblemonResource(path)) != null) return original
        val ball = PokeBalls.all().firstOrNull { it.name.path == path } ?: return original
        return iconPath(ball.name)
    }

    private fun slotPokemon(path: String): Pokemon? {
        val player = Minecraft.getInstance().player ?: return null
        if (actor != player.uuid || slot < 0) return null
        val party = CobblemonClient.storage.party.slots.filterNotNull()
        val matches = { pokemon: Pokemon -> pokemon.caughtBall.name.path == path }
        return party.getOrNull(slot)?.takeIf(matches) ?: party.filter(matches).singleOrNull()
    }

    private fun iconPath(ball: ResourceLocation): ResourceLocation =
        ResourceLocation.fromNamespaceAndPath(ball.namespace, "$ICON_FOLDER${ball.path}$ICON_EXTENSION")
}
