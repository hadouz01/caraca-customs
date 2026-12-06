package com.caraca.customs.network

import com.caraca.CaracaCustoms
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation

/**
 * Server → client packet opening the Caracatron 3000 screen with the player's tier progress.
 *
 * @property tier Tier shown on the screen: the world's when [isShared], otherwise the player's own.
 * @property tierCount Amount of tiers configured.
 * @property isShared Whether the player progresses through the shared tiers.
 * @property speciesTiers Every implemented species mapped to the tier it belongs to.
 * @property ownCaught Species registered as caught in the player's own Pokédex.
 * @property ownForms Slots the player caught of each species with regional forms: the form names, empty for the species'
 * own slot ([com.caraca.customs.caracatron.CaracatronForms]).
 * @property worldCaught Species in the shared pool, empty when the player doesn't share tiers.
 * @property othersCaught Species caught by any other player, shared tiers or not.
 * @property pastureLoot Pasture Loot's settings, or `null` when the server doesn't have it.
 * @property naturalBerries Items of the berries that grow naturally, listed first by the materials page search.
 * @property mobDrops Native drops of every Mobmon mob, by species, listed only on the drops page.
 *
 * @author hadouz01
 * @since 1.7.0
 */
data class CaracatronOpenPayload(
    val tier: Int,
    val tierCount: Int,
    val isShared: Boolean,
    val speciesTiers: Map<ResourceLocation, Int>,
    val ownCaught: Set<ResourceLocation>,
    val ownForms: Map<ResourceLocation, Set<String>>,
    val worldCaught: Set<ResourceLocation>,
    val othersCaught: Set<ResourceLocation>,
    val pastureLoot: CaracatronPastureLoot?,
    val naturalBerries: Set<ResourceLocation>,
    val mobDrops: Map<ResourceLocation, List<CaracatronMobDrop>>
) : CustomPacketPayload {

    override fun type(): CustomPacketPayload.Type<CaracatronOpenPayload> = TYPE

    private fun write(buf: RegistryFriendlyByteBuf) {
        buf.writeVarInt(tier)
        buf.writeVarInt(tierCount)
        buf.writeBoolean(isShared)
        buf.writeMap(speciesTiers, { out, id -> out.writeResourceLocation(id) }, { out, value -> out.writeVarInt(value) })
        buf.writeCollection(ownCaught) { out, id -> out.writeResourceLocation(id) }
        buf.writeMap(ownForms, { out, id -> out.writeResourceLocation(id) }, { out, forms -> out.writeCollection(forms) { inner, form -> inner.writeUtf(form) } })
        buf.writeCollection(worldCaught) { out, id -> out.writeResourceLocation(id) }
        buf.writeCollection(othersCaught) { out, id -> out.writeResourceLocation(id) }
        buf.writeNullable(pastureLoot) { out, settings ->
            out.writeDouble(settings.chancePerMinute)
            out.writeCollection(settings.blacklist) { inner, id -> inner.writeResourceLocation(id) }
        }
        buf.writeCollection(naturalBerries) { out, id -> out.writeResourceLocation(id) }
        buf.writeMap(mobDrops, { out, id -> out.writeResourceLocation(id) }, { out, drops ->
            out.writeCollection(drops) { inner, drop ->
                inner.writeResourceLocation(drop.item)
                inner.writeFloat(drop.chance)
                inner.writeVarInt(drop.min)
                inner.writeVarInt(drop.max)
            }
        })
    }

    companion object {
        /**
         * Unique network identifier for this packet.
         */
        val ID: ResourceLocation = CaracaCustoms.id("caracatron_open")

        /**
         * Payload type definition used by the Fabric registry to route incoming bytes.
         */
        val TYPE: CustomPacketPayload.Type<CaracatronOpenPayload> = CustomPacketPayload.Type(ID)

        /**
         * Codec writing the tier, the species tiers, the caught lists and forms, Pasture Loot's settings, the natural berries and the mob drops.
         */
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, CaracatronOpenPayload> = StreamCodec.ofMember(
            CaracatronOpenPayload::write,
            ::read
        )

        private fun read(buf: RegistryFriendlyByteBuf): CaracatronOpenPayload = CaracatronOpenPayload(
            tier = buf.readVarInt(),
            tierCount = buf.readVarInt(),
            isShared = buf.readBoolean(),
            speciesTiers = buf.readMap({ it.readResourceLocation() }, { it.readVarInt() }),
            ownCaught = buf.readCollection(::HashSet) { it.readResourceLocation() },
            ownForms = buf.readMap({ it.readResourceLocation() }, { input -> input.readCollection(::HashSet) { it.readUtf() } }),
            worldCaught = buf.readCollection(::HashSet) { it.readResourceLocation() },
            othersCaught = buf.readCollection(::HashSet) { it.readResourceLocation() },
            pastureLoot = buf.readNullable { input ->
                CaracatronPastureLoot(input.readDouble(), input.readCollection(::HashSet) { it.readResourceLocation() })
            },
            naturalBerries = buf.readCollection(::HashSet) { it.readResourceLocation() },
            mobDrops = buf.readMap({ it.readResourceLocation() }, { input ->
                input.readList { CaracatronMobDrop(it.readResourceLocation(), it.readFloat(), it.readVarInt(), it.readVarInt()) }
            })
        )
    }
}

/**
 * Settings of the Pasture Loot mod on the server, for the Caracatron's drops page.
 *
 * @property chancePerMinute Chance (0 to 1) each pastured Pokémon drops an item each minute, or a negative number when
 * unknown.
 * @property blacklist Items pastures never drop.
 *
 * @author hadouz01
 * @since 1.7.5
 */
data class CaracatronPastureLoot(val chancePerMinute: Double, val blacklist: Set<ResourceLocation>)

/**
 * One native drop of a Mobmon mob, worked out by rolling the mob's loot table.
 *
 * @property item Dropped item.
 * @property chance Chance it drops on a kill, from 0 to 100.
 * @property min Fewest dropped at once.
 * @property max Most dropped at once.
 *
 * @author hadouz01
 * @since 1.10.3
 */
data class CaracatronMobDrop(val item: ResourceLocation, val chance: Float, val min: Int, val max: Int)
