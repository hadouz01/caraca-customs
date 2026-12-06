package com.caraca.customs.network

import com.caraca.CaracaCustoms
import net.minecraft.core.UUIDUtil
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation
import java.util.UUID

/**
 * Client → server packet of the PC's "Send to Inventory" button: the picked Pokémon goes into its ball, in the inventory.
 *
 * @property pokemon Id of the Pokémon picked.
 * @property box Its PC box, or -1 for the party.
 * @property slot Its slot in that box or in the party.
 *
 * @author hadouz01
 * @since 1.10.5
 */
data class StoredPokemonSendPayload(val pokemon: UUID, val box: Int, val slot: Int) : CustomPacketPayload {

    override fun type(): CustomPacketPayload.Type<StoredPokemonSendPayload> = TYPE

    companion object {
        /**
         * Box number standing for the party.
         */
        const val PARTY_BOX = -1

        /**
         * Network id of this packet.
         */
        val ID: ResourceLocation = CaracaCustoms.id("stored_pokemon_send")

        /**
         * Payload type used by Fabric to route the packet.
         */
        val TYPE: CustomPacketPayload.Type<StoredPokemonSendPayload> = CustomPacketPayload.Type(ID)

        /**
         * Codec carrying the Pokémon's id and where it is.
         */
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, StoredPokemonSendPayload> = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, StoredPokemonSendPayload::pokemon,
            ByteBufCodecs.VAR_INT, StoredPokemonSendPayload::box,
            ByteBufCodecs.VAR_INT, StoredPokemonSendPayload::slot,
            ::StoredPokemonSendPayload
        )
    }
}
