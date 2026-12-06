package com.caraca.customs.armor

import net.minecraft.ChatFormatting
import net.minecraft.resources.ResourceLocation

/**
 * The evolution stones that make an armor set, each with its own effects (handled by [StoneArmorEffects]) and the color
 * of its tooltip lines.
 *
 * @property path Name of the stone and prefix of its armor pieces, like `fire_stone`.
 * @property color Color of the effect lines in the tooltip.
 * @property effects How many effect lines the tooltip shows.
 *
 * @author hadouz01
 * @since 1.10.1
 */
enum class StoneArmorKind(val path: String, val color: ChatFormatting, val effects: Int) {
    FIRE("fire_stone", ChatFormatting.GOLD, 4),
    LEAF("leaf_stone", ChatFormatting.GREEN, 3),
    WATER("water_stone", ChatFormatting.BLUE, 3),
    MOON("moon_stone", ChatFormatting.GRAY, 4),
    ICE("ice_stone", ChatFormatting.AQUA, 2),
    DUSK("dusk_stone", ChatFormatting.DARK_PURPLE, 4),
    DAWN("dawn_stone", ChatFormatting.DARK_AQUA, 3);

    /**
     * Cobblemon's evolution stone this armor is made with.
     */
    val stone: ResourceLocation = ResourceLocation.fromNamespaceAndPath("cobblemon", path)
}
