package com.caraca.customs.network

import com.caraca.CaracaCustoms
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation

/**
 * Client → server packet with a piece of a picture for the world's Wiki guides, [WikiPayloads.UPLOAD_PART] bytes at
 * most, since a client can't send more than 32 KB at once.
 *
 * @property uploadId Number the client gave this picture, sent back in [CaracatronWikiImageUploadedPayload].
 * @property index Piece number, from 0.
 * @property total How many pieces the picture has.
 * @property bytes This piece of the PNG.
 * @property meta Metadata JSON of the picture, only in the first piece.
 *
 * @author hadouz01
 * @since 1.7.12
 */
class CaracatronWikiImageUploadPayload(val uploadId: Int, val index: Int, val total: Int, val bytes: ByteArray, val meta: String) : CustomPacketPayload {

    override fun type(): CustomPacketPayload.Type<CaracatronWikiImageUploadPayload> = TYPE

    companion object {
        /**
         * Network id of this packet.
         */
        val ID: ResourceLocation = CaracaCustoms.id("caracatron_wiki_image_upload")

        /**
         * Payload type used by Fabric to route the packet.
         */
        val TYPE: CustomPacketPayload.Type<CaracatronWikiImageUploadPayload> = CustomPacketPayload.Type(ID)

        /**
         * Codec carrying the piece and where it goes.
         */
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, CaracatronWikiImageUploadPayload> = StreamCodec.ofMember(
            { payload, buf ->
                buf.writeVarInt(payload.uploadId)
                buf.writeVarInt(payload.index)
                buf.writeVarInt(payload.total)
                buf.writeByteArray(payload.bytes)
                buf.writeUtf(payload.meta, WikiPayloads.MAX_META)
            },
            { buf ->
                CaracatronWikiImageUploadPayload(
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readByteArray(WikiPayloads.UPLOAD_PART),
                    buf.readUtf(WikiPayloads.MAX_META)
                )
            }
        )
    }
}
