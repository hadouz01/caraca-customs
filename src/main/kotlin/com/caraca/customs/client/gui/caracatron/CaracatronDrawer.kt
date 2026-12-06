package com.caraca.customs.client.gui.caracatron

import net.minecraft.client.gui.GuiGraphics
import net.minecraft.resources.ResourceLocation

/**
 * Drop-down list shared by the Caracatron's selects (screen color and filter): a dark box over everything else, one
 * [ROW_HEIGHT] row per option, [visibleRows] at a time with a scroll bar past that. Each select draws its own rows.
 *
 * @param x Left edge, relative to the Caracatron.
 * @param width Width of the drawer.
 * @param anchorY Top edge when it opens downwards, bottom edge when it opens upwards.
 * @param opensUp Whether it opens upwards from [anchorY].
 * @param visibleRows Rows shown at once.
 *
 * @author hadouz01
 * @since 1.7.11
 */
class CaracatronDrawer(
    private val x: Int,
    private val width: Int,
    private val anchorY: Int,
    private val opensUp: Boolean,
    private val visibleRows: Int
) {

    companion object {
        /**
         * Height of a row.
         */
        const val ROW_HEIGHT = 7

        /**
         * Fill of a hovered row, also used by the boxes the drawers open from.
         */
        const val HOVER_COLOR = 0x30FFFFFF

        private const val SELECTED_COLOR = 0x50FFFFFF
        private const val DRAWER_COLOR = 0xF0141E21.toInt()
        private const val DRAWER_BORDER = 0xFF606B6E.toInt()
        private const val DRAWER_Z = 400.0f
        private const val SCROLL_BAR_SPACE = 4
    }

    /**
     * Whether the drawer is open.
     */
    var isOpen: Boolean = false
        private set

    private var count = 0

    private val rows: Int get() = count.coerceAtMost(visibleRows)
    private val top: Int get() = if (opensUp) anchorY - rows * ROW_HEIGHT else anchorY
    private val bottom: Int get() = top + rows * ROW_HEIGHT
    private val hasScrollBar: Boolean get() = count > visibleRows

    private val scroll = run {
        val fullTop = if (opensUp) anchorY - visibleRows * ROW_HEIGHT else anchorY
        CaracatronScrollBar(x + width - 3, fullTop + 1, fullTop + visibleRows * ROW_HEIGHT - 1, 2, 1, 6)
    }

    /**
     * Opens the drawer, scrolled so the selected row shows.
     *
     * @param options How many rows it has.
     * @param selected Index of the selected row, `-1` for none.
     */
    fun open(options: Int, selected: Int) {
        count = options
        isOpen = true
        scroll.resize(count * ROW_HEIGHT, rows * ROW_HEIGHT)
        scroll.reset()
        scroll.scrollBy(((selected - visibleRows + 1).coerceAtLeast(0) * ROW_HEIGHT).toDouble())
    }

    /**
     * Closes the drawer.
     */
    fun close() {
        isOpen = false
    }

    /**
     * Draws the open drawer at z [DRAWER_Z]: its box, the selected and hovered rows, every row's content and the scroll
     * bar when needed.
     *
     * @param context Current GUI graphics.
     * @param originX Caracatron's left edge on screen.
     * @param originY Caracatron's top edge on screen.
     * @param mouseX Mouse x relative to the Caracatron.
     * @param mouseY Mouse y relative to the Caracatron.
     * @param selected Index of the selected row.
     * @param scrollTrack Scroll bar track of the screen color.
     * @param drawRow Draws a row's content, from its index, left edge and top on screen.
     */
    fun render(
        context: GuiGraphics,
        originX: Int,
        originY: Int,
        mouseX: Double,
        mouseY: Double,
        selected: Int,
        scrollTrack: ResourceLocation,
        drawRow: (index: Int, left: Int, rowY: Int) -> Unit
    ) {
        if (!isOpen) return
        val pose = context.pose()
        pose.pushPose()
        pose.translate(0.0f, 0.0f, DRAWER_Z)

        val left = originX + x
        val right = left + width
        val screenTop = originY + top
        val screenBottom = originY + bottom
        context.fill(left, screenTop, right, screenBottom, DRAWER_COLOR)
        context.renderOutline(left - 1, screenTop - 1, width + 2, rows * ROW_HEIGHT + 2, DRAWER_BORDER)

        val hovered = rowAt(mouseX, mouseY)
        context.enableScissor(left, screenTop, right, screenBottom)
        for (index in 0 until count) {
            val rowY = screenTop + index * ROW_HEIGHT - scroll.offset.toInt()
            when (index) {
                selected -> context.fill(left, rowY, right, rowY + ROW_HEIGHT, SELECTED_COLOR)
                hovered -> context.fill(left, rowY, right, rowY + ROW_HEIGHT, HOVER_COLOR)
            }
            drawRow(index, left, rowY)
        }
        context.disableScissor()

        if (hasScrollBar) scroll.render(context, originX, originY, CaracatronColors.icon("scrollbar_slide"), scrollTrack)
        pose.popPose()
    }

    /**
     * Index of the row under the mouse, or `-1`. The scroll bar column doesn't count as a row.
     *
     * @param mouseX Mouse x relative to the Caracatron.
     * @param mouseY Mouse y relative to the Caracatron.
     */
    fun rowAt(mouseX: Double, mouseY: Double): Int {
        if (!isOver(mouseX, mouseY)) return -1
        if (hasScrollBar && mouseX >= x + width - SCROLL_BAR_SPACE) return -1
        val index = ((mouseY - top + scroll.offset) / ROW_HEIGHT).toInt()
        return if (index in 0 until count) index else -1
    }

    /**
     * Checks if the mouse is over the open drawer.
     *
     * @param mouseX Mouse x relative to the Caracatron.
     * @param mouseY Mouse y relative to the Caracatron.
     */
    fun isOver(mouseX: Double, mouseY: Double): Boolean {
        return isOpen && mouseX >= x && mouseX < x + width && mouseY >= top && mouseY < bottom
    }

    /**
     * Scrolls the drawer when the mouse is over it.
     *
     * @param mouseX Mouse x relative to the Caracatron.
     * @param mouseY Mouse y relative to the Caracatron.
     * @param amount Wheel movement, positive going up.
     * @return Whether the drawer took the scroll.
     */
    fun mouseScrolled(mouseX: Double, mouseY: Double, amount: Double): Boolean {
        if (!isOver(mouseX, mouseY)) return false
        scroll.scrollBy(-amount * ROW_HEIGHT)
        return true
    }

    /**
     * Starts dragging the scroll bar when it's under the mouse.
     *
     * @param mouseX Mouse x relative to the Caracatron.
     * @param mouseY Mouse y relative to the Caracatron.
     * @return Whether the drag started.
     */
    fun startDrag(mouseX: Double, mouseY: Double): Boolean = scroll.startDrag(mouseX, mouseY)

    /**
     * Moves the drawer along with its dragged scroll bar.
     *
     * @param deltaY Mouse movement since the last drag event.
     * @return Whether the scroll bar is being dragged.
     */
    fun drag(deltaY: Double): Boolean = isOpen && scroll.drag(deltaY)

    /**
     * Releases the scroll bar.
     */
    fun stopDrag() {
        scroll.stopDrag()
    }
}
