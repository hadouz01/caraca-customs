package com.caraca.customs.chatter.client

import com.caraca.customs.chatter.ChatterSpeakPayload
import com.mojang.blaze3d.platform.InputConstants
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import org.lwjgl.glfw.GLFW

/**
 * Alt + Shift + Q makes the player's sent out Pokémon talk right away, like `/caraca speak`. Only in game, with no screen
 * open. It's not a key in Controls: Q already drops items and Minecraft gives each key to a single mapping, so a second
 * one on Q would take it from dropping. While the shortcut is held, the drop presses are eaten so nothing falls.
 *
 * @author hadouz01
 * @since 1.9.0
 */
object ChatterSpeakKeybind {

    private const val KEY = GLFW.GLFW_KEY_Q

    private var wasDown = false

    /**
     * Starts watching for the shortcut every client tick.
     */
    fun register() {
        ClientTickEvents.START_CLIENT_TICK.register(::holdDrop)
        ClientTickEvents.END_CLIENT_TICK.register(::tick)
    }

    private fun isPressed(client: Minecraft): Boolean =
        client.screen == null && InputConstants.isKeyDown(client.window.window, KEY) && Screen.hasAltDown() && Screen.hasShiftDown()

    private fun holdDrop(client: Minecraft) {
        if (!isPressed(client)) return
        while (client.options.keyDrop.consumeClick()) Unit
    }

    private fun tick(client: Minecraft) {
        val down = isPressed(client)
        if (down && !wasDown && ClientPlayNetworking.canSend(ChatterSpeakPayload.TYPE)) {
            ClientPlayNetworking.send(ChatterSpeakPayload)
        }
        wasDown = down
    }
}
