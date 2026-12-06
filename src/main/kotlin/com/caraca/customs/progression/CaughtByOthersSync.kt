package com.caraca.customs.progression

import com.caraca.customs.network.CaughtByOthersPayload
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.server.MinecraftServer

/**
 * Tells every client which species were caught by other players ([SharedPokedex.caughtByOthers]), so the Catch Indicator
 * compatibility can mark them. Changes are gathered and sent once per tick, since a joining player's backfill can
 * record many species at once.
 *
 * @author hadouz01
 * @since 1.10.10
 */
object CaughtByOthersSync {

    private var dirty = false

    /**
     * Sends the lists on join and after any capture recorded in the shared Pokédex.
     */
    fun register() {
        ServerPlayConnectionEvents.JOIN.register { _, _, _ -> markDirty() }
        ServerTickEvents.END_SERVER_TICK.register { server -> flush(server) }
    }

    /**
     * Asks for the lists to be sent at the end of the tick.
     */
    fun markDirty() {
        dirty = true
    }

    private fun flush(server: MinecraftServer) {
        if (!dirty) return
        dirty = false
        server.playerList.players
            .filter { ServerPlayNetworking.canSend(it, CaughtByOthersPayload.TYPE) }
            .forEach { ServerPlayNetworking.send(it, CaughtByOthersPayload(SharedPokedex.caughtByOthers(it.uuid))) }
    }
}
