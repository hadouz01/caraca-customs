package com.caraca.customs.network

import com.caraca.customs.config.DynamicConfig
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer

/**
 * Server side of the mod's packets: registers them and sends the config to players.
 *
 * @author hadouz01
 * @since 1.0.0
 */
object ServerNetworkHandler {

    /**
     * Registers the config sync, Caracatron, Wiki editor, Poké Ball painting and "Send to Inventory" payload types and
     * sends the active configuration to every joining player.
     */
    fun register() {
        PayloadTypeRegistry.playS2C().register(ConfigSyncPayload.TYPE, ConfigSyncPayload.CODEC)
        PayloadTypeRegistry.playS2C().register(CaracatronOpenPayload.TYPE, CaracatronOpenPayload.CODEC)
        PayloadTypeRegistry.playS2C().register(CaracatronSpawnInfoPayload.TYPE, CaracatronSpawnInfoPayload.CODEC)
        PayloadTypeRegistry.playC2S().register(CaracatronSpawnRequestPayload.TYPE, CaracatronSpawnRequestPayload.CODEC)
        PayloadTypeRegistry.playS2C().register(CaracatronMaterialInfoPayload.TYPE, CaracatronMaterialInfoPayload.CODEC)
        PayloadTypeRegistry.playC2S().register(CaracatronMaterialRequestPayload.TYPE, CaracatronMaterialRequestPayload.CODEC)
        PayloadTypeRegistry.playC2S().register(CaracatronScanSpeedPayload.TYPE, CaracatronScanSpeedPayload.CODEC)
        PayloadTypeRegistry.playS2C().register(CaracatronWikiSyncPayload.TYPE, CaracatronWikiSyncPayload.CODEC)
        PayloadTypeRegistry.playS2C().register(CaracatronWikiGuidePayload.TYPE, CaracatronWikiGuidePayload.CODEC)
        PayloadTypeRegistry.playC2S().register(CaracatronWikiSavePayload.TYPE, CaracatronWikiSavePayload.CODEC)
        PayloadTypeRegistry.playS2C().register(CaracatronWikiSaveResultPayload.TYPE, CaracatronWikiSaveResultPayload.CODEC)
        PayloadTypeRegistry.playC2S().register(CaracatronWikiDeletePayload.TYPE, CaracatronWikiDeletePayload.CODEC)
        PayloadTypeRegistry.playC2S().register(CaracatronWikiImageUploadPayload.TYPE, CaracatronWikiImageUploadPayload.CODEC)
        PayloadTypeRegistry.playS2C().register(CaracatronWikiImageUploadedPayload.TYPE, CaracatronWikiImageUploadedPayload.CODEC)
        PayloadTypeRegistry.playC2S().register(CaracatronWikiImageRequestPayload.TYPE, CaracatronWikiImageRequestPayload.CODEC)
        PayloadTypeRegistry.playS2C().register(CaracatronWikiImagePayload.TYPE, CaracatronWikiImagePayload.CODEC)
        PayloadTypeRegistry.playS2C().register(CaughtByOthersPayload.TYPE, CaughtByOthersPayload.CODEC)
        PayloadTypeRegistry.playC2S().register(RadarTogglePayload.TYPE, RadarTogglePayload.CODEC)
        PayloadTypeRegistry.playC2S().register(RadarClearPayload.TYPE, RadarClearPayload.CODEC)
        PayloadTypeRegistry.playS2C().register(RadarSyncPayload.TYPE, RadarSyncPayload.CODEC)
        PayloadTypeRegistry.playS2C().register(SpawnBeamPayload.TYPE, SpawnBeamPayload.CODEC)
        PayloadTypeRegistry.playS2C().register(CaracatronNotesSyncPayload.TYPE, CaracatronNotesSyncPayload.CODEC)
        PayloadTypeRegistry.playC2S().register(CaracatronNotesSavePayload.TYPE, CaracatronNotesSavePayload.CODEC)
        PayloadTypeRegistry.playC2S().register(CaracatronNotesDeletePayload.TYPE, CaracatronNotesDeletePayload.CODEC)
        PayloadTypeRegistry.playC2S().register(PokeBallPaintPayload.TYPE, PokeBallPaintPayload.CODEC)
        PayloadTypeRegistry.playC2S().register(PokeBallChangePayload.TYPE, PokeBallChangePayload.CODEC)
        PayloadTypeRegistry.playS2C().register(PokeBallChangerTargetsPayload.TYPE, PokeBallChangerTargetsPayload.CODEC)
        PayloadTypeRegistry.playC2S().register(StoredPokemonSendPayload.TYPE, StoredPokemonSendPayload.CODEC)

        ServerPlayConnectionEvents.JOIN.register { handler, _, _ ->
            sendConfig(handler.player)
        }
    }

    /**
     * Sends the active configuration to every connected player, used after a hot reload.
     *
     * @param server Running server.
     */
    fun broadcastConfig(server: MinecraftServer) {
        val payload = createPayload()
        server.playerList.players
            .filter { ServerPlayNetworking.canSend(it, ConfigSyncPayload.TYPE) }
            .forEach { ServerPlayNetworking.send(it, payload) }
    }

    private fun sendConfig(player: ServerPlayer) {
        if (ServerPlayNetworking.canSend(player, ConfigSyncPayload.TYPE)) {
            ServerPlayNetworking.send(player, createPayload())
        }
    }

    private fun createPayload(): ConfigSyncPayload = ConfigSyncPayload(DynamicConfig.serializeToString())
}
