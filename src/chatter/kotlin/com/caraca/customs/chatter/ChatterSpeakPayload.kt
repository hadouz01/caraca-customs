package com.caraca.customs.chatter

import com.caraca.CaracaCustoms
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation

/**
 * Sent by the client when the player presses Alt + Shift + Q, so their sent out Pokémon talk right away, the same as
 * `/caraca speak`. Carries nothing.
 *
 * @author hadouz01
 * @since 1.9.0
 */
object ChatterSpeakPayload : CustomPacketPayload {

    /**
     * Network id of this packet.
     */
    val ID: ResourceLocation = CaracaCustoms.id("chatter_speak")

    /**
     * Payload type used by Fabric to route the packet.
     */
    val TYPE: CustomPacketPayload.Type<ChatterSpeakPayload> = CustomPacketPayload.Type(ID)

    /**
     * Codec with nothing to write.
     */
    val CODEC: StreamCodec<RegistryFriendlyByteBuf, ChatterSpeakPayload> = StreamCodec.unit(this)

    override fun type(): CustomPacketPayload.Type<ChatterSpeakPayload> = TYPE
}
