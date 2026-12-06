package com.caraca.customs.client.gui.painting

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.network.chat.Component

/**
 * Scrolling list of the painting screens: the sparkles of the Poké Ball Painter and the Pokémon of the Poké Ball
 * Changer. The box itself is part of each screen's texture; the list draws its 11 px rows, the picked and hovered
 * row, and a 3 px scroll bar on the right when the rows don't fit, which the mouse wheel and dragging both move.
 *
 * @param x Left of the list, from the screen's corner.
 * @param y Top of the list.
 * @param width Width of the list.
 * @param height Height of the list.
 *
 * @author hadouz01
 * @since 1.9.0
 */
class PaintingList(private val x: Int, private val y: Int, private val width: Int, private val height: Int) {

    companion object {
        /**
         * Fill of the hovered row and buttons.
         */
        const val HOVER_COLOR = 0x40FFFFFF

        /**
         * Height of a row.
         */
        const val ROW_HEIGHT = 11

        private const val PADDING = 2
        private const val TEXT_X = 4
        private const val TEXT_Y = 2
        private const val BAR_WIDTH = 3
        private const val SELECTED_COLOR = 0x80FFFFFF.toInt()
        private const val BAR_COLOR = 0xFFFCFCFC.toInt()
        private const val TRACK_COLOR = 0xFF007CA4.toInt()
        private const val TEXT_COLOR = 0xFFFFFF
    }

    private var scroll = 0
    private var grabOffset: Int? = null

    /**
     * How many rows fit.
     */
    val visibleRows: Int get() = (height - PADDING * 2) / ROW_HEIGHT

    /**
     * Draws text rows.
     *
     * @param left Screen's left.
     * @param top Screen's top.
     * @param rows Text of every row.
     * @param selected Selected row, -1 for none.
     */
    fun render(context: GuiGraphics, left: Int, top: Int, mouseX: Int, mouseY: Int, rows: List<Component>, selected: Int) {
        val font = Minecraft.getInstance().font
        render(context, left, top, mouseX, mouseY, rows.size, selected) { index, rowX, rowY, rowWidth ->
            context.drawString(font, font.substrByWidth(rows[index], rowWidth - TEXT_X * 2).string, rowX + TEXT_X, rowY + TEXT_Y, TEXT_COLOR)
        }
    }

    /**
     * Draws the visible rows and the scroll bar.
     *
     * @param left Screen's left.
     * @param top Screen's top.
     * @param count Number of rows.
     * @param selected Selected row, -1 for none.
     * @param drawRow Draws one row from its index, left, top and width.
     */
    fun render(
        context: GuiGraphics, left: Int, top: Int, mouseX: Int, mouseY: Int, count: Int, selected: Int, drawRow: (Int, Int, Int, Int) -> Unit
    ) {
        scroll = scroll.coerceIn(0, maxOf(0, count - visibleRows))
        val panelLeft = left + x
        val panelTop = top + y

        val scrolls = count > visibleRows
        val rowWidth = width - PADDING * 2 - if (scrolls) BAR_WIDTH + 1 else 0
        val hovered = if (isOver(left, top, mouseX, mouseY)) rowAt(left, top, mouseY) else null
        context.enableScissor(panelLeft + 1, panelTop + 1, panelLeft + width - 1, panelTop + height - 1)
        for (visible in 0 until visibleRows) {
            val index = scroll + visible
            if (index >= count) break
            val rowX = panelLeft + PADDING
            val rowY = panelTop + PADDING + visible * ROW_HEIGHT
            if (index == selected) context.fill(rowX, rowY, rowX + rowWidth, rowY + ROW_HEIGHT, SELECTED_COLOR)
            else if (index == hovered) context.fill(rowX, rowY, rowX + rowWidth, rowY + ROW_HEIGHT, HOVER_COLOR)
            drawRow(index, rowX, rowY, rowWidth)
        }
        context.disableScissor()

        if (scrolls) {
            val trackX = trackX(left)
            val trackTop = trackTop(top)
            context.fill(trackX, trackTop, trackX + BAR_WIDTH, trackTop + trackHeight(), TRACK_COLOR)
            val barTop = barTop(top, count)
            context.fill(trackX, barTop, trackX + BAR_WIDTH, barTop + barHeight(count), BAR_COLOR)
        }
    }

    /**
     * Starts dragging the scroll bar when the mouse is on its track: grabbing the white bar keeps the spot it was
     * grabbed at, a click elsewhere on the track centers the bar there.
     *
     * @param left Screen's left.
     * @param top Screen's top.
     * @param count Number of rows.
     * @return Whether the click was on the track.
     */
    fun mouseClicked(left: Int, top: Int, mouseX: Int, mouseY: Int, count: Int): Boolean {
        if (count <= visibleRows) return false
        val trackX = trackX(left)
        val trackTop = trackTop(top)
        if (mouseX < trackX || mouseX >= trackX + BAR_WIDTH || mouseY < trackTop || mouseY >= trackTop + trackHeight()) return false
        val barTop = barTop(top, count)
        val onBar = mouseY >= barTop && mouseY < barTop + barHeight(count)
        grabOffset = if (onBar) mouseY - barTop else barHeight(count) / 2
        dragTo(top, mouseY, count)
        return true
    }

    /**
     * Moves the scroll bar while it's dragged.
     *
     * @param top Screen's top.
     * @param count Number of rows.
     * @return Whether the bar is being dragged.
     */
    fun mouseDragged(top: Int, mouseY: Int, count: Int): Boolean {
        if (grabOffset == null) return false
        dragTo(top, mouseY, count)
        return true
    }

    /**
     * Lets go of the scroll bar.
     *
     * @return Whether the bar was being dragged.
     */
    fun mouseReleased(): Boolean {
        val dragging = grabOffset != null
        grabOffset = null
        return dragging
    }

    private fun dragTo(top: Int, mouseY: Int, count: Int) {
        val room = trackHeight() - barHeight(count)
        if (room <= 0) return
        val barTop = mouseY - (grabOffset ?: 0) - trackTop(top)
        scroll = Math.round(barTop.coerceIn(0, room).toFloat() * (count - visibleRows) / room)
    }

    private fun trackX(left: Int): Int = left + x + width - PADDING - BAR_WIDTH

    private fun trackTop(top: Int): Int = top + y + PADDING

    private fun trackHeight(): Int = height - PADDING * 2

    private fun barHeight(count: Int): Int = maxOf(ROW_HEIGHT, trackHeight() * visibleRows / count)

    private fun barTop(top: Int, count: Int): Int = trackTop(top) + (trackHeight() - barHeight(count)) * scroll / maxOf(1, count - visibleRows)

    /**
     * Checks if the mouse is over the list.
     */
    fun isOver(left: Int, top: Int, mouseX: Int, mouseY: Int): Boolean =
        mouseX >= left + x && mouseX < left + x + width && mouseY >= top + y && mouseY < top + y + height

    /**
     * Index of the row under the mouse, or `null` between rows and past the last visible one.
     */
    fun rowAt(left: Int, top: Int, mouseY: Int): Int? {
        val inside = mouseY - (top + y + PADDING)
        if (inside < 0) return null
        val visible = inside / ROW_HEIGHT
        return if (visible < visibleRows) scroll + visible else null
    }

    /**
     * Scrolls by some rows.
     *
     * @param rows Rows to move, down when positive.
     * @param count Number of rows.
     */
    fun scroll(rows: Int, count: Int) {
        scroll = (scroll + rows).coerceIn(0, maxOf(0, count - visibleRows))
    }

    /**
     * Scrolls so a row is visible.
     *
     * @param index Row to show.
     */
    fun show(index: Int) {
        if (index < scroll) scroll = index
        if (index >= scroll + visibleRows) scroll = index - visibleRows + 1
    }
}
