package com.caraca.customs.network

import com.caraca.CaracaCustoms
import net.minecraft.core.UUIDUtil
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation
import java.util.UUID

/**
 * Client → server packet confirming the Poké Ball Changer: the Pokémon picked goes into the ball of the menu's slot.
 *
 * @property pokemon Id of the Pokémon picked.
 *
 * @author hadouz01
 * @since 1.9.0
 */
data class PokeBallChangePayload(val pokemon: UUID) : CustomPacketPayload {

    override fun type(): CustomPacketPayload.Type<PokeBallChangePayload> = TYPE

    companion object {
        /**
         * Network id of this packet.
         */
        val ID: ResourceLocation = CaracaCustoms.id("poke_ball_change")

        /**
         * Payload type used by Fabric to route the packet.
         */
        val TYPE: CustomPacketPayload.Type<PokeBallChangePayload> = CustomPacketPayload.Type(ID)

        /**
         * Codec carrying the Pokémon's id.
         */
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, PokeBallChangePayload> = StreamCodec.ofMember(
            { payload, buf -> UUIDUtil.STREAM_CODEC.encode(buf, payload.pokemon) },
            { buf -> PokeBallChangePayload(UUIDUtil.STREAM_CODEC.decode(buf)) }
        )
    }
}
