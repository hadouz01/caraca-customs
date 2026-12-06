package com.caraca.customs.network

import com.caraca.CaracaCustoms
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation

/**
 * One natural spawn of a species, simplified for the Caracatron 3000. Biomes and structures keep their raw identifiers,
 * tags prefixed with `#`, so the client can translate them.
 *
 * @property bucket Spawn bucket: `common`, `uncommon`, `rare` or `ultra-rare`.
 * @property position Spawnable position type, like `grounded`, `submerged` or `fishing`.
 * @property isHerd Whether the species spawns as part of a herd.
 * @property weight Spawn weight inside the bucket.
 * @property biomes Biomes or biome tags the spawn needs, empty for anywhere.
 * @property excludedBiomes Biomes or biome tags the spawn avoids.
 * @property timeRange Named time range, like `day`, or empty for any time.
 * @property weather `rain`, `thunder`, `clear` or empty for any weather.
 * @property canSeeSky Whether it needs (`true`) or avoids (`false`) the open sky, `null` for both.
 * @property minY Lowest spawn height, `null` for none.
 * @property maxY Highest spawn height, `null` for none.
 * @property structures Structures or structure tags the spawn needs.
 * @property levels Level range written in the spawn file, `null` when it has none.
 *
 * @author hadouz01
 * @since 1.7.0
 */
data class CaracatronSpawnEntry(
    val bucket: String,
    val position: String,
    val isHerd: Boolean,
    val weight: Float,
    val biomes: List<String>,
    val excludedBiomes: List<String>,
    val timeRange: String,
    val weather: String,
    val canSeeSky: Boolean?,
    val minY: Int?,
    val maxY: Int?,
    val structures: List<String>,
    val levels: IntRange?
) {
    /**
     * Writes this entry to a buffer.
     *
     * @param buf Buffer to write to.
     */
    fun write(buf: FriendlyByteBuf) {
        buf.writeUtf(bucket)
        buf.writeUtf(position)
        buf.writeBoolean(isHerd)
        buf.writeFloat(weight)
        buf.writeCollection(biomes, FriendlyByteBuf::writeUtf)
        buf.writeCollection(excludedBiomes, FriendlyByteBuf::writeUtf)
        buf.writeUtf(timeRange)
        buf.writeUtf(weather)
        buf.writeNullable(canSeeSky, FriendlyByteBuf::writeBoolean)
        buf.writeNullable(minY, FriendlyByteBuf::writeVarInt)
        buf.writeNullable(maxY, FriendlyByteBuf::writeVarInt)
        buf.writeCollection(structures, FriendlyByteBuf::writeUtf)
        buf.writeNullable(levels) { out, range ->
            out.writeVarInt(range.first)
            out.writeVarInt(range.last)
        }
    }

    companion object {
        /**
         * Reads an entry written by [write].
         *
         * @param buf Source buffer.
         * @return The decoded entry.
         */
        fun read(buf: FriendlyByteBuf): CaracatronSpawnEntry = CaracatronSpawnEntry(
            bucket = buf.readUtf(),
            position = buf.readUtf(),
            isHerd = buf.readBoolean(),
            weight = buf.readFloat(),
            biomes = buf.readList(FriendlyByteBuf::readUtf),
            excludedBiomes = buf.readList(FriendlyByteBuf::readUtf),
            timeRange = buf.readUtf(),
            weather = buf.readUtf(),
            canSeeSky = buf.readNullable(FriendlyByteBuf::readBoolean),
            minY = buf.readNullable(FriendlyByteBuf::readVarInt),
            maxY = buf.readNullable(FriendlyByteBuf::readVarInt),
            structures = buf.readList(FriendlyByteBuf::readUtf),
            levels = buf.readNullable { it.readVarInt()..it.readVarInt() }
        )
    }
}

/**
 * One ingredient of the Poké Snack recipe, shown on the Caracatron's snack tab.
 *
 * @property item Item identifier, the first item that fits the ingredient.
 * @property count How many slots of the recipe take it.
 * @property foods Whether the ingredient accepts several items that are all foods, shown as one name.
 *
 * @author hadouz01
 * @since 1.7.1
 */
data class CaracatronSnackIngredient(val item: ResourceLocation, val count: Int, val foods: Boolean = false) {

    /**
     * Writes this ingredient to a buffer.
     *
     * @param buf Buffer to write to.
     */
    fun write(buf: FriendlyByteBuf) {
        buf.writeResourceLocation(item)
        buf.writeVarInt(count)
        buf.writeBoolean(foods)
    }

    companion object {
        /**
         * Reads an ingredient written by [write].
         *
         * @param buf Source buffer.
         * @return The decoded ingredient.
         */
        fun read(buf: FriendlyByteBuf): CaracatronSnackIngredient = CaracatronSnackIngredient(
            item = buf.readResourceLocation(),
            count = buf.readVarInt(),
            foods = buf.readBoolean()
        )
    }
}

/**
 * A Poké Snack seasoning that attracts a species, shown on the Caracatron's snack tab.
 *
 * @property item Seasoning item identifier.
 * @property effect Bait effect that matches the species: `typing`, `egg_group`, `ev` or `rarity_bucket`.
 * @property target What the effect matched: the type, egg group or stat name, empty for `rarity_bucket`.
 * @property value Weight multiplier of `typing` and `egg_group` effects, or the lure tier of `rarity_bucket` effects.
 *
 * @author hadouz01
 * @since 1.7.1
 */
data class CaracatronSnackSeasoning(val item: ResourceLocation, val effect: String, val target: String, val value: Float) {

    /**
     * Writes this seasoning to a buffer.
     *
     * @param buf Buffer to write to.
     */
    fun write(buf: FriendlyByteBuf) {
        buf.writeResourceLocation(item)
        buf.writeUtf(effect)
        buf.writeUtf(target)
        buf.writeFloat(value)
    }

    companion object {
        /**
         * Reads a seasoning written by [write].
         *
         * @param buf Source buffer.
         * @return The decoded seasoning.
         */
        fun read(buf: FriendlyByteBuf): CaracatronSnackSeasoning = CaracatronSnackSeasoning(
            item = buf.readResourceLocation(),
            effect = buf.readUtf(),
            target = buf.readUtf(),
            value = buf.readFloat()
        )
    }
}

/**
 * A recipe making an item, for the Caracatron's snack tab tooltips and materials page.
 *
 * @property type Recipe type, like `minecraft:crafting`.
 * @property ingredients Ingredients, counted by how many slots take them.
 * @property width Columns of [grid].
 * @property grid Slots row by row, `null` for empty ones. Crafting table and Campfire Pot recipes always fill a 3 × 3
 * grid, shaped ones keeping their layout from the top left; the others list their ingredients in rows of 3.
 * @property count How many items the recipe makes.
 * @property alternatives Every item each grid slot accepts when it accepts several (a tag), empty for the other slots.
 *
 * @author hadouz01
 * @since 1.7.6
 */
data class CaracatronRecipe(
    val type: String,
    val ingredients: List<CaracatronSnackIngredient>,
    val width: Int,
    val grid: List<ResourceLocation?>,
    val count: Int,
    val alternatives: List<List<ResourceLocation>> = emptyList()
) {

    /**
     * Writes this recipe to a buffer.
     *
     * @param buf Buffer to write to.
     */
    fun write(buf: FriendlyByteBuf) {
        buf.writeUtf(type)
        buf.writeCollection(ingredients) { out, ingredient -> ingredient.write(out) }
        buf.writeVarInt(width)
        buf.writeCollection(grid) { out, slot -> out.writeNullable(slot) { slotOut, id -> slotOut.writeResourceLocation(id) } }
        buf.writeVarInt(count)
        buf.writeCollection(alternatives) { out, slot -> out.writeCollection(slot) { slotOut, id -> slotOut.writeResourceLocation(id) } }
    }

    companion object {
        /**
         * Reads a recipe written by [write].
         *
         * @param buf Source buffer.
         * @return The decoded recipe.
         */
        fun read(buf: FriendlyByteBuf): CaracatronRecipe = CaracatronRecipe(
            type = buf.readUtf(),
            ingredients = buf.readList(CaracatronSnackIngredient::read),
            width = buf.readVarInt(),
            grid = buf.readList { it.readNullable { slot -> slot.readResourceLocation() } },
            count = buf.readVarInt(),
            alternatives = buf.readList { slot -> slot.readList { id -> id.readResourceLocation() } }
        )
    }
}

/**
 * How to get an item of the Poké Snack tab, shown when hovering it.
 *
 * @property item Item identifier.
 * @property growsEverywhere Whether it's a berry growing naturally in every Overworld biome.
 * @property biomes Overworld biomes where the berry grows naturally, empty when it doesn't or grows everywhere.
 * @property mutations Pairs of berries that, planted side by side, can grow it.
 * @property recipes Every recipe making the item, the main one first (crafting table, shaped, then by id). Empty when
 * nothing makes it.
 *
 * @author hadouz01
 * @since 1.7.4
 */
data class CaracatronItemSource(
    val item: ResourceLocation,
    val growsEverywhere: Boolean,
    val biomes: List<ResourceLocation>,
    val mutations: List<Pair<ResourceLocation, ResourceLocation>>,
    val recipes: List<CaracatronRecipe>
) {

    /**
     * Writes this source to a buffer.
     *
     * @param buf Buffer to write to.
     */
    fun write(buf: FriendlyByteBuf) {
        buf.writeResourceLocation(item)
        buf.writeBoolean(growsEverywhere)
        buf.writeCollection(biomes) { out, id -> out.writeResourceLocation(id) }
        buf.writeCollection(mutations) { out, (first, second) ->
            out.writeResourceLocation(first)
            out.writeResourceLocation(second)
        }
        buf.writeCollection(recipes) { out, recipe -> recipe.write(out) }
    }

    companion object {
        /**
         * Reads a source written by [write].
         *
         * @param buf Source buffer.
         * @return The decoded source.
         */
        fun read(buf: FriendlyByteBuf): CaracatronItemSource = CaracatronItemSource(
            item = buf.readResourceLocation(),
            growsEverywhere = buf.readBoolean(),
            biomes = buf.readList { it.readResourceLocation() },
            mutations = buf.readList { it.readResourceLocation() to it.readResourceLocation() },
            recipes = buf.readList(CaracatronRecipe::read)
        )
    }
}

/**
 * Server → client packet answering a [CaracatronSpawnRequestPayload] with the species' spawn pool and how to attract it
 * with a Poké Snack.
 *
 * @property species Species the spawns belong to.
 * @property form Form the spawns belong to when it has a slot of its own, empty for the species' slot.
 * @property firstTier First tier the species spawns in, or `0` when no tier lets it spawn.
 * @property tierMultiplier Spawn rate multiplier at the tier shown on the screen.
 * @property tierLevels Levels natural spawns roll at that tier, `null` while tier spawn levels are off.
 * @property entries Every natural spawn of the species.
 * @property snackRecipe Campfire Pot recipe of the Poké Snack, `null` when none was found.
 * @property baitRecipe Campfire Pot recipe of the Poké Bait (fishing bait), `null` when none was found.
 * @property snackSeasonings Seasonings whose bait effects favor the species.
 * @property itemSources How to get every item of the Poké Snack tab.
 * @property evolutions Every evolution of the species' evolution line, from its first stage.
 *
 * @author hadouz01
 * @since 1.7.0
 */
data class CaracatronSpawnInfoPayload(
    val species: ResourceLocation,
    val form: String,
    val firstTier: Int,
    val tierMultiplier: Float,
    val tierLevels: IntRange?,
    val entries: List<CaracatronSpawnEntry>,
    val snackRecipe: CaracatronRecipe?,
    val baitRecipe: CaracatronRecipe?,
    val snackSeasonings: List<CaracatronSnackSeasoning>,
    val itemSources: List<CaracatronItemSource>,
    val evolutions: List<CaracatronEvolutionStep>
) : CustomPacketPayload {

    override fun type(): CustomPacketPayload.Type<CaracatronSpawnInfoPayload> = TYPE

    private fun write(buf: RegistryFriendlyByteBuf) {
        buf.writeResourceLocation(species)
        buf.writeUtf(form)
        buf.writeVarInt(firstTier)
        buf.writeFloat(tierMultiplier)
        buf.writeNullable(tierLevels) { out, range ->
            out.writeVarInt(range.first)
            out.writeVarInt(range.last)
        }
        buf.writeCollection(entries) { out, entry -> entry.write(out) }
        buf.writeNullable(snackRecipe) { out, recipe -> recipe.write(out) }
        buf.writeNullable(baitRecipe) { out, recipe -> recipe.write(out) }
        buf.writeCollection(snackSeasonings) { out, seasoning -> seasoning.write(out) }
        buf.writeCollection(itemSources) { out, source -> source.write(out) }
        buf.writeCollection(evolutions) { out, step -> step.write(out) }
    }

    companion object {
        /**
         * Unique network identifier for this packet.
         */
        val ID: ResourceLocation = CaracaCustoms.id("caracatron_spawn_info")

        /**
         * Payload type definition used by the Fabric registry to route incoming bytes.
         */
        val TYPE: CustomPacketPayload.Type<CaracatronSpawnInfoPayload> = CustomPacketPayload.Type(ID)

        /**
         * Codec writing the tier data, every spawn entry, the Poké Snack data and the evolution line.
         */
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, CaracatronSpawnInfoPayload> = StreamCodec.ofMember(
            CaracatronSpawnInfoPayload::write,
            ::read
        )

        private fun read(buf: RegistryFriendlyByteBuf): CaracatronSpawnInfoPayload = CaracatronSpawnInfoPayload(
            species = buf.readResourceLocation(),
            form = buf.readUtf(),
            firstTier = buf.readVarInt(),
            tierMultiplier = buf.readFloat(),
            tierLevels = buf.readNullable { it.readVarInt()..it.readVarInt() },
            entries = buf.readList(CaracatronSpawnEntry::read),
            snackRecipe = buf.readNullable(CaracatronRecipe::read),
            baitRecipe = buf.readNullable(CaracatronRecipe::read),
            snackSeasonings = buf.readList(CaracatronSnackSeasoning::read),
            itemSources = buf.readList(CaracatronItemSource::read),
            evolutions = buf.readList(CaracatronEvolutionStep::read)
        )
    }
}
