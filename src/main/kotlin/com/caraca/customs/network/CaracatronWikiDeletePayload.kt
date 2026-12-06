package com.caraca.customs.network

import com.caraca.CaracaCustoms
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation

/**
 * Client → server packet deleting a Wiki guide for the world, or bringing back the one under it.
 *
 * @property id Guide id.
 * @property reset Whether to forget the world's version instead of hiding the guide.
 *
 * @author hadouz01
 * @since 1.7.12
 */
data class CaracatronWikiDeletePayload(val id: String, val reset: Boolean) : CustomPacketPayload {

    override fun type(): CustomPacketPayload.Type<CaracatronWikiDeletePayload> = TYPE

    companion object {
        /**
         * Network id of this packet.
         */
        val ID: ResourceLocation = CaracaCustoms.id("caracatron_wiki_delete")

        /**
         * Payload type used by Fabric to route the packet.
         */
        val TYPE: CustomPacketPayload.Type<CaracatronWikiDeletePayload> = CustomPacketPayload.Type(ID)

        /**
         * Codec carrying the id and whether it's a reset.
         */
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, CaracatronWikiDeletePayload> = StreamCodec.ofMember(
            { payload, buf ->
                buf.writeUtf(payload.id, WikiPayloads.MAX_ID)
                buf.writeBoolean(payload.reset)
            },
            { buf -> CaracatronWikiDeletePayload(buf.readUtf(WikiPayloads.MAX_ID), buf.readBoolean()) }
        )
    }
}
