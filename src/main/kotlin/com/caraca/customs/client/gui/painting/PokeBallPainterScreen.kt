package com.caraca.customs.client.gui.painting

import com.caraca.CaracaCustoms
import com.caraca.customs.client.painting.PaintSparkles
import com.caraca.customs.network.PokeBallPaintPayload
import com.caraca.customs.painting.PokeBallPainterMenu
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.item.ItemStack

/**
 * Screen of the Poké Ball Painter, drawn after `painter_main_screen.png` and `painter_sparkle_screen.png` at Minecraft's
 * own scale, always in Cerulean. The main view has the ball slot, the 3 rows of 2 Apricorns and the preview square
 * showing the 3D model of the ball being made, with "360°" and the check on its corners. The star swaps the whole top panel for the sparkle view: the list of sparkles, grouped by kind of ball or by
 * name ([sorting]), and the picked sparkle's send out flash in the dark square.
 *
 * @param menu The painter's menu.
 * @param inventory Player's inventory.
 * @param title Screen title.
 *
 * @author hadouz01
 * @since 1.9.0
 */
class PokeBallPainterScreen(menu: PokeBallPainterMenu, inventory: Inventory, title: Component) :
    AbstractContainerScreen<PokeBallPainterMenu>(menu, inventory, title) {

    companion object {
        private val TEXTURE = CaracaCustoms.id("textures/gui/poke_ball_painter/painter.png")
        private val SPARKLE_TEXTURE = CaracaCustoms.id("textures/gui/poke_ball_painter/painter_sparkle.png")
        private val STAR = CaracaCustoms.id("textures/gui/poke_ball_painter/sparkle_icon.png")
        private val STAR_ON = CaracaCustoms.id("textures/gui/poke_ball_painter/sparkle_icon_on.png")
        private val SORT = CaracaCustoms.id("textures/gui/poke_ball_painter/sort.png")

        private const val STAR_X = 68
        private const val STAR_Y = 6
        private const val STAR_SIZE = 13
        private const val SORT_X = 6
        private const val SORT_Y = 18
        private const val SORT_SIZE = 7
        private const val LIST_X = 4
        private const val LIST_Y = 28
        private const val LIST_WIDTH = 79
        private const val LIST_HEIGHT = 64
        private const val OVERLAY_Z = 400f
        private const val TOOLTIP_Z = 500f
        private const val TEXT_X = 3
        private const val TEXT_Y = 2
        private const val HEADER_COLOR = 0xFFE07A
        private const val TEXT_COLOR = 0xFFFFFF
        private const val UNMIXED_X = 54
        private const val UNMIXED_COLOR = 0xFF5555
        private const val UNMIXED_MARK = "✘"
        private const val BASE_CELL_X = 24
        private const val BASE_CELL_Y = 4
        private const val BASE_CELL_SIZE = 21
        private const val ITEM_SIZE = 16
        private const val SLOT_HOVER_COLOR = 0x80FFFFFF.toInt()

        /**
         * How the sparkle list is sorted, kept while the game is open.
         */
        private var sorting = PaintSparkles.Sorting.BY_TYPE
    }

    /**
     * One row of the sparkle list: the name of a kind of ball, or a sparkle.
     */
    private sealed interface Row {
        data class Header(val group: PaintSparkles.Group) : Row
        data class Item(val sparkle: PaintSparkles.Sparkle) : Row
    }

    private val preview = PaintingPreview()
    private val list = PaintingList(LIST_X, LIST_Y, LIST_WIDTH, LIST_HEIGHT)
    private var picking = false
    private var sparkle: String? = null
    private var rows: List<Row> = emptyList()

    init {
        imageWidth = PokeBallPainterMenu.PAINTER_WIDTH
        imageHeight = PokeBallPainterMenu.INVENTORY_TOP + PaintingPreview.INVENTORY_HEIGHT
    }

    override fun init() {
        super.init()
        buildRows()
    }

    override fun renderBg(context: GuiGraphics, delta: Float, mouseX: Int, mouseY: Int) {
        PaintingPreview.blit(context, TEXTURE, leftPos, topPos, PokeBallPainterMenu.PAINTER_WIDTH, PokeBallPainterMenu.PAINTER_HEIGHT)
        PaintingPreview.renderInventory(context, leftPos, topPos)
    }

    override fun renderLabels(context: GuiGraphics, mouseX: Int, mouseY: Int) = Unit

    override fun render(context: GuiGraphics, mouseX: Int, mouseY: Int, delta: Float) {
        super.render(context, mouseX, mouseY, delta)
        val pose = context.pose()
        pose.pushPose()
        pose.translate(0f, 0f, OVERLAY_Z)
        if (picking) renderSparkleView(context, mouseX, mouseY)
        PaintingPreview.renderToggle(context, if (picking) STAR_ON else STAR, leftPos + STAR_X, topPos + STAR_Y, STAR_SIZE, STAR_SIZE,
            isOverStar(mouseX, mouseY), true)
        pose.popPose()

        if (picking) {
            pose.pushPose()
            pose.translate(0f, 0f, OVERLAY_Z)
            preview.renderSparkle(context, leftPos, topPos, PaintSparkles.byId(sparkle ?: currentSparkle()))
            preview.renderButtons(context, leftPos, topPos, mouseX, mouseY, canPaint(), rotate = false)
            pose.popPose()
        } else {
            preview.renderModel(context, leftPos, topPos, shown())
            renderUnmixed(context)
            preview.renderButtons(context, leftPos, topPos, mouseX, mouseY, canPaint())
        }
        pose.pushPose()
        pose.translate(0f, 0f, TOOLTIP_Z)
        renderTooltips(context, mouseX, mouseY)
        pose.popPose()
    }

    override fun mouseClicked(mouseX: Double, mouseY: Double, button: Int): Boolean {
        val x = mouseX.toInt()
        val y = mouseY.toInt()
        when {
            isOverStar(x, y) -> picking = !picking
            picking && isOverSort(x, y) -> {
                sorting = PaintSparkles.Sorting.entries[(sorting.ordinal + 1) % PaintSparkles.Sorting.entries.size]
                buildRows()
            }
            picking && list.mouseClicked(leftPos, topPos, x, y, rows.size) -> return true
            picking && list.isOver(leftPos, topPos, x, y) -> {
                val row = list.rowAt(leftPos, topPos, y)?.let(rows::getOrNull) as? Row.Item ?: return true
                sparkle = row.sparkle.id
            }
            preview.isOverConfirm(leftPos, topPos, x, y) -> {
                if (!canPaint()) return true
                ClientPlayNetworking.send(PokeBallPaintPayload(sparkle.orEmpty()))
            }
            picking && isOverPanel(x, y) && !isOverBase(x, y) -> return true
            !picking && preview.isOverRotate(leftPos, topPos, x, y) -> preview.rotating = !preview.rotating
            else -> return super.mouseClicked(mouseX, mouseY, button)
        }
        PaintingPreview.click()
        return true
    }

    override fun mouseDragged(mouseX: Double, mouseY: Double, button: Int, dragX: Double, dragY: Double): Boolean {
        if (picking && list.mouseDragged(topPos, mouseY.toInt(), rows.size)) return true
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY)
    }

    override fun mouseReleased(mouseX: Double, mouseY: Double, button: Int): Boolean {
        if (list.mouseReleased()) return true
        return super.mouseReleased(mouseX, mouseY, button)
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
        if (picking && list.isOver(leftPos, topPos, mouseX.toInt(), mouseY.toInt())) {
            list.scroll(-scrollY.toInt(), rows.size)
            return true
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY)
    }

    /**
     * Draws the sparkle view over the whole top panel, hiding the grid under it: the base ball in its slot (it stays
     * clickable), the list, the sort button and the dark square the flash plays in.
     */
    private fun renderSparkleView(context: GuiGraphics, mouseX: Int, mouseY: Int) {
        PaintingPreview.blit(context, SPARKLE_TEXTURE, leftPos, topPos, PokeBallPainterMenu.PAINTER_WIDTH, PokeBallPainterMenu.PAINTER_HEIGHT)
        context.blit(TEXTURE, leftPos + BASE_CELL_X, topPos + BASE_CELL_Y, BASE_CELL_X.toFloat(), BASE_CELL_Y.toFloat(),
            BASE_CELL_SIZE, BASE_CELL_SIZE, PokeBallPainterMenu.PAINTER_WIDTH, PokeBallPainterMenu.PAINTER_HEIGHT)
        val baseX = leftPos + PokeBallPainterMenu.BASE_X
        val baseY = topPos + PokeBallPainterMenu.BASE_Y
        context.renderItem(menu.base, baseX, baseY)
        context.renderItemDecorations(font, menu.base, baseX, baseY)
        if (isOverBase(mouseX, mouseY)) context.fill(baseX, baseY, baseX + ITEM_SIZE, baseY + ITEM_SIZE, SLOT_HOVER_COLOR)
        PaintingPreview.renderToggle(context, SORT, leftPos + SORT_X, topPos + SORT_Y, SORT_SIZE, SORT_SIZE, isOverSort(mouseX, mouseY), true)
        val picked = sparkle ?: currentSparkle()
        val selected = rows.indexOfFirst { (it as? Row.Item)?.sparkle?.id == picked }
        list.render(context, leftPos, topPos, mouseX, mouseY, rows.size, selected) { index, x, y, width ->
            renderRow(context, rows[index], x, y, width)
        }
    }

    private fun renderTooltips(context: GuiGraphics, mouseX: Int, mouseY: Int) {
        when {
            isOverStar(mouseX, mouseY) ->
                context.renderTooltip(font, Component.translatable("text.caraca_customs.painter.sparkle"), mouseX, mouseY)
            picking && list.isOver(leftPos, topPos, mouseX, mouseY) -> {
                val row = list.rowAt(leftPos, topPos, mouseY)?.let(rows::getOrNull) as? Row.Item ?: return
                val group = Component.translatable(row.sparkle.group.key).withStyle(ChatFormatting.GRAY)
                context.renderComponentTooltip(font, listOf(row.sparkle.name, group), mouseX, mouseY)
            }
            picking && isOverSort(mouseX, mouseY) -> context.renderComponentTooltip(font, listOf(
                Component.translatable("text.caraca_customs.painter.sort.tooltip"),
                Component.translatable(sorting.key).withStyle(ChatFormatting.YELLOW)
            ), mouseX, mouseY)
            picking && isOverBase(mouseX, mouseY) -> renderTooltip(context, mouseX, mouseY)
            picking && preview.isOverConfirm(leftPos, topPos, mouseX, mouseY) && canPaint() ->
                context.renderTooltip(font, Component.translatable("text.caraca_customs.painter.confirm"), mouseX, mouseY)
            picking && isOverPanel(mouseX, mouseY) -> Unit
            preview.isOverRotate(leftPos, topPos, mouseX, mouseY) ->
                context.renderTooltip(font, Component.translatable("text.caraca_customs.painter.rotate.tooltip"), mouseX, mouseY)
            menu.unmixedRows().isNotEmpty() && isOverUnmixedHint(mouseX, mouseY) ->
                context.renderTooltip(font, Component.translatable("text.caraca_customs.painter.unmixed"), mouseX, mouseY)
            preview.isOverConfirm(leftPos, topPos, mouseX, mouseY) && canPaint() ->
                context.renderTooltip(font, Component.translatable("text.caraca_customs.painter.confirm"), mouseX, mouseY)
            preview.isOverModel(leftPos, topPos, mouseX, mouseY) -> result().takeUnless { it.isEmpty }?.let {
                context.renderTooltip(font, it.copyWithCount(menu.count()), mouseX, mouseY)
            }
            else -> renderTooltip(context, mouseX, mouseY)
        }
    }

    /**
     * Marks the rows whose two Apricorns don't mix, which keep the painter from painting.
     */
    private fun renderUnmixed(context: GuiGraphics) {
        menu.unmixedRows().forEach { row ->
            val y = topPos + PokeBallPainterMenu.GRID_Y + row * PokeBallPainterMenu.GRID_STEP + (16 - font.lineHeight) / 2 + 1
            context.drawString(font, UNMIXED_MARK, leftPos + UNMIXED_X, y, UNMIXED_COLOR)
        }
    }

    private fun isOverUnmixedHint(mouseX: Int, mouseY: Int): Boolean =
        preview.isOverConfirm(leftPos, topPos, mouseX, mouseY) || isOverUnmixed(mouseX, mouseY)

    private fun isOverUnmixed(mouseX: Int, mouseY: Int): Boolean = menu.unmixedRows().any { row ->
        val y = topPos + PokeBallPainterMenu.GRID_Y + row * PokeBallPainterMenu.GRID_STEP
        PaintingPreview.inside(mouseX, mouseY, leftPos + UNMIXED_X, y, font.width(UNMIXED_MARK), PokeBallPainterMenu.GRID_STEP)
    }

    private fun renderRow(context: GuiGraphics, row: Row, x: Int, y: Int, width: Int) {
        val (text, color) = when (row) {
            is Row.Header -> Component.translatable(row.group.key) to HEADER_COLOR
            is Row.Item -> row.sparkle.name to TEXT_COLOR
        }
        context.drawString(font, font.substrByWidth(text, width - TEXT_X * 2).string, x + TEXT_X, y + TEXT_Y, color)
    }

    /**
     * Lists the sparkles: under the name of their kind of ball when sorted by type, alone when sorted by name.
     */
    private fun buildRows() {
        val sparkles = PaintSparkles.sorted(sorting)
        rows = if (sorting == PaintSparkles.Sorting.BY_NAME) sparkles.map(Row::Item)
        else sparkles.groupBy { it.group }.flatMap { (group, items) -> listOf(Row.Header(group)) + items.map(Row::Item) }
    }

    private fun result(): ItemStack = menu.result(sparkle)

    private fun canPaint(): Boolean = !result().isEmpty

    /**
     * The ball the preview shows: the painted one, or the base ball while nothing changes it.
     */
    private fun shown(): ItemStack = result().takeUnless { it.isEmpty } ?: menu.base

    /**
     * Sparkle the result keeps when none is picked.
     */
    private fun currentSparkle(): String? = menu.result(null).takeUnless { it.isEmpty }?.let(PaintingPreview::sparkleOf)
        ?: PaintingPreview.sparkleOf(menu.base)

    private fun isOverStar(mouseX: Int, mouseY: Int): Boolean =
        PaintingPreview.inside(mouseX, mouseY, leftPos + STAR_X, topPos + STAR_Y, STAR_SIZE, STAR_SIZE)

    private fun isOverSort(mouseX: Int, mouseY: Int): Boolean =
        PaintingPreview.inside(mouseX, mouseY, leftPos + SORT_X - 1, topPos + SORT_Y - 1, SORT_SIZE + 2, SORT_SIZE + 2)

    private fun isOverBase(mouseX: Int, mouseY: Int): Boolean =
        PaintingPreview.inside(mouseX, mouseY, leftPos + PokeBallPainterMenu.BASE_X, topPos + PokeBallPainterMenu.BASE_Y, ITEM_SIZE, ITEM_SIZE)

    private fun isOverPanel(mouseX: Int, mouseY: Int): Boolean =
        PaintingPreview.inside(mouseX, mouseY, leftPos, topPos, PokeBallPainterMenu.PAINTER_WIDTH, PokeBallPainterMenu.PAINTER_HEIGHT)
}
