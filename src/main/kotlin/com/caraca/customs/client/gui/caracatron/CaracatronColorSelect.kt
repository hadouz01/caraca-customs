package com.caraca.customs.client.gui.caracatron

import com.cobblemon.mod.common.api.gui.blitk
import com.cobblemon.mod.common.client.render.drawScaledText
import com.mojang.blaze3d.systems.RenderSystem
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import kotlin.math.ceil

/**
 * Screen color select at the top of the Caracatron. Clicking it opens a drawer with every color ([CaracatronColors]),
 * [VISIBLE_ROWS] at a time. While it's open it takes every click: a row picks that color, anywhere else closes it.
 * Closed, it shows the name of the current page; the mouse wheel still switches colors over it. The select grows with
 * the name it shows, centered, with its arrow right after the name and a lock before it, which stops the wheel from
 * changing the color while closed. While the lock is closed, clicking the name opens a drawer with the pages instead
 * ([CaracatronPage]).
 *
 * @param colors Color folders to choose from.
 * @param selected Color folder in use.
 * @param onSelect Called with the folder of a newly picked color.
 * @param onPage Called with the page picked from the page drawer.
 *
 * @author hadouz01
 * @since 1.7.2
 */
class CaracatronColorSelect(
    private val colors: List<String>,
    selected: String,
    private val onSelect: (String) -> Unit,
    private val onPage: (CaracatronPage) -> Unit = {}
) {

    companion object {
        private const val CENTER_X = 173
        private const val BOX_Y = 18
        private const val BOX_HEIGHT = 5
        private const val NAME_GAP = 3
        private const val NAME_X = 6
        private const val DRAWER_X = 147
        private const val DRAWER_WIDTH = 52

        private const val DRAWER_TOP = 24
        private const val VISIBLE_ROWS = 5
        private const val PAGE_ROWS = 6
        private const val ROW_SWATCH_SIZE = 5
        private const val BOX_SWATCH_SIZE = 3
        private const val SWATCH_U = 40
        private const val SWATCH_V = 60
        private const val SCREEN_WIDTH = 345
        private const val SCREEN_HEIGHT = 207

        private const val ARROW_WIDTH = 12
        private const val ARROW_HEIGHT = 6
        private const val SCALE = 0.5f

        private const val LOCK_GAP = 1
        private const val LOCK_WIDTH = 4
        private const val LOCK_COLOR = 0xFFFFFFFF.toInt()
        private const val LOCK_SHADOW = 0xFF3F3F3F.toInt()

        /**
         * Lock icons drawn pixel by pixel at half size, closed and open, `#` being a pixel.
         */
        private val LOCKED = listOf("..###..", ".#...#.", ".#...#.", ".#...#.", "#######", "###.###", "###.###", "#######", "#######")
        private val UNLOCKED = listOf("..###..", ".#...#.", ".#.....", ".#.....", "#######", "###.###", "###.###", "#######", "#######")
    }

    /**
     * Color folder in use.
     */
    var selected: String = selected
        private set

    private val drawer = CaracatronDrawer(DRAWER_X, DRAWER_WIDTH, DRAWER_TOP, opensUp = false, visibleRows = colors.size.coerceAtLeast(VISIBLE_ROWS))

    private val pageDrawer = CaracatronDrawer(DRAWER_X, DRAWER_WIDTH, DRAWER_TOP, opensUp = false, visibleRows = PAGE_ROWS)

    private var shownPage: CaracatronPage? = null

    private val pages: List<CaracatronPage> get() = CaracatronPage.entries.filter { it.enabled }

    /**
     * Whether the color drawer or the page drawer is open.
     */
    val isOpen: Boolean get() = drawer.isOpen || pageDrawer.isOpen

    /**
     * Left edge and width of the select, sized to the name it shows and centered on [CENTER_X] on every draw.
     */
    private var boxX = DRAWER_X
    private var boxWidth = DRAWER_WIDTH

    /**
     * Draws the select and, while open, the drawer over everything else.
     *
     * @param context Current GUI graphics.
     * @param originX Caracatron's left edge on screen.
     * @param originY Caracatron's top edge on screen.
     * @param mouseX Mouse x relative to the Caracatron.
     * @param mouseY Mouse y relative to the Caracatron.
     * @param pageName Name of the page being shown, written in bold on the select while it's closed. While it's open, the
     * select shows the color in use, like the drawer.
     * @param page Page being shown, marked in the page drawer.
     */
    fun render(
        context: GuiGraphics,
        originX: Int,
        originY: Int,
        mouseX: Double,
        mouseY: Double,
        pageName: Component,
        page: CaracatronPage? = null
    ) {
        shownPage = page
        val label = if (drawer.isOpen) CaracatronColors.displayName(selected).copy() else pageName.copy().withStyle(ChatFormatting.BOLD)
        val nameWidth = ceil(Minecraft.getInstance().font.width(label) * SCALE).toInt()
        boxWidth = NAME_X + nameWidth + NAME_GAP + (ARROW_WIDTH * SCALE).toInt() + 1
        boxX = CENTER_X - boxWidth / 2

        if (!isOpen && isOverBox(mouseX, mouseY)) {
            context.fill(originX + boxX, originY + BOX_Y, originX + boxX + boxWidth, originY + BOX_Y + BOX_HEIGHT, CaracatronDrawer.HOVER_COLOR)
        }
        swatch(context, selected, originX + boxX + 1.0f, originY + BOX_Y + 1.0f, BOX_SWATCH_SIZE)
        CaracatronTextColors.drawHeaderText(context, label, originX + boxX + NAME_X, originY + BOX_Y + 0.5, scale = SCALE)
        val arrowX = boxX + NAME_X + nameWidth + NAME_GAP
        arrow(context, CaracatronColors.icon("select_arrow"), originX + arrowX.toFloat(), originY + BOX_Y + 1.0f, pointingUp = isOpen)

        renderLock(context, originX, originY, mouseX, mouseY)

        pageDrawer.render(context, originX, originY, mouseX, mouseY, pages.indexOf(page), CaracatronColors.part(selected, "scrollbar_track")) { index, left, rowY ->
            drawScaledText(context = context, text = pages[index].label().copy(), x = left + 3, y = rowY + 1.5, scale = SCALE, shadow = true)
        }

        drawer.render(context, originX, originY, mouseX, mouseY, colors.indexOf(selected), CaracatronColors.part(selected, "scrollbar_track")) { index, left, rowY ->
            val color = colors[index]
            swatch(context, color, left + 2.0f, rowY + 1.0f, ROW_SWATCH_SIZE)
            drawScaledText(context = context, text = CaracatronColors.displayName(color).copy(), x = left + 9, y = rowY + 1.5, scale = SCALE, shadow = true)
        }
    }

    /**
     * Draws the lock right before the select, closed while the color is locked, with a hover box like the select's.
     */
    private fun renderLock(context: GuiGraphics, originX: Int, originY: Int, mouseX: Double, mouseY: Double) {
        val x = originX + lockX
        val y = originY + BOX_Y
        if (!isOpen && isOverLock(mouseX, mouseY)) context.fill(x, y, x + LOCK_WIDTH, y + BOX_HEIGHT, CaracatronDrawer.HOVER_COLOR)
        val pixels = if (CaracatronState.colorWheelLocked) LOCKED else UNLOCKED
        val pose = context.pose()
        pose.pushPose()
        pose.translate(x.toFloat(), y.toFloat(), 0.0f)
        pose.scale(SCALE, SCALE, 1.0f)
        listOf(1 to LOCK_SHADOW, 0 to LOCK_COLOR).forEach { (offset, color) ->
            pixels.forEachIndexed { row, line ->
                line.forEachIndexed { column, pixel ->
                    if (pixel == '#') context.fill(column + offset, row + offset, column + offset + 1, row + offset + 1, color)
                }
            }
        }
        pose.popPose()
    }

    /**
     * Tooltip of the select or the lock under the mouse: the lock's state, or the select's name with the mouse wheel hint
     * while the color isn't locked.
     *
     * @param mouseX Mouse x relative to the Caracatron.
     * @param mouseY Mouse y relative to the Caracatron.
     */
    fun tooltip(mouseX: Double, mouseY: Double): List<Component> {
        if (isOverLock(mouseX, mouseY)) {
            val state = if (CaracatronState.colorWheelLocked) "locked" else "unlocked"
            val lines = mutableListOf<Component>(Component.translatable("text.caraca_customs.caracatron.color_lock.$state"))
            if (CaracatronState.wheelLocked) {
                lines += Component.translatable("text.caraca_customs.caracatron.color_lock.forced").withStyle(ChatFormatting.GRAY)
            }
            return lines
        }
        if (CaracatronState.colorWheelLocked) return listOf(Component.translatable("text.caraca_customs.caracatron.page_select"))
        return CaracatronPages.wheelTooltip(Component.translatable("option.caraca_customs.caracatron_color"))
    }

    /**
     * Handles a left click.
     *
     * @param mouseX Mouse x relative to the Caracatron.
     * @param mouseY Mouse y relative to the Caracatron.
     * @return Whether the click was used: always while open, and on the select while closed.
     */
    fun mouseClicked(mouseX: Double, mouseY: Double): Boolean {
        if (!isOpen) {
            if (isOverLock(mouseX, mouseY)) {
                CaracatronState.colorLocked = !CaracatronState.colorLocked
                return true
            }
            if (!isOverBox(mouseX, mouseY)) return false
            if (CaracatronState.colorWheelLocked) pageDrawer.open(pages.size, pages.indexOf(shownPage)) else drawer.open(colors.size, colors.indexOf(selected))
            return true
        }

        if (pageDrawer.isOpen) {
            if (pageDrawer.startDrag(mouseX, mouseY)) return true
            val page = pages.getOrNull(pageDrawer.rowAt(mouseX, mouseY))
            pageDrawer.close()
            if (page != null && page != shownPage) onPage(page)
            return true
        }

        if (drawer.startDrag(mouseX, mouseY)) return true
        val color = colors.getOrNull(drawer.rowAt(mouseX, mouseY))
        if (color != null && color != selected) {
            selected = color
            onSelect(color)
        }
        drawer.close()
        return true
    }

    /**
     * Scrolls the drawer when the mouse is over it. Over the select itself, open or not, the wheel picks the color above
     * (going up) or below (going down) in the list, going round from the first color to the last and back, unless the
     * color is locked ([CaracatronState.colorWheelLocked]).
     *
     * @param mouseX Mouse x relative to the Caracatron.
     * @param mouseY Mouse y relative to the Caracatron.
     * @param amount Wheel movement, positive going up.
     * @return Whether the select or its drawer took the scroll.
     */
    fun mouseScrolled(mouseX: Double, mouseY: Double, amount: Double): Boolean {
        if (isOverBox(mouseX, mouseY) || isOverLock(mouseX, mouseY)) {
            if (!CaracatronState.colorWheelLocked) cycle(if (amount > 0) -1 else 1)
            return true
        }
        return drawer.mouseScrolled(mouseX, mouseY, amount) || pageDrawer.mouseScrolled(mouseX, mouseY, amount)
    }

    /**
     * Picks the color a number of rows away from the selected one, going round the list.
     *
     * @param step Rows to move, negative going up.
     */
    private fun cycle(step: Int) {
        if (colors.size < 2 || step == 0) return
        val current = colors.indexOf(selected).coerceAtLeast(0)
        val color = colors[Math.floorMod(current + step, colors.size)]
        selected = color
        onSelect(color)
        CaracatronPages.playClick()
    }

    /**
     * Moves the drawer along with its dragged scroll bar.
     *
     * @param deltaY Mouse movement since the last drag event.
     * @return Whether the scroll bar is being dragged.
     */
    fun drag(deltaY: Double): Boolean = drawer.drag(deltaY) || pageDrawer.drag(deltaY)

    /**
     * Releases the scroll bar.
     */
    fun stopDrag() {
        drawer.stopDrag()
        pageDrawer.stopDrag()
    }

    /**
     * Checks if the mouse is over the select or its open drawer, where nothing under it should react.
     *
     * @param mouseX Mouse x relative to the Caracatron.
     * @param mouseY Mouse y relative to the Caracatron.
     */
    fun isOver(mouseX: Double, mouseY: Double): Boolean {
        return isOverBox(mouseX, mouseY) || isOverLock(mouseX, mouseY) || drawer.isOver(mouseX, mouseY) || pageDrawer.isOver(mouseX, mouseY)
    }

    /**
     * Checks if the mouse is over the closed select or its lock, the only places a tooltip shows ([tooltip]).
     *
     * @param mouseX Mouse x relative to the Caracatron.
     * @param mouseY Mouse y relative to the Caracatron.
     */
    fun showsTooltip(mouseX: Double, mouseY: Double): Boolean = !isOpen && (isOverBox(mouseX, mouseY) || isOverLock(mouseX, mouseY))

    private fun isOverBox(mouseX: Double, mouseY: Double): Boolean {
        return mouseX >= boxX && mouseX < boxX + boxWidth && mouseY >= BOX_Y && mouseY < BOX_Y + BOX_HEIGHT
    }

    private val lockX: Int get() = boxX - LOCK_GAP - LOCK_WIDTH

    private fun isOverLock(mouseX: Double, mouseY: Double): Boolean {
        return mouseX >= lockX && mouseX < lockX + LOCK_WIDTH && mouseY >= BOX_Y && mouseY < BOX_Y + BOX_HEIGHT
    }

    /**
     * Draws a small square cut from the middle of a color's screen, under the Pokémon list, as a sample of the color.
     * Slots are the same for every color, so they can't be the sample anymore.
     */
    private fun swatch(context: GuiGraphics, color: String, x: Float, y: Float, size: Int) {
        blitk(
            matrixStack = context.pose(),
            texture = CaracatronColors.part(color, "caracatron_screen"),
            x = x,
            y = y,
            width = size,
            height = size,
            uOffset = SWATCH_U,
            vOffset = SWATCH_V,
            textureWidth = SCREEN_WIDTH,
            textureHeight = SCREEN_HEIGHT
        )
    }

    /**
     * Draws the select arrow at half size, mirrored when it points up.
     */
    private fun arrow(context: GuiGraphics, texture: ResourceLocation, x: Float, y: Float, pointingUp: Boolean) {
        val pose = context.pose()
        pose.pushPose()
        pose.translate(x, y + if (pointingUp) ARROW_HEIGHT * SCALE else 0.0f, 0.0f)
        pose.scale(SCALE, if (pointingUp) -SCALE else SCALE, 1.0f)
        RenderSystem.disableCull()
        blitk(matrixStack = context.pose(), texture = texture, x = 0, y = 0, width = ARROW_WIDTH, height = ARROW_HEIGHT)
        RenderSystem.enableCull()
        pose.popPose()
    }
}
