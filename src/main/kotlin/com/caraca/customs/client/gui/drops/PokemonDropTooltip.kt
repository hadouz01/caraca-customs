package com.caraca.customs.client.gui.drops

import com.caraca.customs.client.gui.caracatron.CaracatronSpawnText
import com.cobblemon.mod.common.api.drop.ItemDropEntry
import com.cobblemon.mod.common.client.gui.pc.PCGUI
import com.cobblemon.mod.common.client.gui.pc.StorageWidget
import com.cobblemon.mod.common.pokemon.FormData
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.Screen
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import kotlin.math.max

/**
 * Box with every drop of the Pokémon under the mouse on the PC and the pasture screen, drawn to the right of the storage
 * panel in the same style as the Belt Conveyor's recipe boxes: the item icon, then its amount, name and chance.
 *
 * The slots hand their Pokémon to [hover] while they draw, and the box is drawn once the whole screen is done.
 *
 * @author hadouz01
 * @since 1.10.11
 */
object PokemonDropTooltip {

    private const val ITEM_SIZE = 16
    private const val ICON_GAP = 3
    private const val ROW_HEIGHT = 16
    private const val ROW_SPACING = 2
    private const val TEXT_LINE_HEIGHT = 10
    private const val MAX_WIDTH = 200
    private const val GAP = 6
    private const val FRAME = 4
    private const val PADDING = 3
    private const val TITLE_HEIGHT = 12
    private const val Z = 600f
    private const val ICON_Z = 400f
    private const val TEXT_WHITE = 0xFFFFFF
    private const val BACKGROUND = 0xCC100010.toInt()
    private const val BORDER_TOP = 0x505000FF
    private const val BORDER_BOTTOM = 0x5028007F

    private var hovered: List<ItemDropEntry> = emptyList()

    /**
     * Hooks the box into every PC screen, the pasture one included.
     */
    fun register() {
        ScreenEvents.AFTER_INIT.register { _, screen, _, _ ->
            if (screen !is PCGUI) return@register
            ScreenEvents.beforeRender(screen).register { _, _, _, _, _ -> hovered = emptyList() }
            ScreenEvents.afterRender(screen).register { _, context, _, _, _ ->
                render(context, screen)
                hovered = emptyList()
            }
        }
    }

    /**
     * Remembers the Pokémon under the mouse for the box of this frame.
     *
     * @param form Form of the Pokémon, whose drop table is used.
     */
    @JvmStatic
    fun hover(form: FormData) {
        hovered = form.drops.entries.filterIsInstance<ItemDropEntry>()
    }

    private fun render(context: GuiGraphics, screen: Screen) {
        val entries = hovered
        if (entries.isEmpty() || screen !is PCGUI) return
        val font = Minecraft.getInstance().font
        val title = Component.translatable("text.caraca_customs.pokemon_drops.title").withStyle(ChatFormatting.GRAY)
        val rows = entries.map { entry ->
            val stack = ItemStack(BuiltInRegistries.ITEM.get(entry.item))
            val text = Component.literal("${quantity(entry)}x ").withStyle(ChatFormatting.GREEN)
                .append(Component.literal(stack.hoverName.string).withStyle(ChatFormatting.WHITE))
                .append(Component.literal(" " + CaracatronSpawnText.percent(entry.percentage.toDouble())).withStyle(ChatFormatting.GRAY))
            stack to font.split(text, MAX_WIDTH - ITEM_SIZE - ICON_GAP)
        }
        val heights = rows.map { (_, lines) -> max(ROW_HEIGHT, lines.size * TEXT_LINE_HEIGHT) }
        val width = max(
            font.width(title),
            rows.maxOf { (_, lines) -> ITEM_SIZE + ICON_GAP + (lines.maxOfOrNull { font.width(it) } ?: 0) }
        )
        val height = TITLE_HEIGHT + heights.sum() + (rows.size - 1) * ROW_SPACING

        val storage = screen.storage
        var left = storage.x + StorageWidget.WIDTH + GAP + FRAME
        if (left + width + FRAME > screen.width) left = storage.x - GAP - FRAME - width
        val top = (storage.y + FRAME).coerceAtMost(screen.height - height - 2 * FRAME - FRAME).coerceAtLeast(FRAME)

        val pose = context.pose()
        pose.pushPose()
        pose.translate(0f, 0f, Z)
        background(context, left, top, width, height)
        context.drawString(font, title, left, top, TEXT_WHITE, true)
        var y = top + TITLE_HEIGHT
        rows.forEachIndexed { index, (stack, lines) ->
            pose.pushPose()
            pose.translate(0f, 0f, ICON_Z)
            context.renderFakeItem(stack, left, y + (heights[index] - ITEM_SIZE) / 2)
            pose.popPose()
            val textTop = y + (heights[index] - lines.size * TEXT_LINE_HEIGHT) / 2 + 1
            lines.forEachIndexed { line, text ->
                context.drawString(font, text, left + ITEM_SIZE + ICON_GAP, textTop + line * TEXT_LINE_HEIGHT, TEXT_WHITE, true)
            }
            y += heights[index] + ROW_SPACING
        }
        pose.popPose()
    }

    /**
     * Writes how many of an item a drop gives: its range when it has one, like `1-3`.
     */
    private fun quantity(entry: ItemDropEntry): String {
        val range = entry.quantityRange ?: return entry.quantity.toString()
        return if (range.first == range.last) range.first.toString() else "${range.first}-${range.last}"
    }

    /**
     * Vanilla's tooltip box, with a background 15% more see-through, like the Belt Conveyor's.
     */
    private fun background(context: GuiGraphics, x: Int, y: Int, width: Int, height: Int) {
        val left = x - PADDING
        val top = y - PADDING
        val boxWidth = width + 2 * PADDING
        val boxHeight = height + 2 * PADDING
        context.fill(left, top - 1, left + boxWidth, top, 0, BACKGROUND)
        context.fill(left, top + boxHeight, left + boxWidth, top + boxHeight + 1, 0, BACKGROUND)
        context.fill(left, top, left + boxWidth, top + boxHeight, 0, BACKGROUND)
        context.fill(left - 1, top, left, top + boxHeight, 0, BACKGROUND)
        context.fill(left + boxWidth, top, left + boxWidth + 1, top + boxHeight, 0, BACKGROUND)
        context.fillGradient(left, top + 1, left + 1, top + boxHeight - 1, 0, BORDER_TOP, BORDER_BOTTOM)
        context.fillGradient(left + boxWidth - 1, top + 1, left + boxWidth, top + boxHeight - 1, 0, BORDER_TOP, BORDER_BOTTOM)
        context.fill(left, top, left + boxWidth, top + 1, 0, BORDER_TOP)
        context.fill(left, top + boxHeight - 1, left + boxWidth, top + boxHeight, 0, BORDER_BOTTOM)
    }
}
