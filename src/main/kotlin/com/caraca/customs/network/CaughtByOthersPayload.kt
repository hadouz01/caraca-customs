package com.caraca.customs.network

import com.caraca.CaracaCustoms
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation

/**
 * Server → client packet with the species caught by any other player, kept by the client so the Catch Indicator's mark
 * can be drawn next to the names of wild Pokémon.
 *
 * @property species Species caught by someone else, like `cobblemon:bulbasaur`.
 *
 * @author hadouz01
 * @since 1.10.10
 */
data class CaughtByOthersPayload(val species: Set<ResourceLocation>) : CustomPacketPayload {

    override fun type(): CustomPacketPayload.Type<CaughtByOthersPayload> = TYPE

    companion object {
        /**
         * Network id of this packet.
         */
        val ID: ResourceLocation = CaracaCustoms.id("caught_by_others")

        /**
         * Payload type used by Fabric to route the packet.
         */
        val TYPE: CustomPacketPayload.Type<CaughtByOthersPayload> = CustomPacketPayload.Type(ID)

        /**
         * Codec carrying the species identifiers.
         */
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, CaughtByOthersPayload> = StreamCodec.ofMember(
            { payload, buf -> buf.writeCollection(payload.species) { out, id -> out.writeResourceLocation(id) } },
            { buf -> CaughtByOthersPayload(buf.readCollection(::HashSet) { it.readResourceLocation() }) }
        )
    }
}
