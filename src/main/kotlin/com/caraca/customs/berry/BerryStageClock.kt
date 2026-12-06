package com.caraca.customs.berry

/**
 * When the current growth stage of a berry tree ends, added to Cobblemon's `BerryBlockEntity`. Cobblemon only checks
 * its stage timer on random ticks (about once a minute), so short stages also schedule a block tick for this moment,
 * and `BerryBlockTickMixin` uses it to tell an on-time tick from an early one.
 *
 * @author hadouz01
 * @since 1.7.11
 */
interface BerryStageClock {

    /**
     * Gets the game time the current stage ends at.
     *
     * @return The game time, or `0` when unknown (stages set before this was added).
     */
    fun `caraca$stageEndsAt`(): Long
}
