package com.caraca.customs.network

import com.caraca.CaracaCustoms
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation

/**
 * Server → client packet answering a picture sent for the world's Wiki guides.
 *
 * @property uploadId Number the client gave the picture.
 * @property hash Id of the saved picture, `null` when it was refused.
 * @property error Why it was refused, the end of a `text.caraca_customs.caracatron.wiki.editor.error.*` key, or `null`.
 *
 * @author hadouz01
 * @since 1.7.12
 */
data class CaracatronWikiImageUploadedPayload(val uploadId: Int, val hash: String?, val error: String?) : CustomPacketPayload {

    override fun type(): CustomPacketPayload.Type<CaracatronWikiImageUploadedPayload> = TYPE

    companion object {
        /**
         * Network id of this packet.
         */
        val ID: ResourceLocation = CaracaCustoms.id("caracatron_wiki_image_uploaded")

        /**
         * Payload type used by Fabric to route the packet.
         */
        val TYPE: CustomPacketPayload.Type<CaracatronWikiImageUploadedPayload> = CustomPacketPayload.Type(ID)

        /**
         * Codec carrying the number, the id and the error.
         */
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, CaracatronWikiImageUploadedPayload> = StreamCodec.ofMember(
            { payload, buf ->
                buf.writeVarInt(payload.uploadId)
                buf.writeBoolean(payload.hash != null)
                payload.hash?.let { buf.writeUtf(it, WikiPayloads.MAX_ID) }
                buf.writeBoolean(payload.error != null)
                payload.error?.let { buf.writeUtf(it, WikiPayloads.MAX_ID) }
            },
            { buf ->
                CaracatronWikiImageUploadedPayload(
                    buf.readVarInt(),
                    if (buf.readBoolean()) buf.readUtf(WikiPayloads.MAX_ID) else null,
                    if (buf.readBoolean()) buf.readUtf(WikiPayloads.MAX_ID) else null
                )
            }
        )
    }
}
