package com.caraca.customs.client.gui.caracatron

import com.cobblemon.mod.common.client.render.drawScaledText
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation

/**
 * Drawer of the Caracatron's filter bar, like the screen color one. Clicking the filter name opens it upwards with
 * every filter of the page, [VISIBLE_ROWS] at a time. While it's open it takes every click: a row picks that filter,
 * anywhere else closes it.
 *
 * @param label Name of a filter in the drawer.
 * @param onSelect Called with a newly picked filter.
 *
 * @author hadouz01
 * @since 1.7.6
 */
class CaracatronFilterSelect<T>(private val label: (T) -> Component, private val onSelect: (T) -> Unit) {

    companion object {
        private const val AREA_X = 26
        private const val AREA_Y = 180
        private const val AREA_WIDTH = 125
        private const val AREA_HEIGHT = 11

        private const val DRAWER_X = 24
        private const val DRAWER_WIDTH = 128
        private const val DRAWER_BOTTOM = 179
        private const val VISIBLE_ROWS = 8
        private const val SCALE = 0.5f
    }

    private val drawer = CaracatronDrawer(DRAWER_X, DRAWER_WIDTH, DRAWER_BOTTOM, opensUp = true, visibleRows = VISIBLE_ROWS)

    private var options: List<T> = emptyList()

    /**
     * Whether the drawer is open.
     */
    val isOpen: Boolean get() = drawer.isOpen

    /**
     * Draws the hover box over the filter name and, while open, the drawer over everything else.
     *
     * @param context Current GUI graphics.
     * @param originX Caracatron's left edge on screen.
     * @param originY Caracatron's top edge on screen.
     * @param mouseX Mouse x relative to the Caracatron.
     * @param mouseY Mouse y relative to the Caracatron.
     * @param selected Filter in use.
     * @param scrollTrack Scroll bar track of the screen color.
     */
    fun render(
        context: GuiGraphics,
        originX: Int,
        originY: Int,
        mouseX: Double,
        mouseY: Double,
        selected: T,
        scrollTrack: ResourceLocation
    ) {
        if (!isOpen) {
            if (isOverArea(mouseX, mouseY)) {
                val left = originX + AREA_X
                val top = originY + AREA_Y
                context.fill(left, top, left + AREA_WIDTH, top + AREA_HEIGHT, CaracatronDrawer.HOVER_COLOR)
            }
            return
        }

        drawer.render(context, originX, originY, mouseX, mouseY, options.indexOf(selected), scrollTrack) { index, left, rowY ->
            drawScaledText(context = context, text = label(options[index]).copy(), x = left + 3, y = rowY + 1.5, scale = SCALE, shadow = true)
        }
    }

    /**
     * Handles a left click.
     *
     * @param mouseX Mouse x relative to the Caracatron.
     * @param mouseY Mouse y relative to the Caracatron.
     * @param available Filters of the page, in order.
     * @param selected Filter in use.
     * @return Whether the click was used: always while open, and on the filter name while closed.
     */
    fun mouseClicked(mouseX: Double, mouseY: Double, available: List<T>, selected: T): Boolean {
        if (!isOpen) {
            if (!isOverArea(mouseX, mouseY)) return false
            options = available
            drawer.open(options.size, options.indexOf(selected))
            return true
        }

        if (drawer.startDrag(mouseX, mouseY)) return true
        val filter = options.getOrNull(drawer.rowAt(mouseX, mouseY))
        if (filter != null && filter != selected) onSelect(filter)
        drawer.close()
        return true
    }

    /**
     * Scrolls the drawer when the mouse is over it.
     *
     * @param mouseX Mouse x relative to the Caracatron.
     * @param mouseY Mouse y relative to the Caracatron.
     * @param amount Wheel movement, positive going up.
     * @return Whether the drawer took the scroll.
     */
    fun mouseScrolled(mouseX: Double, mouseY: Double, amount: Double): Boolean = drawer.mouseScrolled(mouseX, mouseY, amount)

    /**
     * Moves the drawer along with its dragged scroll bar.
     *
     * @param deltaY Mouse movement since the last drag event.
     * @return Whether the scroll bar is being dragged.
     */
    fun drag(deltaY: Double): Boolean = drawer.drag(deltaY)

    /**
     * Releases the scroll bar.
     */
    fun stopDrag() {
        drawer.stopDrag()
    }

    /**
     * Closes the drawer, like when the page changes.
     */
    fun close() {
        drawer.close()
    }

    /**
     * Checks if the mouse is over the open drawer, where nothing under it should react.
     *
     * @param mouseX Mouse x relative to the Caracatron.
     * @param mouseY Mouse y relative to the Caracatron.
     */
    fun isOverDrawer(mouseX: Double, mouseY: Double): Boolean = drawer.isOver(mouseX, mouseY)

    private fun isOverArea(mouseX: Double, mouseY: Double): Boolean {
        return mouseX >= AREA_X && mouseX < AREA_X + AREA_WIDTH && mouseY >= AREA_Y && mouseY < AREA_Y + AREA_HEIGHT
    }
}
