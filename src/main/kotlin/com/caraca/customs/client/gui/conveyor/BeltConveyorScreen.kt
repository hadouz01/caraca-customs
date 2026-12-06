package com.caraca.customs.client.gui.conveyor

import com.caraca.CaracaCustoms
import com.caraca.customs.client.gui.painting.PaintingPreview
import com.caraca.customs.conveyor.BeltConveyorBalls
import com.caraca.customs.conveyor.BeltConveyorBlockEntity
import com.caraca.customs.conveyor.BeltConveyorMenu
import com.caraca.customs.conveyor.BeltConveyorMisc
import com.caraca.customs.painting.PokeBallPainterMenu
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.CraftingRecipe
import kotlin.math.ceil
import kotlin.math.max

/**
 * Screen of the Belt Conveyor, after `belt_interface_pokeball_select.png` at Minecraft's own scale: two tabs, Poké Ball
 * and Misc, over a scrolling grid with a slot for every ball ([BeltConveyorBalls]) or, on the Misc tab, for every other
 * thing it can make ([BeltConveyorMisc]), picked ones bright and the others under a dark filter, and the Continuous and
 * Intermittent buttons, the one in use pressed. The panel picture is only the frame: the tabs, grid, scroll bar and
 * buttons are drawn here. The tab in use is raised and the other one sits a little lower.
 *
 * @param menu The conveyor's menu.
 * @param inventory Player's inventory.
 * @param title Screen title.
 *
 * @author hadouz01
 * @since 1.10.10
 */
class BeltConveyorScreen(menu: BeltConveyorMenu, inventory: Inventory, title: Component) :
    AbstractContainerScreen<BeltConveyorMenu>(menu, inventory, title) {

    /**
     * The tabs, from the screen's left: where each starts and how wide it is.
     */
    private enum class Tab(val key: String, val left: Int, val width: Int) {
        BALLS("balls", 38, 50),
        MISC("misc", 88, 51)
    }

    companion object {
        private val TEXTURE = CaracaCustoms.id("textures/gui/belt_conveyor/conveyor.png")

        private const val TEXTURE_WIDTH = 176
        private const val TEXTURE_HEIGHT = 103
        private const val TAB_STRIP = 7
        private const val TAB_TEXT_ON = 0xFFFFFF
        private const val TAB_TEXT_OFF = 0x00575C
        private const val TAB_HIGHLIGHT_ON = 0xFF00EEEC.toInt()
        private const val TAB_HIGHLIGHT_OFF = 0xFF00D5D1.toInt()
        private const val TAB_BODY_ON = 0xFF00D8E1.toInt()
        private const val TAB_BODY_OFF = 0xFF00B3C1.toInt()
        private const val TAB_EDGE = 0xFF00B1CA.toInt()
        private const val TAB_DIVIDER = 0xFF0093A9.toInt()
        private const val TAB_LEFT_EDGE = 0xFF00EEEC.toInt()

        private const val VIEW_X = 6
        private const val VIEW_Y = 5
        private const val VIEW_WIDTH = 152
        private const val VIEW_HEIGHT = 78
        private const val COLUMNS = 7
        private const val CELL = 20
        private const val PITCH = 21
        private const val GRID_X = 8
        private const val GRID_Y = 6
        private const val ITEM_OFFSET = 2
        private const val ITEM_SIZE = 16
        private const val SCROLL_STEP = 21

        private const val BAR_X = 161
        private const val BAR_Y = 5
        private const val BAR_WIDTH = 11
        private const val BAR_HEIGHT = 78
        private const val BAR_PADDING = 1
        private const val MIN_THUMB = 12

        private const val SELECT_X = 159
        private const val SELECT_Y = 83
        private const val SELECT_WIDTH = 15
        private const val SELECT_HEIGHT = 12
        private const val BUTTON_Y = 84
        private const val BUTTON_HEIGHT = 11
        private const val CONTINUOUS_X = 12
        private const val INTERMITTENT_X = 85
        private const val BUTTON_WIDTH = 66

        private const val PICKED_BORDER = 0xFF00CFE4.toInt()
        private const val IDLE_BORDER = 0xFF3A5E62.toInt()
        private const val PICKED_BACKGROUND = 0xFF00366F.toInt()
        private const val IDLE_BACKGROUND = 0xFF001937.toInt()
        private const val FILTER = 0xB8001937.toInt()
        private const val FILTER_Z = 200f
        private const val TRACK = 0xFF007EAA.toInt()
        private const val TRACK_EDGE = 0xFF0099C1.toInt()
        private const val THUMB = 0xFFFCFCFC.toInt()
        private const val BUTTON = 0xFF00BAD4.toInt()
        private const val BUTTON_PRESSED = 0xFF007EAA.toInt()
        private const val BUTTON_LIGHT = 0xFF00DBE8.toInt()
        private const val BUTTON_DARK = 0xFF004B83.toInt()
        private const val TEXT_IDLE = 0x004B83
        private const val TEXT_PRESSED = 0x90D8E8
        private const val TOOLTIP_Z = 500f
        private const val INGREDIENT_NAMES = 3
        private const val TOOLTIP_SPACING = 2
        private const val ICON_Z = 400f
        private const val RECIPE_Z = 600f
        private const val RECIPE_GAP = 2
        private const val TOOLTIP_FRAME = 4
        private const val INGREDIENT_HEIGHT = 16
        private const val INGREDIENT_SPACING = 2
        private const val MAX_TOOLTIP_WIDTH = 200
        private const val TEXT_LINE_HEIGHT = 10
        private const val TOOLTIP_PADDING = 3
        private const val TOOLTIP_BACKGROUND = 0xCC100010.toInt()
        private const val TOOLTIP_BORDER_TOP = 0x505000FF
        private const val TOOLTIP_BORDER_BOTTOM = 0x5028007F
        private const val ICON_GAP = 3
        private const val ICON_CYCLE_MS = 1000L
        private const val TEXT_WHITE = 0xFFFFFF
    }

    private var tab = Tab.BALLS
    private var scroll = 0
    private var dragging = false
    private var dragOffset = 0

    init {
        imageWidth = PokeBallPainterMenu.PAINTER_WIDTH
        imageHeight = PokeBallPainterMenu.INVENTORY_TOP + PaintingPreview.INVENTORY_HEIGHT
    }

    private val entries get() = if (tab == Tab.BALLS) BeltConveyorBalls.all() else BeltConveyorMisc.ITEMS
    private val offset get() = if (tab == Tab.BALLS) 0 else BeltConveyorBalls.all().size
    private val rows get() = ceil(entries.size / COLUMNS.toDouble()).toInt()
    private val maxScroll get() = max(0, rows * PITCH - 1 - VIEW_HEIGHT + GRID_Y - VIEW_Y)

    override fun renderBg(context: GuiGraphics, delta: Float, mouseX: Int, mouseY: Int) {
        PaintingPreview.blit(context, TEXTURE, leftPos, topPos - TAB_STRIP, TEXTURE_WIDTH, TEXTURE_HEIGHT)
        PaintingPreview.renderInventory(context, leftPos, topPos)
    }

    override fun renderLabels(context: GuiGraphics, mouseX: Int, mouseY: Int) = Unit

    override fun render(context: GuiGraphics, mouseX: Int, mouseY: Int, delta: Float) {
        super.render(context, mouseX, mouseY, delta)
        scroll = scroll.coerceIn(0, maxScroll)
        renderTabs(context)
        renderGrid(context)
        renderBar(context)
        renderButton(context, CONTINUOUS_X, "continuous", !menu.intermittent)
        renderButton(context, INTERMITTENT_X, "intermittent", menu.intermittent)
        val pose = context.pose()
        pose.pushPose()
        pose.translate(0f, 0f, TOOLTIP_Z)
        renderTooltips(context, mouseX, mouseY)
        pose.popPose()
    }

    private fun renderTabs(context: GuiGraphics) {
        Tab.entries.forEach { renderTab(context, it, it == tab) }
        context.fill(leftPos + Tab.MISC.left, topPos - TAB_STRIP + 1, leftPos + Tab.MISC.left + 1, topPos + 1, TAB_DIVIDER)
    }

    private fun renderTab(context: GuiGraphics, which: Tab, raised: Boolean) {
        val left = leftPos + which.left
        val right = left + which.width
        val top = topPos - TAB_STRIP + if (raised) 0 else 1
        val bottom = topPos + 1
        val last = which == Tab.MISC
        val bodyLeft = left + 1
        val bodyRight = if (last) right - 1 else right
        context.fill(bodyLeft, top, bodyRight, top + 1, if (raised) TAB_HIGHLIGHT_ON else TAB_HIGHLIGHT_OFF)
        context.fill(bodyLeft, top + 1, bodyRight, bottom, if (raised) TAB_BODY_ON else TAB_BODY_OFF)
        if (last) {
            context.fill(bodyRight - 1, top, bodyRight, top + 1, TAB_EDGE)
            context.fill(bodyRight, top + 1, bodyRight + 1, bottom, TAB_EDGE)
        } else {
            context.fill(left, top + 1, left + 1, bottom, TAB_LEFT_EDGE)
        }
        val name = Component.translatable("gui.caraca_customs.belt_conveyor.tab.${which.key}")
        val textX = bodyLeft + (bodyRight - bodyLeft - font.width(name)) / 2
        context.drawString(font, name, textX, top + 1, if (raised) TAB_TEXT_ON else TAB_TEXT_OFF, false)
    }

    private fun renderGrid(context: GuiGraphics) {
        context.enableScissor(leftPos + VIEW_X, topPos + VIEW_Y, leftPos + VIEW_X + VIEW_WIDTH, topPos + VIEW_Y + VIEW_HEIGHT)
        val shown = entries
        for (index in shown.indices) {
            val x = leftPos + cellX(index)
            val y = topPos + cellY(index)
            if (y + CELL < topPos + VIEW_Y || y > topPos + VIEW_Y + VIEW_HEIGHT) continue
            val picked = menu.isPicked(offset + index)
            context.fill(x, y, x + CELL, y + CELL, if (picked) PICKED_BORDER else IDLE_BORDER)
            context.fill(x + 1, y + 1, x + CELL - 1, y + CELL - 1, if (picked) PICKED_BACKGROUND else IDLE_BACKGROUND)
            context.renderFakeItem(ItemStack(shown[index]), x + ITEM_OFFSET, y + ITEM_OFFSET)
            if (!picked) {
                val pose = context.pose()
                pose.pushPose()
                pose.translate(0f, 0f, FILTER_Z)
                context.fill(x + 1, y + 1, x + CELL - 1, y + CELL - 1, FILTER)
                pose.popPose()
            }
        }
        context.disableScissor()
    }

    private fun renderBar(context: GuiGraphics) {
        val x = leftPos + BAR_X
        val y = topPos + BAR_Y
        context.fill(x, y, x + BAR_WIDTH, y + BAR_HEIGHT, TRACK_EDGE)
        context.fill(x + 1, y + 1, x + BAR_WIDTH - 1, y + BAR_HEIGHT - 1, TRACK)
        val thumbY = thumbTop()
        context.fill(x + 1, y + thumbY, x + BAR_WIDTH - 1, y + thumbY + thumbHeight(), THUMB)
    }

    private fun renderButton(context: GuiGraphics, x: Int, key: String, pressed: Boolean) {
        val left = leftPos + x
        val top = topPos + BUTTON_Y
        val right = left + BUTTON_WIDTH
        val bottom = top + BUTTON_HEIGHT
        context.fill(left, top, right, bottom, if (pressed) BUTTON_DARK else BUTTON_LIGHT)
        context.fill(left + 1, top + 1, right, bottom, if (pressed) BUTTON_LIGHT else BUTTON_DARK)
        context.fill(left + 1, top + 1, right - 1, bottom - 1, if (pressed) BUTTON_PRESSED else BUTTON)
        val name = Component.translatable("gui.caraca_customs.belt_conveyor.$key")
        val textY = top + (BUTTON_HEIGHT - font.lineHeight) / 2 + 1 + if (pressed) 1 else 0
        context.drawString(font, name, left + (BUTTON_WIDTH - font.width(name)) / 2, textY, if (pressed) TEXT_PRESSED else TEXT_IDLE, false)
    }

    private fun renderTooltips(context: GuiGraphics, mouseX: Int, mouseY: Int) {
        ballAt(mouseX, mouseY)?.let { index ->
            val item = entries[index]
            val lines = mutableListOf(ItemStack(item).hoverName)
            val miscs = BeltConveyorMisc.entriesOf(item)
            if (miscs.isNotEmpty()) {
                context.renderTooltip(font, lines, java.util.Optional.empty(), mouseX, mouseY)
                renderRecipes(context, miscs.map { entry -> entry.needs.map(::miscIngredient) })
                return
            }
            val level = Minecraft.getInstance().level
            val recipes = level?.let { BeltConveyorBlockEntity.recipesFor(it, item) }.orEmpty()
            if (level != null && recipes.isEmpty()) {
                lines.add(Component.translatable("gui.caraca_customs.belt_conveyor.no_recipe").withStyle(ChatFormatting.GRAY))
            }
            context.renderTooltip(font, lines, java.util.Optional.empty(), mouseX, mouseY)
            renderRecipes(context, recipes.sortedByDescending { holder -> holder.value.ingredients.count { !it.isEmpty } }.map { ingredientsOf(it.value) }.distinctBy { list -> list.map { it.text.string } })
            return
        }
        if (overSelect(mouseX, mouseY)) {
            val name = if (allPicked()) "deselect_all" else "select_all"
            context.renderTooltip(font, Component.translatable("gui.caraca_customs.belt_conveyor.$name"), mouseX, mouseY)
            return
        }
        val key = when {
            overButton(mouseX, mouseY, CONTINUOUS_X) -> "continuous"
            overButton(mouseX, mouseY, INTERMITTENT_X) -> "intermittent"
            else -> return
        }
        val lines = mutableListOf<Component>()
        var line = 0
        while (true) {
            val translation = "gui.caraca_customs.belt_conveyor.$key.tooltip.$line"
            if (!net.minecraft.client.resources.language.I18n.exists(translation)) break
            lines.add(Component.translatable(translation).withStyle(ChatFormatting.GRAY))
            line++
        }
        context.renderComponentTooltip(font, lines, mouseX, mouseY)
    }

    private class Ingredient(val stacks: List<ItemStack>, val text: Component)

    private fun miscIngredient(need: BeltConveyorMisc.Need): Ingredient {
        val stacks = need.items.map { ItemStack(it) }
        return Ingredient(
            stacks,
            Component.literal("${need.count}x ").withStyle(ChatFormatting.GREEN)
                .append(Component.literal(stacks.joinToString(" / ") { it.hoverName.string }).withStyle(ChatFormatting.WHITE))
        )
    }

    private fun ingredientsOf(recipe: CraftingRecipe): List<Ingredient> {
        val counts = LinkedHashMap<List<String>, Pair<List<ItemStack>, Int>>()
        for (ingredient in recipe.ingredients) {
            if (ingredient.isEmpty) continue
            val stacks = ingredient.items.toList()
            val key = stacks.map { BuiltInRegistries.ITEM.getKey(it.item).toString() }
            counts[key] = stacks to ((counts[key]?.second ?: 0) + 1)
        }
        val ordered = counts.entries.sortedBy { entry -> if (entry.key.all { it.endsWith("_apricorn") }) 0 else 1 }
        return ordered.map { (_, value) ->
            val stacks = value.first
            val foods = stacks.size > 1 && stacks.count { it.has(DataComponents.FOOD) } * 2 > stacks.size
            val name = if (foods) Component.translatable("gui.caraca_customs.belt_conveyor.foods").string
            else stacks.take(INGREDIENT_NAMES).joinToString(" / ") { it.hoverName.string } + if (stacks.size > INGREDIENT_NAMES) " /..." else ""
            Ingredient(stacks, Component.literal("${value.second}x ").withStyle(ChatFormatting.GREEN)
                .append(Component.literal(name).withStyle(ChatFormatting.WHITE)))
        }
    }

    /**
     * Vanilla's tooltip box, with a background 15% more see-through.
     */
    private fun renderTooltipBackground(context: GuiGraphics, x: Int, y: Int, width: Int, height: Int) {
        val left = x - TOOLTIP_PADDING
        val top = y - TOOLTIP_PADDING
        val boxWidth = width + 2 * TOOLTIP_PADDING
        val boxHeight = height + 2 * TOOLTIP_PADDING
        context.fill(left, top - 1, left + boxWidth, top, 0, TOOLTIP_BACKGROUND)
        context.fill(left, top + boxHeight, left + boxWidth, top + boxHeight + 1, 0, TOOLTIP_BACKGROUND)
        context.fill(left, top, left + boxWidth, top + boxHeight, 0, TOOLTIP_BACKGROUND)
        context.fill(left - 1, top, left, top + boxHeight, 0, TOOLTIP_BACKGROUND)
        context.fill(left + boxWidth, top, left + boxWidth + 1, top + boxHeight, 0, TOOLTIP_BACKGROUND)
        context.fillGradient(left, top + 1, left + 1, top + boxHeight - 1, 0, TOOLTIP_BORDER_TOP, TOOLTIP_BORDER_BOTTOM)
        context.fillGradient(left + boxWidth - 1, top + 1, left + boxWidth, top + boxHeight - 1, 0, TOOLTIP_BORDER_TOP, TOOLTIP_BORDER_BOTTOM)
        context.fill(left, top, left + boxWidth, top + 1, 0, TOOLTIP_BORDER_TOP)
        context.fill(left, top + boxHeight - 1, left + boxWidth, top + boxHeight, 0, TOOLTIP_BORDER_BOTTOM)
    }

    private fun renderRecipes(context: GuiGraphics, recipes: List<List<Ingredient>>) {
        var top = topPos
        for (ingredients in recipes) {
            if (ingredients.isEmpty()) continue
            val wrapped = ingredients.map { font.split(it.text, MAX_TOOLTIP_WIDTH - ITEM_SIZE - ICON_GAP) }
            val rows = wrapped.map { max(INGREDIENT_HEIGHT, it.size * TEXT_LINE_HEIGHT) }
            val width = wrapped.maxOf { lines -> ITEM_SIZE + ICON_GAP + (lines.maxOfOrNull { font.width(it) } ?: 0) }
            val height = rows.sum() + (ingredients.size - 1) * INGREDIENT_SPACING
            var left = leftPos + imageWidth + RECIPE_GAP + TOOLTIP_FRAME
            if (left + width + TOOLTIP_FRAME > this.width) left = leftPos - RECIPE_GAP - TOOLTIP_FRAME - width
            val pose = context.pose()
            pose.pushPose()
            pose.translate(0f, 0f, RECIPE_Z)
            renderTooltipBackground(context, left, top + TOOLTIP_FRAME, width, height)
            var y = top + TOOLTIP_FRAME
            ingredients.forEachIndexed { index, ingredient ->
                val stack = ingredient.stacks.getOrNull((System.currentTimeMillis() / ICON_CYCLE_MS % ingredient.stacks.size).toInt()) ?: ItemStack.EMPTY
                pose.pushPose()
                pose.translate(0f, 0f, ICON_Z)
                context.renderFakeItem(stack, left, y + (rows[index] - ITEM_SIZE) / 2)
                pose.popPose()
                val textTop = y + (rows[index] - wrapped[index].size * TEXT_LINE_HEIGHT) / 2 + 1
                wrapped[index].forEachIndexed { line, text ->
                    context.drawString(font, text, left + ITEM_SIZE + ICON_GAP, textTop + line * TEXT_LINE_HEIGHT, TEXT_WHITE, true)
                }
                y += rows[index] + INGREDIENT_SPACING
            }
            pose.popPose()
            top += height + 2 * TOOLTIP_FRAME + TOOLTIP_SPACING
        }
    }

    private fun cellX(index: Int): Int = GRID_X + (index % COLUMNS) * PITCH

    private fun cellY(index: Int): Int = GRID_Y + (index / COLUMNS) * PITCH - scroll

    private fun ballAt(mouseX: Int, mouseY: Int): Int? {
        val x = mouseX - leftPos
        val y = mouseY - topPos
        if (x < VIEW_X || x >= VIEW_X + VIEW_WIDTH || y < VIEW_Y || y >= VIEW_Y + VIEW_HEIGHT) return null
        val column = (x - GRID_X) / PITCH
        val rowY = y - GRID_Y + scroll
        if (x < GRID_X || rowY < 0 || column >= COLUMNS || (x - GRID_X) % PITCH >= CELL || rowY % PITCH >= CELL) return null
        return (rowY / PITCH * COLUMNS + column).takeIf { it < entries.size }
    }

    private fun tabAt(mouseX: Double, mouseY: Double): Tab? {
        val x = mouseX - leftPos
        val y = mouseY - topPos
        if (y < -TAB_STRIP || y > 0) return null
        return Tab.entries.firstOrNull { x >= it.left && x < it.left + it.width }
    }

    private fun overButton(mouseX: Int, mouseY: Int, x: Int): Boolean {
        val localX = mouseX - leftPos
        val localY = mouseY - topPos
        return localX in x until x + BUTTON_WIDTH && localY in BUTTON_Y until BUTTON_Y + BUTTON_HEIGHT
    }

    private fun overSelect(mouseX: Int, mouseY: Int): Boolean {
        val localX = mouseX - leftPos
        val localY = mouseY - topPos
        return localX in SELECT_X until SELECT_X + SELECT_WIDTH && localY in SELECT_Y until SELECT_Y + SELECT_HEIGHT
    }

    private fun allPicked(): Boolean = entries.indices.all { menu.isPicked(offset + it) }

    private fun thumbHeight(): Int {
        val track = BAR_HEIGHT - 2 * BAR_PADDING
        if (maxScroll == 0) return track
        return max(MIN_THUMB, track * VIEW_HEIGHT / (VIEW_HEIGHT + maxScroll))
    }

    private fun thumbTop(): Int {
        val free = BAR_HEIGHT - 2 * BAR_PADDING - thumbHeight()
        return BAR_PADDING + if (maxScroll == 0) 0 else free * scroll / maxScroll
    }

    private fun overBar(mouseX: Double, mouseY: Double): Boolean {
        val x = mouseX - leftPos
        val y = mouseY - topPos
        return x >= BAR_X && x < BAR_X + BAR_WIDTH && y >= BAR_Y && y < BAR_Y + BAR_HEIGHT
    }

    private fun dragTo(mouseY: Double) {
        val free = BAR_HEIGHT - 2 * BAR_PADDING - thumbHeight()
        if (free <= 0) return
        val top = mouseY - topPos - BAR_Y - dragOffset - BAR_PADDING
        scroll = (top / free * maxScroll).toInt().coerceIn(0, maxScroll)
    }

    private fun click(id: Int) {
        Minecraft.getInstance().gameMode?.handleInventoryButtonClick(menu.containerId, id)
        Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f))
    }

    override fun mouseClicked(mouseX: Double, mouseY: Double, button: Int): Boolean {
        if (button == 0) {
            tabAt(mouseX, mouseY)?.let { clicked ->
                if (clicked != tab) {
                    tab = clicked
                    scroll = 0
                    Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f))
                }
                return true
            }
            ballAt(mouseX.toInt(), mouseY.toInt())?.let { click(offset + it); return true }
            if (overButton(mouseX.toInt(), mouseY.toInt(), CONTINUOUS_X)) { click(BeltConveyorMenu.CONTINUOUS); return true }
            if (overButton(mouseX.toInt(), mouseY.toInt(), INTERMITTENT_X)) { click(BeltConveyorMenu.INTERMITTENT); return true }
            if (overSelect(mouseX.toInt(), mouseY.toInt())) {
                click(if (tab == Tab.BALLS) BeltConveyorMenu.SELECT_BALLS else BeltConveyorMenu.SELECT_MISC)
                return true
            }
            if (overBar(mouseX, mouseY)) {
                val thumb = topPos + BAR_Y + thumbTop()
                dragOffset = if (mouseY >= thumb && mouseY < thumb + thumbHeight()) (mouseY - thumb).toInt() else thumbHeight() / 2
                dragging = true
                dragTo(mouseY)
                return true
            }
        }
        return super.mouseClicked(mouseX, mouseY, button)
    }

    override fun mouseDragged(mouseX: Double, mouseY: Double, button: Int, dragX: Double, dragY: Double): Boolean {
        if (dragging) {
            dragTo(mouseY)
            return true
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY)
    }

    override fun mouseReleased(mouseX: Double, mouseY: Double, button: Int): Boolean {
        dragging = false
        return super.mouseReleased(mouseX, mouseY, button)
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
        val x = mouseX - leftPos
        val y = mouseY - topPos
        if (x < 0 || x > BAR_X + BAR_WIDTH || y < 0 || y > PokeBallPainterMenu.PAINTER_HEIGHT) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY)
        scroll = (scroll - scrollY.toInt() * SCROLL_STEP).coerceIn(0, maxScroll)
        return true
    }
}
