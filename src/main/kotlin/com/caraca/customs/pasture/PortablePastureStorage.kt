package com.caraca.customs.pasture

/**
 * What a Portable Pasture keeps besides Cobblemon's own pasture data, added to Cobblemon's `PokemonPastureBlockEntity`
 * by `PokemonPastureBlockEntityMixin`: its item compartment and the Cobbreeding egg timer. Regular pastures carry
 * them too but never use or save them.
 *
 * @author hadouz01
 * @since 1.10.1
 */
interface PortablePastureStorage {

    /**
     * Gets the compartment where loot and eggs show up.
     */
    fun `caraca$compartment`(): PortablePastureInventory

    /**
     * Gets the game time the current egg started, or `-1` when no egg is on its way.
     */
    fun `caraca$eggStart`(): Long

    /**
     * Sets the game time the current egg started.
     *
     * @param time Game time, `-1` to stop.
     */
    fun `caraca$setEggStart`(time: Long)

    /**
     * Gets how many ticks the current egg takes, or `-1` before one is rolled.
     */
    fun `caraca$eggTicks`(): Int

    /**
     * Sets how many ticks the current egg takes.
     *
     * @param ticks Ticks, `-1` to roll a new time.
     */
    fun `caraca$setEggTicks`(ticks: Int)
}
