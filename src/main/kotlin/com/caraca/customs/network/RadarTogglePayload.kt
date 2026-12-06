package com.caraca.customs.network

import com.caraca.CaracaCustoms
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation

/**
 * Client → server packet turning the radar of a species on or off, from the crosshair icon of the Caracatron's
 * Progression page.
 *
 * @property species Species to track or stop tracking.
 *
 * @author hadouz01
 * @since 1.10.11
 */
data class RadarTogglePayload(val species: ResourceLocation) : CustomPacketPayload {

    override fun type(): CustomPacketPayload.Type<RadarTogglePayload> = TYPE

    companion object {
        /**
         * Network id of this packet.
         */
        val ID: ResourceLocation = CaracaCustoms.id("radar_toggle")

        /**
         * Payload type used by Fabric to route the packet.
         */
        val TYPE: CustomPacketPayload.Type<RadarTogglePayload> = CustomPacketPayload.Type(ID)

        /**
         * Codec carrying the species identifier.
         */
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, RadarTogglePayload> = StreamCodec.ofMember(
            { payload, buf -> buf.writeResourceLocation(payload.species) },
            { buf -> RadarTogglePayload(buf.readResourceLocation()) }
        )
    }
}
