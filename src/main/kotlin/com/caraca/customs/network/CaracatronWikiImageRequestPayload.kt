package com.caraca.customs.network

import com.caraca.CaracaCustoms
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation

/**
 * Client → server packet asking for a picture of the world's Wiki guides the client doesn't have yet.
 *
 * @property hash Picture id.
 *
 * @author hadouz01
 * @since 1.7.12
 */
data class CaracatronWikiImageRequestPayload(val hash: String) : CustomPacketPayload {

    override fun type(): CustomPacketPayload.Type<CaracatronWikiImageRequestPayload> = TYPE

    companion object {
        /**
         * Network id of this packet.
         */
        val ID: ResourceLocation = CaracaCustoms.id("caracatron_wiki_image_request")

        /**
         * Payload type used by Fabric to route the packet.
         */
        val TYPE: CustomPacketPayload.Type<CaracatronWikiImageRequestPayload> = CustomPacketPayload.Type(ID)

        /**
         * Codec carrying the picture id.
         */
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, CaracatronWikiImageRequestPayload> = StreamCodec.ofMember(
            { payload, buf -> buf.writeUtf(payload.hash, WikiPayloads.MAX_ID) },
            { buf -> CaracatronWikiImageRequestPayload(buf.readUtf(WikiPayloads.MAX_ID)) }
        )
    }
}
