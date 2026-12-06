package com.caraca.customs.network

import com.caraca.CaracaCustoms
import com.caraca.customs.caracatron.notes.CaracatronNote
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation

/**
 * Client → server packet deleting a note.
 *
 * @property id Note id.
 *
 * @author hadouz01
 * @since 1.10.10
 */
data class CaracatronNotesDeletePayload(val id: String) : CustomPacketPayload {

    override fun type(): CustomPacketPayload.Type<CaracatronNotesDeletePayload> = TYPE

    companion object {
        /**
         * Network id of this packet.
         */
        val ID: ResourceLocation = CaracaCustoms.id("caracatron_notes_delete")

        /**
         * Payload type used by Fabric to route the packet.
         */
        val TYPE: CustomPacketPayload.Type<CaracatronNotesDeletePayload> = CustomPacketPayload.Type(ID)

        /**
         * Codec carrying the id.
         */
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, CaracatronNotesDeletePayload> = StreamCodec.ofMember(
            { payload, buf -> buf.writeUtf(payload.id, CaracatronNote.MAX_ID) },
            { buf -> CaracatronNotesDeletePayload(buf.readUtf(CaracatronNote.MAX_ID)) }
        )
    }
}
