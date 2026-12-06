package com.caraca.customs.network

import com.caraca.CaracaCustoms
import com.caraca.customs.caracatron.notes.CaracatronNote
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation

/**
 * Client → server packet saving a note, which creates it when the id is empty or unknown.
 *
 * @property id Note id, empty for a new note.
 * @property title New title.
 * @property text New body.
 *
 * @author hadouz01
 * @since 1.10.10
 */
data class CaracatronNotesSavePayload(val id: String, val title: String, val text: String) : CustomPacketPayload {

    override fun type(): CustomPacketPayload.Type<CaracatronNotesSavePayload> = TYPE

    companion object {
        /**
         * Network id of this packet.
         */
        val ID: ResourceLocation = CaracaCustoms.id("caracatron_notes_save")

        /**
         * Payload type used by Fabric to route the packet.
         */
        val TYPE: CustomPacketPayload.Type<CaracatronNotesSavePayload> = CustomPacketPayload.Type(ID)

        /**
         * Codec carrying the id, title and body.
         */
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, CaracatronNotesSavePayload> = StreamCodec.ofMember(
            { payload, buf ->
                buf.writeUtf(payload.id, CaracatronNote.MAX_ID)
                buf.writeUtf(payload.title, CaracatronNote.MAX_TITLE)
                buf.writeUtf(payload.text, CaracatronNote.MAX_TEXT)
            },
            { buf ->
                CaracatronNotesSavePayload(
                    buf.readUtf(CaracatronNote.MAX_ID),
                    buf.readUtf(CaracatronNote.MAX_TITLE),
                    buf.readUtf(CaracatronNote.MAX_TEXT)
                )
            }
        )
    }
}
