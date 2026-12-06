package com.caraca.customs.client.gui.caracatron

import net.minecraft.client.gui.GuiGraphics

/**
 * Dashed outlines of the Caracatron, like the "+ Add Guide" row of the Wiki: Minecraft has no dashed line, so it's drawn
 * one 1 px dash at a time.
 *
 * @author hadouz01
 * @since 1.7.12
 */
object CaracatronDashes {

    private const val DASH = 2
    private const val GAP = 2

    /**
     * Draws a dashed outline inside a box, in whatever units the pose is in.
     *
     * @param context Current GUI graphics.
     * @param x Left edge.
     * @param y Top edge.
     * @param width Width of the box.
     * @param height Height of the box.
     * @param color ARGB color of the dashes.
     */
    fun outline(context: GuiGraphics, x: Int, y: Int, width: Int, height: Int, color: Int) {
        val right = x + width - 1
        val bottom = y + height - 1
        var step = 0
        while (step < width) {
            val end = minOf(step + DASH, width)
            context.fill(x + step, y, x + end, y + 1, color)
            context.fill(x + step, bottom, x + end, bottom + 1, color)
            step += DASH + GAP
        }
        step = 0
        while (step < height) {
            val end = minOf(step + DASH, height)
            context.fill(x, y + step, x + 1, y + end, color)
            context.fill(right, y + step, right + 1, y + end, color)
            step += DASH + GAP
        }
    }
}
