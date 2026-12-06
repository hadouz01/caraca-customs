package com.caraca.customs.chatter

import com.caraca.CaracaCustoms
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.ComponentSerialization
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation

/**
 * Sent to every player near a Pokémon that just said something, so their client shows it in a speech bubble over it.
 *
 * @property entityId Network id of the Pokémon's entity.
 * @property message What it said, the same text as the chat line.
 *
 * @author hadouz01
 * @since 1.8.0
 */
data class ChatterBubblePayload(val entityId: Int, val message: Component) : CustomPacketPayload {

    override fun type(): CustomPacketPayload.Type<ChatterBubblePayload> = TYPE

    companion object {
        /**
         * Network id of this packet.
         */
        val ID: ResourceLocation = CaracaCustoms.id("chatter_bubble")

        /**
         * Payload type used by Fabric to route the packet.
         */
        val TYPE: CustomPacketPayload.Type<ChatterBubblePayload> = CustomPacketPayload.Type(ID)

        /**
         * Codec carrying the entity id and the message.
         */
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, ChatterBubblePayload> = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ChatterBubblePayload::entityId,
            ComponentSerialization.TRUSTED_STREAM_CODEC, ChatterBubblePayload::message,
            ::ChatterBubblePayload
        )
    }
}
