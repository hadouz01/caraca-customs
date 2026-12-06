package com.caraca.customs.network

import com.caraca.CaracaCustoms
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation

/**
 * Server → client packet with a piece of a picture of the world's Wiki guides, [WikiPayloads.DOWNLOAD_PART] bytes at
 * most.
 *
 * @property hash Picture id.
 * @property index Piece number, from 0.
 * @property total How many pieces the picture has.
 * @property bytes This piece of the PNG.
 * @property meta Metadata JSON of the picture, only in the first piece.
 *
 * @author hadouz01
 * @since 1.7.12
 */
class CaracatronWikiImagePayload(val hash: String, val index: Int, val total: Int, val bytes: ByteArray, val meta: String) : CustomPacketPayload {

    override fun type(): CustomPacketPayload.Type<CaracatronWikiImagePayload> = TYPE

    companion object {
        /**
         * Network id of this packet.
         */
        val ID: ResourceLocation = CaracaCustoms.id("caracatron_wiki_image")

        /**
         * Payload type used by Fabric to route the packet.
         */
        val TYPE: CustomPacketPayload.Type<CaracatronWikiImagePayload> = CustomPacketPayload.Type(ID)

        /**
         * Codec carrying the piece and where it goes.
         */
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, CaracatronWikiImagePayload> = StreamCodec.ofMember(
            { payload, buf ->
                buf.writeUtf(payload.hash, WikiPayloads.MAX_ID)
                buf.writeVarInt(payload.index)
                buf.writeVarInt(payload.total)
                buf.writeByteArray(payload.bytes)
                buf.writeUtf(payload.meta, WikiPayloads.MAX_META)
            },
            { buf ->
                CaracatronWikiImagePayload(
                    buf.readUtf(WikiPayloads.MAX_ID),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readByteArray(WikiPayloads.DOWNLOAD_PART),
                    buf.readUtf(WikiPayloads.MAX_META)
                )
            }
        )
    }
}
