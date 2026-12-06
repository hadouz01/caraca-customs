package com.caraca.customs.network

import com.caraca.CaracaCustoms
import com.caraca.customs.caracatron.notes.CaracatronNote
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation

/**
 * Server → client packet with every note of the world, sent when a player joins and again to everyone after a note
 * changes.
 *
 * @property notes Notes of the world, oldest first.
 *
 * @author hadouz01
 * @since 1.10.10
 */
data class CaracatronNotesSyncPayload(val notes: List<CaracatronNote>) : CustomPacketPayload {

    override fun type(): CustomPacketPayload.Type<CaracatronNotesSyncPayload> = TYPE

    companion object {
        /**
         * Network id of this packet.
         */
        val ID: ResourceLocation = CaracaCustoms.id("caracatron_notes_sync")

        /**
         * Payload type used by Fabric to route the packet.
         */
        val TYPE: CustomPacketPayload.Type<CaracatronNotesSyncPayload> = CustomPacketPayload.Type(ID)

        /**
         * Codec carrying every note.
         */
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, CaracatronNotesSyncPayload> = StreamCodec.ofMember(
            { payload, buf ->
                buf.writeVarInt(payload.notes.size)
                payload.notes.forEach {
                    buf.writeUtf(it.id, CaracatronNote.MAX_ID)
                    buf.writeUtf(it.title, CaracatronNote.MAX_TITLE)
                    buf.writeUtf(it.text, CaracatronNote.MAX_TEXT)
                }
            },
            { buf ->
                CaracatronNotesSyncPayload(
                    List(buf.readVarInt().coerceAtMost(CaracatronNote.MAX_NOTES)) {
                        CaracatronNote(
                            buf.readUtf(CaracatronNote.MAX_ID),
                            buf.readUtf(CaracatronNote.MAX_TITLE),
                            buf.readUtf(CaracatronNote.MAX_TEXT)
                        )
                    }
                )
            }
        )
    }
}
