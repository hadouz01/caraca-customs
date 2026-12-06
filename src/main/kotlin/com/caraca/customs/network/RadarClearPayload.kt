package com.caraca.customs.network

import com.caraca.CaracaCustoms
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation

/**
 * Client → server packet turning off every radar of the player, from the crosshair icon of the Caracatron's
 * Progression page when no Pokémon is selected.
 *
 * @author hadouz01
 * @since 1.10.11
 */
object RadarClearPayload : CustomPacketPayload {

    /**
     * Network id of this packet.
     */
    val ID: ResourceLocation = CaracaCustoms.id("radar_clear")

    /**
     * Payload type used by Fabric to route the packet.
     */
    val TYPE: CustomPacketPayload.Type<RadarClearPayload> = CustomPacketPayload.Type(ID)

    /**
     * Codec with no data, the packet is the message.
     */
    val CODEC: StreamCodec<RegistryFriendlyByteBuf, RadarClearPayload> = StreamCodec.unit(RadarClearPayload)

    override fun type(): CustomPacketPayload.Type<RadarClearPayload> = TYPE
}
