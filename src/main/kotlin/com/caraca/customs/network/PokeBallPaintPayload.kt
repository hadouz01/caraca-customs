package com.caraca.customs.network

import com.caraca.CaracaCustoms
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation

/**
 * Client → server packet confirming the Poké Ball Painter's paint, with the sparkle picked on the screen. The colors
 * come from the Apricorns in the menu, so the server reads them itself.
 *
 * @property sparkle Sparkle picked, empty to keep the base ball's.
 *
 * @author hadouz01
 * @since 1.9.0
 */
data class PokeBallPaintPayload(val sparkle: String) : CustomPacketPayload {

    override fun type(): CustomPacketPayload.Type<PokeBallPaintPayload> = TYPE

    companion object {
        private const val MAX_LENGTH = 64

        /**
         * Network id of this packet.
         */
        val ID: ResourceLocation = CaracaCustoms.id("poke_ball_paint")

        /**
         * Payload type used by Fabric to route the packet.
         */
        val TYPE: CustomPacketPayload.Type<PokeBallPaintPayload> = CustomPacketPayload.Type(ID)

        /**
         * Codec carrying the sparkle.
         */
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, PokeBallPaintPayload> = StreamCodec.ofMember(
            { payload, buf -> buf.writeUtf(payload.sparkle, MAX_LENGTH) },
            { buf -> PokeBallPaintPayload(buf.readUtf(MAX_LENGTH)) }
        )
    }
}
