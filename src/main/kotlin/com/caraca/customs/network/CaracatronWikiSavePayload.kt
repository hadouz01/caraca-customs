package com.caraca.customs.network

import com.caraca.CaracaCustoms
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation

/**
 * Client → server packet with a piece of a Wiki guide saved for the world. Guides go in pieces, since a client can't
 * send more than 32 KB at once; the server saves the guide once the last piece arrives.
 *
 * @property id Guide id.
 * @property index Piece number, from 0.
 * @property total How many pieces the guide has.
 * @property part This piece of the guide's JSON.
 *
 * @author hadouz01
 * @since 1.7.12
 */
data class CaracatronWikiSavePayload(val id: String, val index: Int, val total: Int, val part: String) : CustomPacketPayload {

    override fun type(): CustomPacketPayload.Type<CaracatronWikiSavePayload> = TYPE

    companion object {
        /**
         * Network id of this packet.
         */
        val ID: ResourceLocation = CaracaCustoms.id("caracatron_wiki_save")

        /**
         * Payload type used by Fabric to route the packet.
         */
        val TYPE: CustomPacketPayload.Type<CaracatronWikiSavePayload> = CustomPacketPayload.Type(ID)

        /**
         * Codec carrying the id, where the piece goes and the piece.
         */
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, CaracatronWikiSavePayload> = StreamCodec.ofMember(
            { payload, buf ->
                buf.writeUtf(payload.id, WikiPayloads.MAX_ID)
                buf.writeVarInt(payload.index)
                buf.writeVarInt(payload.total)
                buf.writeUtf(payload.part, WikiPayloads.SAVE_PART)
            },
            { buf -> CaracatronWikiSavePayload(buf.readUtf(WikiPayloads.MAX_ID), buf.readVarInt(), buf.readVarInt(), buf.readUtf(WikiPayloads.SAVE_PART)) }
        )
    }
}
