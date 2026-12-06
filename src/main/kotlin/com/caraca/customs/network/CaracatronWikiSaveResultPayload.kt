package com.caraca.customs.network

import com.caraca.CaracaCustoms
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation

/**
 * Server → client packet answering a Wiki guide saved for the world.
 *
 * @property id Guide id.
 * @property error Why it wasn't saved, the end of a `text.caraca_customs.caracatron.wiki.editor.error.*` key, or `null`.
 * @property missingImages Pictures of the guide the world doesn't have yet, which the client sends before saving again.
 *
 * @author hadouz01
 * @since 1.7.12
 */
data class CaracatronWikiSaveResultPayload(val id: String, val error: String?, val missingImages: List<String>) : CustomPacketPayload {

    override fun type(): CustomPacketPayload.Type<CaracatronWikiSaveResultPayload> = TYPE

    companion object {
        /**
         * Network id of this packet.
         */
        val ID: ResourceLocation = CaracaCustoms.id("caracatron_wiki_save_result")

        /**
         * Payload type used by Fabric to route the packet.
         */
        val TYPE: CustomPacketPayload.Type<CaracatronWikiSaveResultPayload> = CustomPacketPayload.Type(ID)

        /**
         * Codec carrying the id, the error and the missing pictures.
         */
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, CaracatronWikiSaveResultPayload> = StreamCodec.ofMember(
            { payload, buf ->
                buf.writeUtf(payload.id, WikiPayloads.MAX_ID)
                buf.writeBoolean(payload.error != null)
                payload.error?.let { buf.writeUtf(it, WikiPayloads.MAX_ID) }
                buf.writeVarInt(payload.missingImages.size)
                payload.missingImages.forEach { buf.writeUtf(it, WikiPayloads.MAX_ID) }
            },
            { buf ->
                CaracatronWikiSaveResultPayload(
                    buf.readUtf(WikiPayloads.MAX_ID),
                    if (buf.readBoolean()) buf.readUtf(WikiPayloads.MAX_ID) else null,
                    List(buf.readVarInt()) { buf.readUtf(WikiPayloads.MAX_ID) }
                )
            }
        )
    }
}
