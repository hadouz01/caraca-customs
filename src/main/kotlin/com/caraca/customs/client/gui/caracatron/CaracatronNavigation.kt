package com.caraca.customs.client.gui.caracatron

import com.cobblemon.mod.common.api.gui.blitk
import com.mojang.math.Axis
import net.minecraft.Util
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import kotlin.math.ceil

/**
 * Page navigation at the top of the Caracatron: the previous page on the left and the next one on the right
 * ([CaracatronPage]). Hovering an option sways it a pixel at a time, 8-bit style, over a box showing its click area.
 *
 * @param page Page being shown.
 * @param onNavigate Called with the page picked by a click or the mouse wheel.
 *
 * @author hadouz01
 * @since 1.7.4
 */
class CaracatronNavigation(private val page: CaracatronPage, private val onNavigate: (CaracatronPage) -> Unit) {

    /**
     * One of the two options.
     *
     * @property target Page the option opens.
     * @property direction `-1` for the left option, `1` for the right one.
     * @property areaX Left edge of the option's click area, which holds its arrow and name with room for the sway.
     * @property areaWidth Width of the click area, wider than [AREA_WIDTH] when the name needs it.
     */
    private class Option(val target: CaracatronPage, val direction: Int, val areaX: Int, val areaWidth: Int) {
        var hoverStart: Long? = null
    }

    companion object {
        private const val TEXT_Y = 18.5
        private const val AREA_TOP = 17
        private const val AREA_HEIGHT = 7
        private const val AREA_WIDTH = 37

        private const val LEFT_ARROW_CENTER_X = 108.5f
        private const val LEFT_TEXT_X = 112
        private const val LEFT_AREA_X = 104
        private const val RIGHT_ARROW_CENTER_X = 236.5f
        private const val RIGHT_TEXT_RIGHT = 233
        private const val RIGHT_AREA_RIGHT = 241
        private const val ARROW_CENTER_Y = 20.5f

        private const val ARROW_WIDTH = 12
        private const val ARROW_HEIGHT = 6
        private const val SCALE = 0.5f

        /**
         * Pixel offsets of the hover animation, one per step, in the arrow's direction.
         */
        private val SWAY = intArrayOf(0, 1, 2, 1)
        private const val SWAY_STEP_MILLIS = 220L

        private const val HOVER_FILL_ALPHA = 0x30
        private const val HOVER_OUTLINE_ALPHA = 0x70
    }

    private val options = listOf(option(page.previous, -1), option(page.next, 1)).filter { it.target != page }

    /**
     * Builds an option with a click area that fits its arrow, its name and the sway. The left one grows to the right and
     * the right one to the left, so long names like "Itens/Blocos" stay inside their box.
     *
     * @param target Page the option opens.
     * @param direction `-1` for the left option, `1` for the right one.
     */
    private fun option(target: CaracatronPage, direction: Int): Option {
        val nameWidth = ceil(Minecraft.getInstance().font.width(target.label()) * SCALE).toInt()
        val margin = if (direction < 0) LEFT_TEXT_X - LEFT_AREA_X else RIGHT_AREA_RIGHT - RIGHT_TEXT_RIGHT
        val width = maxOf(AREA_WIDTH, margin + nameWidth + SWAY.max() + 1)
        return Option(target, direction, if (direction < 0) LEFT_AREA_X else RIGHT_AREA_RIGHT - width, width)
    }

    /**
     * Draws both options.
     *
     * @param context Current GUI graphics.
     * @param originX Caracatron's left edge on screen.
     * @param originY Caracatron's top edge on screen.
     * @param mouseX Mouse x relative to the Caracatron.
     * @param mouseY Mouse y relative to the Caracatron.
     */
    fun render(context: GuiGraphics, originX: Int, originY: Int, mouseX: Double, mouseY: Double) {
        val font = Minecraft.getInstance().font
        val now = Util.getMillis()
        options.forEach { option ->
            val start = if (isOver(option, mouseX, mouseY)) option.hoverStart ?: now.also { option.hoverStart = it } else null
            option.hoverStart = start
            val offset = if (start == null) 0 else SWAY[((now - start) / SWAY_STEP_MILLIS % SWAY.size).toInt()] * option.direction

            if (start != null) hoverBox(context, originX + option.areaX, originY + AREA_TOP, option.areaWidth)

            val label = option.target.label().copy()
            val textX = if (option.direction < 0) LEFT_TEXT_X.toDouble() else RIGHT_TEXT_RIGHT - font.width(label) * SCALE.toDouble()
            CaracatronTextColors.drawHeaderText(context, label, originX + textX + offset, originY + TEXT_Y, scale = SCALE)
            val arrowX = if (option.direction < 0) LEFT_ARROW_CENTER_X else RIGHT_ARROW_CENTER_X
            arrow(context, originX + arrowX + offset, originY + ARROW_CENTER_Y, option.direction)
        }
    }

    /**
     * Opens the page of the option under the mouse.
     *
     * @param mouseX Mouse x relative to the Caracatron.
     * @param mouseY Mouse y relative to the Caracatron.
     * @return Whether an option was clicked.
     */
    fun mouseClicked(mouseX: Double, mouseY: Double): Boolean {
        val option = options.firstOrNull { isOver(it, mouseX, mouseY) } ?: return false
        onNavigate(option.target)
        return true
    }

    /**
     * Goes to the page before or after the current one when the wheel turns over either option: up for the previous page,
     * down for the next one. Does nothing while the wheel shortcuts are off ([CaracatronState.wheelLocked]).
     *
     * @param mouseX Mouse x relative to the Caracatron.
     * @param mouseY Mouse y relative to the Caracatron.
     * @param amount Wheel movement, positive going up.
     * @return Whether the wheel was over an option.
     */
    fun mouseScrolled(mouseX: Double, mouseY: Double, amount: Double): Boolean {
        if (amount == 0.0 || !isOver(mouseX, mouseY)) return false
        if (!CaracatronState.wheelLocked) onNavigate(if (amount > 0) page.previous else page.next)
        return true
    }

    /**
     * Checks if the mouse is over one of the options.
     *
     * @param mouseX Mouse x relative to the Caracatron.
     * @param mouseY Mouse y relative to the Caracatron.
     */
    fun isOver(mouseX: Double, mouseY: Double): Boolean = options.any { isOver(it, mouseX, mouseY) }

    private fun isOver(option: Option, mouseX: Double, mouseY: Double): Boolean {
        return mouseX >= option.areaX && mouseX < option.areaX + option.areaWidth && mouseY >= AREA_TOP && mouseY < AREA_TOP + AREA_HEIGHT
    }

    /**
     * Draws the box behind a hovered option, filling its whole click area with a translucent white and
     * outlining it a little stronger.
     *
     * @param x Left edge of the click area on screen.
     * @param y Top edge of the click area on screen.
     * @param width Width of the click area.
     */
    private fun hoverBox(context: GuiGraphics, x: Int, y: Int, width: Int) {
        val rgb = CaracatronTextColors.LIGHT
        context.fill(x, y, x + width, y + AREA_HEIGHT, (HOVER_FILL_ALPHA shl 24) or rgb)
        context.renderOutline(x, y, width, AREA_HEIGHT, (HOVER_OUTLINE_ALPHA shl 24) or rgb)
    }

    /**
     * Draws the select arrow at half size, turned to point left or right. The texture points down, so it's turned a
     * quarter clockwise to point left and a quarter counterclockwise to point right.
     */
    private fun arrow(context: GuiGraphics, centerX: Float, centerY: Float, direction: Int) {
        val pose = context.pose()
        pose.pushPose()
        pose.translate(centerX, centerY, 0.0f)
        pose.mulPose(Axis.ZP.rotationDegrees(if (direction < 0) 90.0f else -90.0f))
        pose.scale(SCALE, SCALE, 1.0f)
        blitk(
            matrixStack = pose,
            texture = CaracatronColors.icon("select_arrow"),
            x = -ARROW_WIDTH / 2,
            y = -ARROW_HEIGHT / 2,
            width = ARROW_WIDTH,
            height = ARROW_HEIGHT
        )
        pose.popPose()
    }
}
