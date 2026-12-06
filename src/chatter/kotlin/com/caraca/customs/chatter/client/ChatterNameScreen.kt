package com.caraca.customs.chatter.client

import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import org.lwjgl.glfw.GLFW

/**
 * Small screen to type the name or the nickname Pokémon call the trainer by, opened from the Caracatron's side panel.
 * Done or Enter saves it, Escape goes back without saving; both return to the Caracatron.
 *
 * @param parent Screen to go back to.
 * @param kind Which of the two is being typed.
 * @param current Its value now.
 *
 * @author hadouz01
 * @since 1.8.0
 */
class ChatterNameScreen(private val parent: Screen?, private val kind: Kind, private val current: String) :
    Screen(Component.translatable("${kind.key}.title")) {

    /**
     * What the screen changes.
     *
     * @property key Start of its lang keys.
     */
    enum class Kind(val key: String) {
        NAME("text.caraca_customs.chatter.name"),
        NICKNAME("text.caraca_customs.chatter.nickname")
    }

    companion object {
        private const val FIELD_WIDTH = 160
        private const val FIELD_HEIGHT = 20
        private const val BUTTON_WIDTH = 78
        private const val MAX_LENGTH = 24
    }

    private lateinit var field: EditBox

    override fun init() {
        field = EditBox(font, (width - FIELD_WIDTH) / 2, height / 2 - FIELD_HEIGHT, FIELD_WIDTH, FIELD_HEIGHT, title).apply {
            setMaxLength(MAX_LENGTH)
            value = current
            setHint(Component.translatable("${kind.key}.hint"))
        }
        addRenderableWidget(field)
        setInitialFocus(field)
        addRenderableWidget(Button.builder(Component.translatable("gui.done")) { done() }
            .bounds(width / 2 - BUTTON_WIDTH - 2, height / 2 + 8, BUTTON_WIDTH, FIELD_HEIGHT).build())
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel")) { onClose() }
            .bounds(width / 2 + 2, height / 2 + 8, BUTTON_WIDTH, FIELD_HEIGHT).build())
    }

    override fun render(context: GuiGraphics, mouseX: Int, mouseY: Int, delta: Float) {
        super.render(context, mouseX, mouseY, delta)
        context.drawCenteredString(font, title, width / 2, height / 2 - FIELD_HEIGHT - 24, 0xFFFFFF)
        context.drawCenteredString(font, Component.translatable("${kind.key}.note"), width / 2, height / 2 - FIELD_HEIGHT - 12, 0xA0A0A0)
    }

    override fun keyPressed(key: Int, scanCode: Int, modifiers: Int): Boolean {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            done()
            return true
        }
        return super.keyPressed(key, scanCode, modifiers)
    }

    override fun onClose() {
        minecraft?.setScreen(parent)
    }

    private fun done() {
        when (kind) {
            Kind.NAME -> PokemonChatterClient.changeName(field.value)
            Kind.NICKNAME -> PokemonChatterClient.changeNickname(field.value)
        }
        onClose()
    }
}
