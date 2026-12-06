package com.caraca.customs.client.gui.pokedex

import com.caraca.customs.client.gui.caracatron.CaracatronColors
import com.caraca.customs.client.gui.caracatron.CaracatronDrawer
import com.cobblemon.mod.common.client.render.drawScaledText
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import net.minecraft.resources.ResourceLocation

/**
 * Drawer of Cobblemon's Pokédex region filter: clicking the globe or the region name lists every region, with a scroll
 * bar that follows the mouse wheel and can be dragged. Works the same on a Pokédex opened from the item or from the
 * Caracatron, and Cobblemon's arrows next to it keep working.
 *
 * @author hadouz01
 * @since 1.10.3
 */
class PokedexRegionDrawer {

    companion object {
        private const val BOX_X = 25
        private const val BOX_Y = 13
        private const val BOX_WIDTH = 69
        private const val BOX_HEIGHT = 12
        private const val DRAWER_WIDTH = 82
        private const val VISIBLE_ROWS = 12
        private const val TEXT_X = 3
        private const val TEXT_Y = 1.5
        private const val SCALE = 0.5f
        private const val TEXT_WIDTH = (DRAWER_WIDTH - 8) * 2
    }

    private val drawer = CaracatronDrawer(BOX_X, DRAWER_WIDTH, BOX_Y + BOX_HEIGHT + 1, opensUp = false, visibleRows = VISIBLE_ROWS)

    /**
     * Whether the drawer is open.
     */
    val isOpen: Boolean get() = drawer.isOpen

    /**
     * Draws the hover box over the region filter and, while open, the drawer over everything else.
     *
     * @param context Current GUI graphics.
     * @param originX Pokédex's left edge on screen.
     * @param originY Pokédex's top edge on screen.
     * @param mouseX Mouse x relative to the Pokédex.
     * @param mouseY Mouse y relative to the Pokédex.
     * @param regions Every region, in Cobblemon's order.
     * @param selected Index of the region shown.
     */
    fun render(context: GuiGraphics, originX: Int, originY: Int, mouseX: Double, mouseY: Double, regions: List<ResourceLocation>, selected: Int) {
        if (!isOpen && isOverBox(mouseX, mouseY)) {
            context.fill(originX + BOX_X, originY + BOX_Y, originX + BOX_X + BOX_WIDTH, originY + BOX_Y + BOX_HEIGHT, CaracatronDrawer.HOVER_COLOR)
        }
        val track = CaracatronColors.part(CaracatronColors.current(CaracatronColors.available()), "scrollbar_track")
        drawer.render(context, originX, originY, mouseX, mouseY, selected, track) { index, left, rowY ->
            drawScaledText(
                context = context, text = nameOf(regions[index]), x = left + TEXT_X, y = rowY + TEXT_Y,
                scale = SCALE, maxCharacterWidth = TEXT_WIDTH, shadow = true
            )
        }
    }

    /**
     * Handles a left click: opens the drawer from the region filter, or picks the clicked region and closes it.
     *
     * @param mouseX Mouse x relative to the Pokédex.
     * @param mouseY Mouse y relative to the Pokédex.
     * @param regions Every region.
     * @param selected Index of the region shown.
     * @param pick Shows a region, by index.
     * @return Whether the click was used: always while open, and on the region filter while closed.
     */
    fun mouseClicked(mouseX: Double, mouseY: Double, regions: List<ResourceLocation>, selected: Int, pick: (Int) -> Unit): Boolean {
        if (!isOpen) {
            if (!isOverBox(mouseX, mouseY) || regions.isEmpty()) return false
            drawer.open(regions.size, selected)
            return true
        }
        if (drawer.startDrag(mouseX, mouseY)) return true
        val index = drawer.rowAt(mouseX, mouseY)
        if (index >= 0 && index != selected) pick(index)
        drawer.close()
        return true
    }

    /**
     * Scrolls the open drawer when the mouse is over it.
     *
     * @return Whether the drawer took the scroll.
     */
    fun mouseScrolled(mouseX: Double, mouseY: Double, amount: Double): Boolean = drawer.mouseScrolled(mouseX, mouseY, amount)

    /**
     * Moves the drawer along with its dragged scroll bar.
     *
     * @return Whether the scroll bar is being dragged.
     */
    fun mouseDragged(deltaY: Double): Boolean = drawer.drag(deltaY)

    /**
     * Releases the scroll bar.
     */
    fun mouseReleased() {
        drawer.stopDrag()
    }

    private fun isOverBox(mouseX: Double, mouseY: Double): Boolean =
        mouseX >= BOX_X && mouseX < BOX_X + BOX_WIDTH && mouseY >= BOX_Y && mouseY < BOX_Y + BOX_HEIGHT

    private fun nameOf(region: ResourceLocation): MutableComponent = Component.translatable("cobblemon.ui.pokedex.region.${region.path}")
}
