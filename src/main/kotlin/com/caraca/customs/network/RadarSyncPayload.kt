package com.caraca.customs.network

import com.caraca.CaracaCustoms
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.phys.Vec3

/**
 * Server → client packet with a player's radar: the species being tracked, the ones on infinite mode and the beams over
 * the Pokémon the radar found. Sent whole on join and after every change.
 *
 * @property tracked Species the player is tracking.
 * @property infinite Tracked species whose radar never ends.
 * @property beams Every Pokémon the radar found, where a beam goes up to the sky.
 *
 * @author hadouz01
 * @since 1.10.11
 */
data class RadarSyncPayload(val tracked: List<ResourceLocation>, val infinite: List<ResourceLocation>, val beams: List<Beam>) : CustomPacketPayload {

    /**
     * A beam of the radar.
     *
     * @property pos Position of the Pokémon.
     * @property color RGB color of the beam, the same as the Pokémon's name in the chat.
     */
    data class Beam(val pos: Vec3, val color: Int)

    override fun type(): CustomPacketPayload.Type<RadarSyncPayload> = TYPE

    companion object {
        /**
         * Network id of this packet.
         */
        val ID: ResourceLocation = CaracaCustoms.id("radar_sync")

        /**
         * Payload type used by Fabric to route the packet.
         */
        val TYPE: CustomPacketPayload.Type<RadarSyncPayload> = CustomPacketPayload.Type(ID)

        /**
         * Codec carrying the tracked species and the beam positions.
         */
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, RadarSyncPayload> = StreamCodec.ofMember(
            { payload, buf ->
                buf.writeCollection(payload.tracked) { out, id -> out.writeResourceLocation(id) }
                buf.writeCollection(payload.infinite) { out, id -> out.writeResourceLocation(id) }
                buf.writeCollection(payload.beams) { out, beam ->
                    out.writeDouble(beam.pos.x)
                    out.writeDouble(beam.pos.y)
                    out.writeDouble(beam.pos.z)
                    out.writeInt(beam.color)
                }
            },
            { buf ->
                RadarSyncPayload(
                    buf.readList { it.readResourceLocation() },
                    buf.readList { it.readResourceLocation() },
                    buf.readList { Beam(Vec3(it.readDouble(), it.readDouble(), it.readDouble()), it.readInt()) }
                )
            }
        )
    }
}
