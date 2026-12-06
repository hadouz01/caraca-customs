package com.caraca.customs.client.gui

import com.caraca.customs.config.ModConflicts
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.AlertScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component
import net.minecraft.util.FormattedCharSequence

/**
 * Asks the player, once the title screen opens, which mod keeps each mechanic that Caraca Customs and other installed
 * mods both do ([ModConflicts]): one row of buttons per mechanic, Caraca Customs first, with a line saying what the pick
 * will turn off. Nothing changes until Done; "Decide Later" asks again on the next startup.
 *
 * @param parent Screen to go back to.
 *
 * @author hadouz01
 * @since 1.8.1
 */
class ModConflictScreen(private val parent: Screen) : Screen(Component.translatable("$KEY.title")) {

    private val conflicts = ModConflicts.pending
    private val picks = HashMap<ModConflicts.Conflict, Pick>()
    private var scroll = 0

    /**
     * A player's pick for one conflict.
     *
     * @property mod Mod kept, or `null` for Caraca Customs.
     */
    private class Pick(val mod: ModConflicts.OtherMod?)

    override fun init() {
        var y = CONTENT_TOP - scroll + introLines().size * LINE_HEIGHT + SECTION_GAP
        conflicts.forEach { conflict ->
            y += questionLines(conflict).size * LINE_HEIGHT + TEXT_GAP
            val options = listOf<ModConflicts.OtherMod?>(null) + conflict.mods
            val buttonWidth = ((CONTENT_WIDTH - BUTTON_GAP * (options.size - 1)) / options.size).coerceAtMost(MAX_BUTTON_WIDTH)
            val rowWidth = options.size * buttonWidth + (options.size - 1) * BUTTON_GAP
            options.forEachIndexed { index, mod ->
                val selected = picks[conflict]?.let { it.mod === mod } == true
                val name = Component.literal(mod?.name ?: CARACA_CUSTOMS)
                val label = if (selected) Component.literal("✔ ").append(name).withStyle(ChatFormatting.GREEN) else name
                val button = Button.builder(label) { pick(conflict, mod) }
                    .bounds(width / 2 - rowWidth / 2 + index * (buttonWidth + BUTTON_GAP), y, buttonWidth, BUTTON_HEIGHT)
                    .build()
                button.visible = y >= CONTENT_TOP && y + BUTTON_HEIGHT <= footerTop()
                addRenderableWidget(button)
            }
            y += BUTTON_HEIGHT + TEXT_GAP + noteLines(conflict).size * LINE_HEIGHT + SECTION_GAP
        }

        val footerY = height - FOOTER_MARGIN - BUTTON_HEIGHT
        addRenderableWidget(Button.builder(Component.translatable("$KEY.done")) { finish() }
            .bounds(width / 2 - FOOTER_BUTTON_WIDTH - BUTTON_GAP / 2, footerY, FOOTER_BUTTON_WIDTH, BUTTON_HEIGHT)
            .build().also { it.active = conflicts.all(picks::containsKey) })
        addRenderableWidget(Button.builder(Component.translatable("$KEY.later")) { postpone() }
            .bounds(width / 2 + BUTTON_GAP / 2, footerY, FOOTER_BUTTON_WIDTH, BUTTON_HEIGHT)
            .build())
    }

    override fun render(context: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        super.render(context, mouseX, mouseY, partialTick)
        context.drawCenteredString(font, title, width / 2, TITLE_Y, 0xFFFFFF)
        context.enableScissor(0, CONTENT_TOP, width, footerTop())

        var y = CONTENT_TOP - scroll
        y = drawLines(context, introLines(), y, 0xBBBBBB) + SECTION_GAP
        conflicts.forEach { conflict ->
            y = drawLines(context, questionLines(conflict), y, 0xFFFFFF) + TEXT_GAP
            y += BUTTON_HEIGHT + TEXT_GAP
            y = drawLines(context, noteLines(conflict), y, 0x9A9A9A) + SECTION_GAP
        }
        context.disableScissor()
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
        val overflow = (contentHeight() - (footerTop() - CONTENT_TOP)).coerceAtLeast(0)
        val next = (scroll - (scrollY * SCROLL_STEP).toInt()).coerceIn(0, overflow)
        if (next == scroll) return false
        scroll = next
        rebuildWidgets()
        return true
    }

    override fun onClose() {
        postpone()
    }

    private fun pick(conflict: ModConflicts.Conflict, mod: ModConflicts.OtherMod?) {
        picks[conflict] = Pick(mod)
        rebuildWidgets()
    }

    private fun finish() {
        val changed = conflicts.flatMap { conflict -> ModConflicts.choose(conflict, picks.getValue(conflict).mod) }.distinctBy { it.id }
        if (changed.isEmpty()) {
            minecraft?.setScreen(parent)
            return
        }
        val names = changed.joinToString { it.name }
        minecraft?.setScreen(AlertScreen({ minecraft?.setScreen(parent) }, Component.translatable("$KEY.restart.title"),
            Component.translatable("$KEY.restart", names), CommonComponents.GUI_DONE, true))
    }

    private fun postpone() {
        ModConflicts.postpone()
        minecraft?.setScreen(parent)
    }

    private fun introLines(): List<FormattedCharSequence> = font.split(Component.translatable("$KEY.intro"), CONTENT_WIDTH)

    private fun questionLines(conflict: ModConflicts.Conflict): List<FormattedCharSequence> {
        val mechanic = Component.translatable("option.caraca_customs.${conflict.mechanic.optionKey}").withStyle(ChatFormatting.YELLOW)
        val question = Component.translatable("$KEY.question", mechanic)
        val both = Component.translatable("$KEY.both", conflict.mods.joinToString { it.name }).withStyle(ChatFormatting.GRAY)
        return font.split(question, CONTENT_WIDTH) + font.split(both, CONTENT_WIDTH)
    }

    /**
     * What the current pick turns off, or nothing before the player picks.
     */
    private fun noteLines(conflict: ModConflicts.Conflict): List<FormattedCharSequence> {
        val pick = picks[conflict] ?: return emptyList()
        val notes = if (pick.mod != null) {
            listOf(Component.translatable("$KEY.keep_other"))
        } else {
            val (switchable, fixed) = conflict.mods.partition { it.switch != null }
            listOfNotNull(
                switchable.takeIf { it.isNotEmpty() }?.let { mods -> Component.translatable("$KEY.keep_ours", mods.joinToString { it.name }) },
                fixed.takeIf { it.isNotEmpty() }?.let { mods -> Component.translatable("$KEY.keep_ours_both", mods.joinToString { it.name }) }
            )
        }
        return notes.flatMap { font.split(it, CONTENT_WIDTH) }
    }

    private fun drawLines(context: GuiGraphics, lines: List<FormattedCharSequence>, top: Int, color: Int): Int {
        lines.forEachIndexed { index, line ->
            context.drawString(font, line, width / 2 - CONTENT_WIDTH / 2, top + index * LINE_HEIGHT, color)
        }
        return top + lines.size * LINE_HEIGHT
    }

    private fun contentHeight(): Int {
        return introLines().size * LINE_HEIGHT + SECTION_GAP + conflicts.sumOf { conflict ->
            questionLines(conflict).size * LINE_HEIGHT + TEXT_GAP * 2 + BUTTON_HEIGHT + noteLines(conflict).size * LINE_HEIGHT + SECTION_GAP
        }
    }

    private fun footerTop(): Int = height - FOOTER_MARGIN * 2 - BUTTON_HEIGHT

    companion object {
        private const val KEY = "text.caraca_customs.conflict"
        private const val CARACA_CUSTOMS = "Caraca Customs"
        private const val TITLE_Y = 12
        private const val CONTENT_TOP = 30
        private const val CONTENT_WIDTH = 310
        private const val LINE_HEIGHT = 10
        private const val TEXT_GAP = 4
        private const val SECTION_GAP = 12
        private const val BUTTON_HEIGHT = 20
        private const val BUTTON_GAP = 6
        private const val MAX_BUTTON_WIDTH = 150
        private const val FOOTER_BUTTON_WIDTH = 120
        private const val FOOTER_MARGIN = 8
        private const val SCROLL_STEP = 12

        /**
         * Opens the window over the first title screen of the session while there are conflicts to answer.
         */
        fun register() {
            ScreenEvents.AFTER_INIT.register { client, screen, _, _ ->
                if (screen !is TitleScreen || ModConflicts.pending.isEmpty()) return@register
                client.tell { if (client.screen === screen) client.setScreen(ModConflictScreen(screen)) }
            }
        }
    }
}
