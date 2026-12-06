package com.caraca.customs.client.stored

import com.caraca.customs.stored.StoredPokemonBalls
import com.cobblemon.mod.common.api.pokemon.stats.Stats
import com.cobblemon.mod.common.client.gui.pc.PCGUI
import com.cobblemon.mod.common.pokemon.Gender
import com.cobblemon.mod.common.pokemon.Pokemon
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.fabricmc.fabric.api.client.screen.v1.Screens
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack

/**
 * Client side of Pokémon carried as items: adds the "Send to Inventory" button to Cobblemon's PC and writes the tooltip
 * of a ball holding a Pokémon (who it is, level, nature, ability, held item, IVs, EVs and moves).
 *
 * @author hadouz01
 * @since 1.10.5
 */
object StoredPokemonClient {

    private const val PREFIX = "text.caraca_customs.stored_pokemon."
    private const val STAT_SEPARATOR = " / "

    private var lastTag: CompoundTag? = null
    private var lastPokemon: Pokemon? = null

    /**
     * Registers the PC button and the tooltip, and gives ball names the client's registries.
     */
    fun register() {
        ScreenEvents.AFTER_INIT.register { _, screen, _, _ ->
            if (screen !is PCGUI) return@register
            val button = SendToInventoryButton(screen)
            Screens.getButtons(screen).add(button)
            ScreenEvents.beforeRender(screen).register { _, _, _, _, _ -> button.refresh() }
        }

        ItemTooltipCallback.EVENT.register { stack, _, _, lines -> appendTooltip(stack, lines) }
        StoredPokemonBalls.clientRegistries = { Minecraft.getInstance().level?.registryAccess() }
    }

    /**
     * Writes who's inside a ball holding a Pokémon, and how to let it out.
     *
     * @param stack Hovered item.
     * @param lines Tooltip lines.
     */
    private fun appendTooltip(stack: ItemStack, lines: MutableList<Component>) {
        val pokemon = pokemonOf(stack) ?: return
        val gray = ChatFormatting.GRAY

        val name = pokemon.getDisplayName().copy().withStyle(if (pokemon.shiny) ChatFormatting.GOLD else ChatFormatting.WHITE)
        if (pokemon.shiny) name.append(Component.literal(" ★"))
        lines += Component.translatable(PREFIX + "holds", name).withStyle(gray)
        if (pokemon.nickname != null) lines += Component.translatable(PREFIX + "species", pokemon.species.translatedName).withStyle(gray)
        lines += Component.translatable(PREFIX + "level", pokemon.level, genderOf(pokemon.gender)).withStyle(gray)
        lines += Component.translatable(PREFIX + "types", joined(pokemon.types.map { it.displayName })).withStyle(gray)
        lines += Component.translatable(PREFIX + "nature", Component.translatable(pokemon.nature.displayName)).withStyle(gray)
        lines += Component.translatable(PREFIX + "ability", Component.translatable(pokemon.ability.displayName)).withStyle(gray)
        val held = pokemon.heldItem()
        if (!held.isEmpty) lines += Component.translatable(PREFIX + "held_item", held.hoverName).withStyle(gray)
        lines += Component.translatable(PREFIX + "ivs", Stats.PERMANENT.joinToString(STAT_SEPARATOR) { "${pokemon.ivs[it] ?: 0}" }).withStyle(gray)
        lines += Component.translatable(PREFIX + "evs", Stats.PERMANENT.joinToString(STAT_SEPARATOR) { "${pokemon.evs[it] ?: 0}" }).withStyle(gray)
        val moves = pokemon.moveSet.getMoves()
        if (moves.isNotEmpty()) {
            lines += Component.translatable(PREFIX + "moves").withStyle(gray)
            moves.forEach { lines += Component.literal("• ").append(it.displayName).withStyle(gray) }
        }
        lines += Component.translatable(PREFIX + "hint").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC)
    }

    /**
     * Reads the Pokémon of a ball, keeping the last one read, since tooltips are drawn every frame.
     *
     * @param stack Hovered item.
     */
    private fun pokemonOf(stack: ItemStack): Pokemon? {
        val tag = stack.get(StoredPokemonBalls.STORED)?.pokemon ?: return null
        if (tag === lastTag) return lastPokemon
        val registries = Minecraft.getInstance().level?.registryAccess() ?: return null
        lastTag = tag
        lastPokemon = runCatching { Pokemon.loadFromNBT(registries, tag) }.getOrNull()
        return lastPokemon
    }

    private fun genderOf(gender: Gender): Component = when (gender) {
        Gender.MALE -> Component.literal("♂").withStyle(ChatFormatting.BLUE)
        Gender.FEMALE -> Component.literal("♀").withStyle(ChatFormatting.LIGHT_PURPLE)
        Gender.GENDERLESS -> Component.empty()
    }

    private fun joined(parts: List<Component>): Component {
        val result = Component.empty()
        parts.forEachIndexed { index, part ->
            if (index > 0) result.append(STAT_SEPARATOR)
            result.append(part)
        }
        return result
    }
}
