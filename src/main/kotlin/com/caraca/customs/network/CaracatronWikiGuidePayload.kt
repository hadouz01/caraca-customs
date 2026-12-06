package com.caraca.customs.network

import com.caraca.CaracaCustoms
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation

/**
 * Server → client packet with one Wiki guide of the world: saved, deleted, or back to the one under it.
 *
 * @property id Guide id.
 * @property json Guide saved for the world, `null` when it was deleted or reset.
 * @property removed Whether the guide was deleted for the world, which hides every guide with this id.
 *
 * @author hadouz01
 * @since 1.7.12
 */
data class CaracatronWikiGuidePayload(val id: String, val json: String?, val removed: Boolean) : CustomPacketPayload {

    override fun type(): CustomPacketPayload.Type<CaracatronWikiGuidePayload> = TYPE

    companion object {
        /**
         * Network id of this packet.
         */
        val ID: ResourceLocation = CaracaCustoms.id("caracatron_wiki_guide")

        /**
         * Payload type used by Fabric to route the packet.
         */
        val TYPE: CustomPacketPayload.Type<CaracatronWikiGuidePayload> = CustomPacketPayload.Type(ID)

        /**
         * Codec carrying the id, the guide and whether it was deleted.
         */
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, CaracatronWikiGuidePayload> = StreamCodec.ofMember(
            { payload, buf ->
                buf.writeUtf(payload.id, WikiPayloads.MAX_ID)
                buf.writeBoolean(payload.json != null)
                payload.json?.let { buf.writeUtf(it, WikiPayloads.MAX_GUIDE) }
                buf.writeBoolean(payload.removed)
            },
            { buf ->
                CaracatronWikiGuidePayload(
                    buf.readUtf(WikiPayloads.MAX_ID),
                    if (buf.readBoolean()) buf.readUtf(WikiPayloads.MAX_GUIDE) else null,
                    buf.readBoolean()
                )
            }
        )
    }
}
