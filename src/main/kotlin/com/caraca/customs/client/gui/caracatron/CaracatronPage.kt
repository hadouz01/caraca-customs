package com.caraca.customs.client.gui.caracatron

import com.caraca.customs.config.DynamicConfig
import net.minecraft.network.chat.Component

/**
 * Pages of the Caracatron, in navigation order. The navigation goes round, so the Caracatron page shows "< Wiki" and
 * "Pokédex >". Pages the player turned off ([DynamicConfig.TOGGLEABLE_CARACATRON_PAGES]) are skipped.
 *
 * @property key Name of the page in `text.caraca_customs.caracatron.page.<key>`.
 *
 * @author hadouz01
 * @since 1.7.4
 */
enum class CaracatronPage(val key: String) {
    CARACA("caraca"),
    POKEDEX("pokedex"),
    DROPS("drops"),
    MATERIALS("materials"),
    WIKI("wiki"),
    NOTES("notes");

    /**
     * Whether the player kept this page on. The Pokédex is always on.
     */
    val enabled: Boolean get() = this == POKEDEX || key !in DynamicConfig.data.caracatronDisabledPages

    /**
     * Page before this one, skipping turned off pages, going round from the first page to the last.
     */
    val previous: CaracatronPage get() = step(-1)

    /**
     * Page after this one, skipping turned off pages, going round from the last page to the first.
     */
    val next: CaracatronPage get() = step(1)

    /**
     * Shown name of the page.
     */
    fun label(): Component = Component.translatable("text.caraca_customs.caracatron.page.$key")

    private fun step(direction: Int): CaracatronPage {
        var index = ordinal
        repeat(entries.size) {
            index = Math.floorMod(index + direction, entries.size)
            if (entries[index].enabled) return entries[index]
        }
        return this
    }

    companion object {
        /**
         * Page the Caracatron opens on by default: the Caracatron page, or the Pokédex when it's turned off.
         */
        val first: CaracatronPage get() = if (CARACA.enabled) CARACA else POKEDEX

        /**
         * Finds a page by its key, reading the Guide's old key (`guide`, renamed to the Wiki) too.
         *
         * @param key Saved page key.
         * @return The page, or `null` for an unknown key.
         */
        fun byKey(key: String): CaracatronPage? = entries.firstOrNull { it.key == DynamicConfig.renamedCaracatronPage(key) }
    }
}
