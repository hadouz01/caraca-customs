package com.caraca.customs.chatter.client

import com.caraca.CaracaCustoms
import com.caraca.customs.addon.CaracaClientAddon
import com.caraca.customs.chatter.ChatterProfilePayload
import com.caraca.customs.chatter.ChatterProfiles
import com.caraca.customs.client.gui.caracatron.CaracatronColors
import com.caraca.customs.client.gui.caracatron.CaracatronPanelOption
import com.caraca.customs.client.gui.caracatron.CaracatronSidePanel
import com.google.gson.GsonBuilder
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.loader.api.FabricLoader
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.CloudStatus
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import java.nio.file.Files

/**
 * Client side of the Pokémon chatter: the trainer's own choices (the gender their Pokémon use for them, the name they call
 * them by and the nickname of the close ones), kept in `config/caraca_customs/chatter_profile.json`, changed from three
 * options of the Caracatron's side panel and sent to the server when joining and on every change, along with whether
 * the game shows clouds (sent again when the Clouds video setting changes). Also shows the speech bubbles over talking
 * Pokémon ([ChatterBubbles]).
 *
 * @author hadouz01
 * @since 1.8.0
 */
object PokemonChatterClient : CaracaClientAddon {

    private val GSON = GsonBuilder().setPrettyPrinting().create()
    private val FILE = FabricLoader.getInstance().configDir.resolve("caraca_customs").resolve("chatter_profile.json")

    /**
     * The trainer's choices.
     *
     * @property gender One of [ChatterProfiles.GENDERS].
     * @property name Name, empty for their player name.
     * @property nickname Nickname, empty for one cut from their name.
     */
    data class Profile(var gender: String = ChatterProfiles.NEUTRAL, var name: String = "", var nickname: String = "")

    /**
     * Choices in use.
     */
    var profile = Profile()
        private set

    private var sentClouds = true

    override fun onInitializeClient() {
        profile = runCatching { Files.newBufferedReader(FILE).use { GSON.fromJson(it, Profile::class.java) } }.getOrNull() ?: Profile()
        if (profile.gender !in ChatterProfiles.GENDERS) profile.gender = ChatterProfiles.NEUTRAL
        ClientPlayConnectionEvents.JOIN.register { _, _, _ -> send() }
        ClientTickEvents.END_CLIENT_TICK.register { client ->
            if (client.player != null && showsClouds() != sentClouds) send()
        }
        ChatterBubbles.register()
        ChatterSpeakKeybind.register()
        CaracatronSidePanel.extensions += GenderOption
        CaracatronSidePanel.extensions += NameOption
        CaracatronSidePanel.extensions += NicknameOption
    }

    /**
     * Changes the name, saves it and tells the server.
     *
     * @param name New name, empty for the player name.
     */
    fun changeName(name: String) {
        profile.name = name.trim()
        save()
    }

    /**
     * Changes the nickname, saves it and tells the server.
     *
     * @param nickname New nickname, empty for the default.
     */
    fun changeNickname(nickname: String) {
        profile.nickname = nickname.trim()
        save()
    }

    private fun save() {
        runCatching {
            Files.createDirectories(FILE.parent)
            Files.writeString(FILE, GSON.toJson(profile))
        }
        send()
    }

    private fun send() {
        if (!ClientPlayNetworking.canSend(ChatterProfilePayload.TYPE)) return
        sentClouds = showsClouds()
        ClientPlayNetworking.send(ChatterProfilePayload(profile.gender, profile.name, profile.nickname, sentClouds))
    }

    /**
     * Whether the game shows clouds, so Pokémon only talk about a cloudless sky when there's really none to see.
     */
    private fun showsClouds(): Boolean = Minecraft.getInstance().options.cloudStatus().get() != CloudStatus.OFF

    /**
     * Gender the trainer's Pokémon use for them, going round masculine, feminine and neutral.
     */
    private object GenderOption : CaracatronPanelOption {
        override val key = "chatter_gender"

        override fun icon(): ResourceLocation = CaracatronColors.icon("panel/chatter_${profile.gender}")

        override fun isLit(): Boolean = true

        override fun state(): Component = Component.translatable("text.caraca_customs.caracatron.panel.chatter_gender.${profile.gender}")

        override fun click(): Boolean {
            val genders = ChatterProfiles.GENDERS
            profile.gender = genders[(genders.indexOf(profile.gender) + 1) % genders.size]
            save()
            return true
        }
    }

    /**
     * Name Pokémon that aren't close yet call the trainer by, typed in [ChatterNameScreen].
     */
    private object NameOption : CaracatronPanelOption {
        override val key = "chatter_name"

        override fun icon(): ResourceLocation = CaracaCustoms.id("textures/gui/caracatron/icons/panel/chatter_name.png")

        override fun isLit(): Boolean = profile.name.isNotBlank()

        override fun state(): Component {
            val playerName = Minecraft.getInstance().user.name
            return if (profile.name.isBlank()) Component.translatable("text.caraca_customs.caracatron.panel.chatter_name.auto", playerName)
            else Component.literal(profile.name)
        }

        override fun click(): Boolean {
            val minecraft = Minecraft.getInstance()
            minecraft.setScreen(ChatterNameScreen(minecraft.screen, ChatterNameScreen.Kind.NAME, profile.name))
            return true
        }
    }

    /**
     * Nickname close Pokémon call the trainer by, typed in [ChatterNameScreen].
     */
    private object NicknameOption : CaracatronPanelOption {
        override val key = "chatter_nickname"

        override fun icon(): ResourceLocation = CaracaCustoms.id("textures/gui/caracatron/icons/panel/chatter_nickname.png")

        override fun isLit(): Boolean = profile.nickname.isNotBlank()

        override fun state(): Component {
            val shown = profile.nickname.ifBlank { ChatterProfiles.shorten(Minecraft.getInstance().user.name) }
            return if (profile.nickname.isBlank()) Component.translatable("text.caraca_customs.caracatron.panel.chatter_nickname.auto", shown)
            else Component.literal(shown)
        }

        override fun click(): Boolean {
            val minecraft = Minecraft.getInstance()
            minecraft.setScreen(ChatterNameScreen(minecraft.screen, ChatterNameScreen.Kind.NICKNAME, profile.nickname))
            return true
        }
    }
}
