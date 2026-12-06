package com.caraca.customs.client.gui.caracatron

import com.caraca.CaracaCustoms
import com.caraca.customs.config.DynamicConfig
import com.caraca.customs.constants.CaracatronMemory
import com.caraca.customs.network.CaracatronScanSpeedPayload
import com.cobblemon.mod.common.api.gui.blitk
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.minecraft.ChatFormatting
import net.minecraft.Util
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.locale.Language
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import kotlin.math.roundToInt

/**
 * Settings panel that slides out of the Caracatron's right side, like `caracatron_frame_example_open.png`, with the
 * player's own Caracatron options: the mouse wheel lock, what it remembers when closed and the scan speed. The arrow
 * on the frame's right side opens and closes it, and the frame never moves while it does. One panel per Caracatron, shared by its
 * pages, so it stays open while switching pages.
 *
 * @author hadouz01
 * @since 1.7.11
 */
class CaracatronSidePanel {

    companion object {
        private val PANEL_FRAME: ResourceLocation = CaracaCustoms.id("textures/gui/caracatron/caracatron_frame_panel.png")
        private const val KEY = "text.caraca_customs.caracatron.panel"

        private const val BASE_WIDTH = 345
        private const val FRAME_WIDTH = 370
        private const val FRAME_HEIGHT = 207
        private const val SLIDE = FRAME_WIDTH - BASE_WIDTH

        /**
         * First column where the open frame differs from the closed one, where the panel joins the frame.
         */
        private const val JOINT_X = 337

        private const val TAB_X = 338
        private const val TAB_WIDTH = 5
        private const val TAB_HEIGHT = 15
        private const val CLOSED_ARROW_Y = 103
        private const val OPEN_ARROW_Y = 104

        /**
         * The closed frame's arrow, pointing right, row by row: `L` is its light part, `S` its shade. The open frame's
         * arrow is the same one mirrored.
         */
        private val ARROW = listOf("L..", "LL.", "LLS", "LS.", "S..")
        private const val ARROW_HOVER_LIGHT = 0xFF5E4F38.toInt()
        private const val ARROW_HOVER_SHADE = 0xFF46392A.toInt()

        private const val BUTTON_X = 348
        private const val OPTIONS_TOP = 69
        private const val OPTIONS_HEIGHT = 72
        private const val BUTTON_SIZE = 7
        private const val ICON_SIZE = 14
        private const val DIMMED_ALPHA = 0.35f

        private const val SLIDE_MILLIS = 180f
        private const val OPERATOR_LEVEL = 2

        /**
         * Options added by an addon after the panel's own, like the Pokémon chatter's.
         */
        val extensions = mutableListOf<CaracatronPanelOption>()
    }

    /**
     * The panel's options, top to bottom.
     */
    private enum class Option(val key: String) {
        WHEEL_LOCK("wheel_lock"),
        MEMORY("memory"),
        SCAN_SPEED("scan_speed")
    }

    /**
     * Whether the panel is open, or opening.
     */
    var isOpen: Boolean = false
        private set

    private var progress = 0.0f
    private var lastFrame = Util.getMillis()

    /**
     * Draws the panel over the closed frame: whole while open, sliding out from behind the frame's right edge while it
     * opens or closes. Nothing is drawn while closed, the closed frame already has the tab.
     *
     * @param context Current GUI graphics.
     * @param originX Caracatron's left edge on screen.
     * @param originY Caracatron's top edge on screen.
     * @param mouseX Mouse x relative to the Caracatron.
     * @param mouseY Mouse y relative to the Caracatron.
     */
    fun render(context: GuiGraphics, originX: Int, originY: Int, mouseX: Double, mouseY: Double) {
        advance()
        if (progress >= 1.0f) {
            frame(context, originX + JOINT_X, originY)
            renderOptions(context, originX, originY, mouseX, mouseY)
        } else if (progress > 0.0f) {
            val offset = ((1.0f - eased()) * SLIDE).roundToInt()
            context.enableScissor(originX + BASE_WIDTH, originY, originX + FRAME_WIDTH, originY + FRAME_HEIGHT)
            frame(context, originX + JOINT_X - offset, originY)
            renderOptions(context, originX - offset, originY, Double.NaN, Double.NaN)
            context.disableScissor()
        }

        if (isOverTab(mouseX, mouseY)) renderHoveredArrow(context, originX, originY)
    }

    /**
     * Draws the tab's arrow again in darker colors, over the frame's own, while the mouse is on the tab.
     */
    private fun renderHoveredArrow(context: GuiGraphics, originX: Int, originY: Int) {
        val open = progress >= 1.0f
        val top = originY + arrowY()
        ARROW.forEachIndexed { row, pixels ->
            val shown = if (open) pixels.reversed() else pixels
            shown.forEachIndexed { column, pixel ->
                if (pixel == '.') return@forEachIndexed
                val x = originX + TAB_X + column
                context.fill(x, top + row, x + 1, top + row + 1, if (pixel == 'L') ARROW_HOVER_LIGHT else ARROW_HOVER_SHADE)
            }
        }
    }

    /**
     * Tooltip of the tab or option under the mouse.
     *
     * @param mouseX Mouse x relative to the Caracatron.
     * @param mouseY Mouse y relative to the Caracatron.
     * @return The tooltip lines, or `null` when the mouse isn't over any.
     */
    fun tooltip(mouseX: Double, mouseY: Double): List<Component>? {
        if (isOverTab(mouseX, mouseY)) return listOf(Component.translatable(if (isOpen) "$KEY.close" else "$KEY.open"))
        val index = optionAt(mouseX, mouseY) ?: return null
        val extension = extensionAt(index)
        val key = extension?.key ?: Option.entries[index].key
        val lines = mutableListOf<Component>(Component.translatable("$KEY.$key").withStyle(ChatFormatting.BOLD))
        lines += Component.translatable("$KEY.state", (extension?.state() ?: stateOf(Option.entries[index])).copy().withStyle(ChatFormatting.YELLOW))
        lines += explanationOf(key).map { Component.literal("• ").append(it).withStyle(ChatFormatting.GRAY) }
        if (extension == null && Option.entries[index] == Option.SCAN_SPEED && !canChangeScanSpeed()) {
            lines += Component.translatable("$KEY.scan_speed.denied").withStyle(ChatFormatting.RED)
        }
        return lines
    }

    /**
     * Handles a left click on the tab or an option.
     *
     * @param mouseX Mouse x relative to the Caracatron.
     * @param mouseY Mouse y relative to the Caracatron.
     * @return Whether the click was used.
     */
    fun mouseClicked(mouseX: Double, mouseY: Double): Boolean {
        if (isOverTab(mouseX, mouseY)) {
            isOpen = !isOpen
            CaracatronPages.playClick()
            return true
        }
        val index = optionAt(mouseX, mouseY) ?: return false
        val changed = extensionAt(index)?.click() ?: change(Option.entries[index])
        if (changed) CaracatronPages.playClick()
        return true
    }

    private fun advance() {
        val now = Util.getMillis()
        val step = (now - lastFrame) / SLIDE_MILLIS
        lastFrame = now
        progress = (progress + if (isOpen) step else -step).coerceIn(0.0f, 1.0f)
    }

    /**
     * Progress with a soft start and end, so the panel doesn't slide at a constant speed.
     */
    private fun eased(): Float = progress * progress * (3.0f - 2.0f * progress)

    private fun frame(context: GuiGraphics, x: Int, y: Int) {
        blitk(
            matrixStack = context.pose(),
            texture = PANEL_FRAME,
            x = x,
            y = y,
            width = FRAME_WIDTH - JOINT_X,
            height = FRAME_HEIGHT,
            uOffset = JOINT_X,
            vOffset = 0,
            textureWidth = FRAME_WIDTH,
            textureHeight = FRAME_HEIGHT
        )
    }

    /**
     * Draws every option's icon at half size, dimmed while it's off or can't be changed, with a hover box under the
     * mouse.
     */
    private fun renderOptions(context: GuiGraphics, originX: Int, originY: Int, mouseX: Double, mouseY: Double) {
        val hovered = optionAt(mouseX, mouseY)
        for (index in 0 until optionCount()) {
            val extension = extensionAt(index)
            val x = originX + BUTTON_X
            val y = originY + buttonY(index)
            if (index == hovered) context.fill(x - 1, y - 1, x + BUTTON_SIZE + 1, y + BUTTON_SIZE + 1, CaracatronDrawer.HOVER_COLOR)
            val pose = context.pose()
            pose.pushPose()
            pose.translate(x.toFloat(), y.toFloat(), 0.0f)
            pose.scale(0.5f, 0.5f, 1.0f)
            blitk(
                matrixStack = pose,
                texture = extension?.icon() ?: CaracatronColors.icon("panel/${iconOf(Option.entries[index])}"),
                x = 0,
                y = 0,
                width = ICON_SIZE,
                height = ICON_SIZE,
                alpha = if (extension?.isLit() ?: isLit(Option.entries[index])) 1.0f else DIMMED_ALPHA
            )
            pose.popPose()
        }
    }

    private fun iconOf(option: Option): String = when (option) {
        Option.WHEEL_LOCK -> if (CaracatronState.wheelLocked) "wheel_locked" else "wheel_unlocked"
        Option.MEMORY -> when (DynamicConfig.data.caracatronMemory) {
            CaracatronMemory.NEVER -> "memory_never"
            CaracatronMemory.PAGE -> "memory_page"
            CaracatronMemory.PAGE_AND_SEARCH -> "memory_search"
        }
        Option.SCAN_SPEED -> "scan_${DynamicConfig.data.caracatronScanSpeed}"
    }

    private fun isLit(option: Option): Boolean = when (option) {
        Option.WHEEL_LOCK -> CaracatronState.wheelLocked
        Option.MEMORY -> true
        Option.SCAN_SPEED -> canChangeScanSpeed()
    }

    /**
     * Changes an option: the locks turn on and off, the memory and the scan speed go to their next value.
     *
     * @return Whether anything changed.
     */
    private fun change(option: Option): Boolean {
        when (option) {
            Option.WHEEL_LOCK -> CaracatronState.wheelLocked = !CaracatronState.wheelLocked
            Option.MEMORY -> {
                val values = CaracatronMemory.entries
                DynamicConfig.data.caracatronMemory = values[(DynamicConfig.data.caracatronMemory.ordinal + 1) % values.size]
                DynamicConfig.savePersonalChoices()
            }
            Option.SCAN_SPEED -> {
                if (!canChangeScanSpeed() || !ClientPlayNetworking.canSend(CaracatronScanSpeedPayload.TYPE)) return false
                val speed = DynamicConfig.data.caracatronScanSpeed % DynamicConfig.MAX_CARACATRON_SCAN_SPEED + 1
                ClientPlayNetworking.send(CaracatronScanSpeedPayload(speed))
            }
        }
        return true
    }

    private fun stateOf(option: Option): Component = when (option) {
        Option.WHEEL_LOCK -> onOff(CaracatronState.wheelLocked)
        Option.MEMORY -> Component.translatable("option.caraca_customs.caracatron_memory.${DynamicConfig.data.caracatronMemory.name.lowercase()}")
        Option.SCAN_SPEED -> Component.literal("${DynamicConfig.data.caracatronScanSpeed}x")
    }

    private fun explanationOf(key: String): List<Component> {
        return generateSequence(1) { it + 1 }
            .map { "$KEY.$key.$it" }
            .takeWhile(Language.getInstance()::has)
            .map<String, Component> { Component.translatable(it) }
            .toList()
    }

    private fun onOff(on: Boolean): Component = Component.translatable(if (on) "$KEY.on" else "$KEY.off")

    /**
     * Whether this player can change the scan speed, the server's setting: the singleplayer host or an operator.
     */
    private fun canChangeScanSpeed(): Boolean {
        val minecraft = Minecraft.getInstance()
        return minecraft.singleplayerServer != null || minecraft.player?.hasPermissions(OPERATOR_LEVEL) == true
    }

    /**
     * Top of the tab's arrow, one pixel lower on the open frame.
     */
    private fun arrowY(): Int = if (progress >= 1.0f) OPEN_ARROW_Y else CLOSED_ARROW_Y

    /**
     * Whether the mouse is on the tab, around the arrow on the frame's left joint. The open frame has it in the same
     * place as the closed one.
     */
    private fun isOverTab(mouseX: Double, mouseY: Double): Boolean {
        if (progress > 0.0f && progress < 1.0f) return false
        val top = arrowY() + ARROW.size / 2 - TAB_HEIGHT / 2
        return mouseX >= TAB_X && mouseX < TAB_X + TAB_WIDTH && mouseY >= top && mouseY < top + TAB_HEIGHT
    }

    private fun optionAt(mouseX: Double, mouseY: Double): Int? {
        if (progress < 1.0f || mouseX.isNaN()) return null
        if (mouseX < BUTTON_X - 1 || mouseX >= BUTTON_X + BUTTON_SIZE + 1) return null
        return (0 until optionCount()).firstOrNull { index ->
            val y = buttonY(index)
            mouseY >= y - 1 && mouseY < y + BUTTON_SIZE + 1
        }
    }

    private fun optionCount(): Int = Option.entries.size + extensions.size

    private fun extensionAt(index: Int): CaracatronPanelOption? = extensions.getOrNull(index - Option.entries.size)

    /**
     * Top of an option's icon, spread evenly over the panel's green box (equal gaps above, between and below), so
     * options added by addons squeeze the others closer together.
     */
    private fun buttonY(index: Int): Int {
        val count = optionCount()
        val gap = (OPTIONS_HEIGHT - count * BUTTON_SIZE) / (count + 1f)
        return OPTIONS_TOP + Math.round(gap * (index + 1) + index * BUTTON_SIZE)
    }
}

/**
 * An option an addon adds to the Caracatron's side panel, under the panel's own. Its name and explanation come from
 * `text.caraca_customs.caracatron.panel.<key>` and `.<key>.1`, `.2`... like the panel's own options.
 *
 * @author hadouz01
 * @since 1.8.0
 */
interface CaracatronPanelOption {

    /**
     * Key of its texts.
     */
    val key: String

    /**
     * Icon, a 14 × 14 texture drawn at half size.
     */
    fun icon(): ResourceLocation

    /**
     * Whether the icon is lit, or dimmed.
     */
    fun isLit(): Boolean

    /**
     * What it's set to now, shown in the tooltip.
     */
    fun state(): Component

    /**
     * Changes it when clicked.
     *
     * @return Whether anything changed.
     */
    fun click(): Boolean
}
