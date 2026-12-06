package com.caraca.customs.network

import com.caraca.CaracaCustoms
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation

/**
 * Client → server packet changing the Caracatron scan speed from its side panel. The server only takes it from the
 * singleplayer host or an operator, since the speed is the server's setting.
 *
 * @property speed New scan speed.
 *
 * @author hadouz01
 * @since 1.7.11
 */
data class CaracatronScanSpeedPayload(val speed: Int) : CustomPacketPayload {

    override fun type(): CustomPacketPayload.Type<CaracatronScanSpeedPayload> = TYPE

    companion object {
        /**
         * Network id of this packet.
         */
        val ID: ResourceLocation = CaracaCustoms.id("caracatron_scan_speed")

        /**
         * Payload type used by Fabric to route the packet.
         */
        val TYPE: CustomPacketPayload.Type<CaracatronScanSpeedPayload> = CustomPacketPayload.Type(ID)

        /**
         * Codec carrying the speed.
         */
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, CaracatronScanSpeedPayload> = StreamCodec.ofMember(
            { payload, buf -> buf.writeVarInt(payload.speed) },
            { buf -> CaracatronScanSpeedPayload(buf.readVarInt()) }
        )
    }
}
