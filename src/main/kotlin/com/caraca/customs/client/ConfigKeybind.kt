package com.caraca.customs.client

import com.caraca.customs.client.gui.ModMenuIntegration
import com.mojang.blaze3d.platform.InputConstants
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.PauseScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.TitleScreen
import org.lwjgl.glfw.GLFW

/**
 * Ctrl + Shift + X opens the mod's config screen, in game, on the title screen or on the pause menu. Only there while
 * Mod Menu and Cloth Config are installed, since the screen is built with them. The X can be changed in Controls.
 *
 * @author hadouz01
 * @since 1.7.11
 */
object ConfigKeybind {

    private val REQUIRED_MODS = listOf("modmenu", "cloth-config")

    private val key = KeyMapping("key.caraca_customs.open_config", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, "key.categories.caraca_customs")

    /**
     * Registers the key and listens for it in game and on the title and pause screens.
     */
    fun register() {
        if (!REQUIRED_MODS.all(FabricLoader.getInstance()::isModLoaded)) return
        KeyBindingHelper.registerKeyBinding(key)

        ClientTickEvents.END_CLIENT_TICK.register { client ->
            while (key.consumeClick()) {
                if (Screen.hasControlDown() && Screen.hasShiftDown()) open(client)
            }
        }
        ScreenEvents.AFTER_INIT.register { client, screen, _, _ ->
            if (screen !is TitleScreen && screen !is PauseScreen) return@register
            ScreenKeyboardEvents.afterKeyPress(screen).register { _, keyCode, scanCode, _ ->
                if (key.matches(keyCode, scanCode) && Screen.hasControlDown() && Screen.hasShiftDown()) open(client)
            }
        }
    }

    private fun open(client: Minecraft) {
        client.setScreen(ModMenuIntegration.createConfigScreen(client.screen))
    }
}
