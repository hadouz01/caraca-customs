package com.caraca.customs.painting

/**
 * Paint of the Colourful Balls resting on a Healing Machine, added to Cobblemon's `HealingMachineBlockEntity` by
 * `HealingMachinePaintMixin`. Cobblemon only keeps each ball's name there, so without it they showed up unpainted.
 *
 * @author hadouz01
 * @since 1.10.9
 */
interface HealingMachinePaints {

    /**
     * Gets the paint of the ball in a party slot.
     *
     * @param index Party slot of the ball.
     * @return Its paint, or `null` for an unpainted ball.
     */
    fun `caraca$paintAt`(index: Int): BallPaint?
}
