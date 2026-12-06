package com.caraca.customs.client.furnace

import com.caraca.customs.furnace.FurnaceTier
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.contents.TranslatableContents

/**
 * The speed shown under the arrow of a furnace screen, like "1x" on a plain Furnace and "1.5x" on a Copper Furnace.
 * The furnace is told apart by the screen's title, so a furnace renamed on an anvil shows nothing.
 *
 * @author hadouz01
 * @since 1.10.3
 */
object FurnaceSpeedLabel {

    private const val PLAIN_FURNACE = "container.furnace"

    private val SPEEDS: Map<String, Double> =
        mapOf(PLAIN_FURNACE to 1.0) + FurnaceTier.entries.associate { "block.caraca_customs.${it.path}_furnace" to it.speed }

    /**
     * Speed label of a furnace screen.
     *
     * @param title Title of the screen.
     * @return The label, or `null` when it isn't a furnace this mod knows.
     */
    @JvmStatic
    fun labelOf(title: Component): String? {
        val key = (title.contents as? TranslatableContents)?.key ?: return null
        val speed = SPEEDS[key] ?: return null
        val number = if (speed % 1.0 == 0.0) speed.toInt().toString() else speed.toString()
        return "${number}x"
    }
}
