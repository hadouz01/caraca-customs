package com.caraca.customs.stored

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import io.netty.buffer.ByteBuf
import net.minecraft.core.UUIDUtil
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import java.util.UUID

/**
 * A Pokémon kept inside its Poké Ball item after being sent from the PC to the inventory. The whole Pokémon goes along
 * as Cobblemon saves it, plus who sent it, so letting it out in someone else's hands works like a trade.
 *
 * @property pokemon The Pokémon, as Cobblemon's NBT.
 * @property sender Player who sent it to the inventory.
 *
 * @author hadouz01
 * @since 1.10.5
 */
data class StoredPokemon(val pokemon: CompoundTag, val sender: UUID) {

    companion object {
        /**
         * Codec saving it with the item.
         */
        val CODEC: Codec<StoredPokemon> = RecordCodecBuilder.create { instance ->
            instance.group(
                CompoundTag.CODEC.fieldOf("pokemon").forGetter(StoredPokemon::pokemon),
                UUIDUtil.CODEC.fieldOf("sender").forGetter(StoredPokemon::sender)
            ).apply(instance, ::StoredPokemon)
        }

        /**
         * Codec sending it to clients, which need it for the tooltip.
         */
        val STREAM_CODEC: StreamCodec<ByteBuf, StoredPokemon> = StreamCodec.composite(
            ByteBufCodecs.COMPOUND_TAG, StoredPokemon::pokemon,
            UUIDUtil.STREAM_CODEC, StoredPokemon::sender,
            ::StoredPokemon
        )
    }
}
