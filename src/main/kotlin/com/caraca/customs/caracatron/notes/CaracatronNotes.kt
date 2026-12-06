package com.caraca.customs.caracatron.notes

import com.caraca.customs.network.CaracatronNotesDeletePayload
import com.caraca.customs.network.CaracatronNotesSavePayload
import com.caraca.customs.network.CaracatronNotesSyncPayload
import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.storage.LevelResource
import org.slf4j.LoggerFactory
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.UUID

/**
 * Notes of the Caracatron's Notes page, kept in `<world>/caraca_customs/notes.json`. Every player reads and writes the
 * same list: each change is saved and sent to everyone online, and joining players get the list.
 *
 * @author hadouz01
 * @since 1.10.10
 */
object CaracatronNotes {

    private val LOGGER = LoggerFactory.getLogger("caraca_customs/notes")
    private val GSON = GsonBuilder().setPrettyPrinting().create()

    private var file: Path? = null
    private val notes = linkedMapOf<String, CaracatronNote>()

    /**
     * Registers the world's storage and the packets that change notes.
     */
    fun register() {
        ServerLifecycleEvents.SERVER_STARTED.register(::load)
        ServerLifecycleEvents.SERVER_STOPPED.register {
            file = null
            notes.clear()
        }
        ServerPlayConnectionEvents.JOIN.register { handler, _, _ -> send(handler.player) }
        ServerPlayNetworking.registerGlobalReceiver(CaracatronNotesSavePayload.TYPE) { payload, context ->
            context.server().execute { save(context.server(), payload) }
        }
        ServerPlayNetworking.registerGlobalReceiver(CaracatronNotesDeletePayload.TYPE) { payload, context ->
            context.server().execute { delete(context.server(), payload.id) }
        }
    }

    private fun load(server: MinecraftServer) {
        notes.clear()
        val path = server.getWorldPath(LevelResource.ROOT).resolve("caraca_customs").resolve("notes.json")
        file = path
        if (!Files.exists(path)) return
        runCatching {
            JsonParser.parseString(Files.readString(path)).asJsonArray.forEach { element ->
                val note = element.asJsonObject
                val id = note.get("id").asString
                notes[id] = CaracatronNote(id, note.get("title").asString, note.get("text").asString)
            }
        }.onFailure { LOGGER.warn("Couldn't read the world's notes: {}", it.message) }
    }

    private fun save(server: MinecraftServer, payload: CaracatronNotesSavePayload) {
        val title = payload.title.trim().take(CaracatronNote.MAX_TITLE)
        if (title.isEmpty()) return
        val existing = notes[payload.id]
        if (existing == null && notes.size >= CaracatronNote.MAX_NOTES) return
        val id = existing?.id ?: UUID.randomUUID().toString()
        notes[id] = CaracatronNote(id, title, payload.text.take(CaracatronNote.MAX_TEXT))
        write()
        broadcast(server)
    }

    private fun delete(server: MinecraftServer, id: String) {
        if (notes.remove(id) == null) return
        write()
        broadcast(server)
    }

    private fun write() {
        val path = file ?: return
        val array = JsonArray()
        notes.values.forEach { note ->
            array.add(JsonObject().apply {
                addProperty("id", note.id)
                addProperty("title", note.title)
                addProperty("text", note.text)
            })
        }
        runCatching {
            Files.createDirectories(path.parent)
            val temporary = path.resolveSibling("notes.json.tmp")
            Files.writeString(temporary, GSON.toJson(array))
            Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING)
        }.onFailure { LOGGER.warn("Couldn't save the world's notes: {}", it.message) }
    }

    private fun send(player: ServerPlayer) {
        if (ServerPlayNetworking.canSend(player, CaracatronNotesSyncPayload.TYPE)) {
            ServerPlayNetworking.send(player, CaracatronNotesSyncPayload(notes.values.toList()))
        }
    }

    private fun broadcast(server: MinecraftServer) {
        server.playerList.players.forEach(::send)
    }
}
