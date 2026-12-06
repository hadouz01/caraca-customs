package com.caraca.customs.client.stored

import com.caraca.customs.config.Feature
import com.caraca.customs.network.StoredPokemonSendPayload
import com.cobblemon.mod.common.CobblemonSounds
import com.cobblemon.mod.common.api.storage.party.PartyPosition
import com.cobblemon.mod.common.api.storage.pc.PCPosition
import com.cobblemon.mod.common.client.gui.pc.PCGUI
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.client.sounds.SoundManager
import net.minecraft.network.chat.Component

/**
 * The PC's "Send to Inventory" button, right above Cobblemon's release button. It shows while a Pokémon is picked and
 * could be released, and asks the server to put that Pokémon in its ball, in the inventory.
 *
 * @param gui PC screen it sits on.
 *
 * @author hadouz01
 * @since 1.10.5
 */
class SendToInventoryButton(private val gui: PCGUI) : Button(
    0, 0, WIDTH, HEIGHT,
    Component.translatable("text.caraca_customs.stored_pokemon.button"),
    { (it as SendToInventoryButton).send() },
    DEFAULT_NARRATION
) {

    init {
        tooltip = Tooltip.create(Component.translatable("text.caraca_customs.stored_pokemon.button.tooltip"))
        refresh()
    }

    /**
     * Follows the PC's storage panel and shows the button only while it can be used. Called before every frame.
     */
    fun refresh() {
        val storage = gui.storage
        x = storage.x + OFFSET_X
        y = storage.y + OFFSET_Y
        visible = Feature.POKEMON_TO_INVENTORY.isEnabled
            && gui.configuration.showParty
            && gui.configuration.selectOverride == null
            && storage.pastureWidget == null
            && !storage.displayConfirmRelease
            && storage.canDeleteSelected()
    }

    override fun playDownSound(handler: SoundManager) {
    }

    /**
     * Asks the server to send the picked Pokémon to the inventory and lets go of it on the PC.
     */
    private fun send() {
        val storage = gui.storage
        val payload = when (val position = storage.selectedPosition) {
            is PCPosition -> gui.pc.get(position)?.let { StoredPokemonSendPayload(it.uuid, position.box, position.slot) }
            is PartyPosition -> gui.party.get(position)?.let { StoredPokemonSendPayload(it.uuid, StoredPokemonSendPayload.PARTY_BOX, position.slot) }
            else -> null
        } ?: return

        ClientPlayNetworking.send(payload)
        Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(CobblemonSounds.PC_DROP, 1.0f))
        storage.resetSelected()
    }

    companion object {
        private const val WIDTH = 58
        private const val HEIGHT = 16
        private const val OFFSET_X = 194
        private const val OFFSET_Y = 106
    }
}
