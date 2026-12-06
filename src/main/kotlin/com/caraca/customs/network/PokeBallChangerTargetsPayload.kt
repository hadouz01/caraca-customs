package com.caraca.customs.network

import com.caraca.CaracaCustoms
import net.minecraft.core.UUIDUtil
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.ComponentSerialization
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation
import java.util.UUID

/**
 * Server → client packet with the Pokémon the Poké Ball Changer can move into another ball: the party first, then the
 * PC, box by box. Sent when the changer opens and again after every change.
 *
 * @property targets The Pokémon, in that order.
 * @property boxes Number of boxes in the PC, empty ones included.
 *
 * @author hadouz01
 * @since 1.9.0
 */
data class PokeBallChangerTargetsPayload(val targets: List<Target>, val boxes: Int) : CustomPacketPayload {

    /**
     * One Pokémon of the list.
     *
     * @property id Its id.
     * @property name Its name, nickname included.
     * @property species Species id.
     * @property aspects Its aspects, to draw it and its ball's paint.
     * @property level Level.
     * @property ball Ball it's in now.
     * @property gender Its gender, `male`, `female` or `genderless`.
     * @property box PC box it's in, -1 for the party.
     * @property slot Slot in the party or the box.
     */
    data class Target(
        val id: UUID,
        val name: Component,
        val species: ResourceLocation,
        val aspects: Set<String>,
        val level: Int,
        val ball: ResourceLocation,
        val gender: String,
        val box: Int,
        val slot: Int
    )

    override fun type(): CustomPacketPayload.Type<PokeBallChangerTargetsPayload> = TYPE

    companion object {
        private const val MAX_ASPECT_LENGTH = 256
        private const val MAX_GENDER_LENGTH = 16

        /**
         * Network id of this packet.
         */
        val ID: ResourceLocation = CaracaCustoms.id("poke_ball_changer_targets")

        /**
         * Payload type used by Fabric to route the packet.
         */
        val TYPE: CustomPacketPayload.Type<PokeBallChangerTargetsPayload> = CustomPacketPayload.Type(ID)

        /**
         * Codec carrying every Pokémon.
         */
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, PokeBallChangerTargetsPayload> = StreamCodec.ofMember(
            { payload, buf ->
                buf.writeVarInt(payload.targets.size)
                payload.targets.forEach { target ->
                    UUIDUtil.STREAM_CODEC.encode(buf, target.id)
                    ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, target.name)
                    buf.writeResourceLocation(target.species)
                    buf.writeVarInt(target.aspects.size)
                    target.aspects.forEach { buf.writeUtf(it, MAX_ASPECT_LENGTH) }
                    buf.writeVarInt(target.level)
                    buf.writeResourceLocation(target.ball)
                    buf.writeUtf(target.gender, MAX_GENDER_LENGTH)
                    buf.writeVarInt(target.box)
                    buf.writeVarInt(target.slot)
                }
                buf.writeVarInt(payload.boxes)
            },
            { buf ->
                val targets = List(buf.readVarInt()) {
                    Target(
                        UUIDUtil.STREAM_CODEC.decode(buf),
                        ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf),
                        buf.readResourceLocation(),
                        List(buf.readVarInt()) { buf.readUtf(MAX_ASPECT_LENGTH) }.toSet(),
                        buf.readVarInt(),
                        buf.readResourceLocation(),
                        buf.readUtf(MAX_GENDER_LENGTH),
                        buf.readVarInt(),
                        buf.readVarInt()
                    )
                }
                PokeBallChangerTargetsPayload(targets, buf.readVarInt())
            }
        )
    }
}
