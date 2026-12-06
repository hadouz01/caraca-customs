package com.caraca.customs.network

import com.caraca.CaracaCustoms
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation

/**
 * Server → client packet starting the Wiki guides of the world over, sent when a player joins: it forgets the guides of
 * the last world and hides the ones deleted for this one. Each guide saved for the world follows in its own
 * [CaracatronWikiGuidePayload].
 *
 * @property removed Guides deleted for the world, by id.
 *
 * @author hadouz01
 * @since 1.7.12
 */
data class CaracatronWikiSyncPayload(val removed: List<String>) : CustomPacketPayload {

    override fun type(): CustomPacketPayload.Type<CaracatronWikiSyncPayload> = TYPE

    companion object {
        /**
         * Network id of this packet.
         */
        val ID: ResourceLocation = CaracaCustoms.id("caracatron_wiki_sync")

        /**
         * Payload type used by Fabric to route the packet.
         */
        val TYPE: CustomPacketPayload.Type<CaracatronWikiSyncPayload> = CustomPacketPayload.Type(ID)

        /**
         * Codec carrying the deleted ids.
         */
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, CaracatronWikiSyncPayload> = StreamCodec.ofMember(
            { payload, buf ->
                buf.writeVarInt(payload.removed.size)
                payload.removed.forEach { buf.writeUtf(it, WikiPayloads.MAX_ID) }
            },
            { buf -> CaracatronWikiSyncPayload(List(buf.readVarInt()) { buf.readUtf(WikiPayloads.MAX_ID) }) }
        )
    }
}
