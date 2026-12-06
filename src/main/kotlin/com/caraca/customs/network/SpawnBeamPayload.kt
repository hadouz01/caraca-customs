package com.caraca.customs.network

import com.caraca.CaracaCustoms
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.phys.Vec3

/**
 * Server → client packet with the Pokémon a player highlighted from a spawn alert, where a see-through beam goes up to the
 * sky. Sent whole every half second while any is highlighted, and once empty when the last one ends.
 *
 * @property positions Where each highlighted Pokémon is.
 *
 * @author hadouz01
 * @since 1.10.11
 */
data class SpawnBeamPayload(val positions: List<Vec3>) : CustomPacketPayload {

    override fun type(): CustomPacketPayload.Type<SpawnBeamPayload> = TYPE

    companion object {
        /**
         * Network id of this packet.
         */
        val ID: ResourceLocation = CaracaCustoms.id("spawn_beam")

        /**
         * Payload type used by Fabric to route the packet.
         */
        val TYPE: CustomPacketPayload.Type<SpawnBeamPayload> = CustomPacketPayload.Type(ID)

        /**
         * Codec carrying the beam positions.
         */
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, SpawnBeamPayload> = StreamCodec.ofMember(
            { payload, buf ->
                buf.writeCollection(payload.positions) { out, pos ->
                    out.writeDouble(pos.x)
                    out.writeDouble(pos.y)
                    out.writeDouble(pos.z)
                }
            },
            { buf -> SpawnBeamPayload(buf.readList { Vec3(it.readDouble(), it.readDouble(), it.readDouble()) }) }
        )
    }
}
