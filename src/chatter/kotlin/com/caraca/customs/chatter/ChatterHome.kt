package com.caraca.customs.chatter

import com.cobblemon.mod.common.pokemon.Pokemon
import net.minecraft.core.BlockPos
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.StringTag
import net.minecraft.nbt.Tag
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import kotlin.math.abs

/**
 * The trainer's home: [RADIUS] blocks around and [HEIGHT] blocks above and below the bed they respawn at, in its
 * dimension. Lines about home ask for `home: inside`; the other lines about beds and furniture are written as someone
 * else's place.
 *
 * Other trainers whose respawn bed is inside the area live there too (`housemate`). While home, a Pokémon remembers up
 * to [MAX_MEMORIES] things it saw there ([THINGS]), kept in its own data, to miss them while away (`home_memory`).
 *
 * @author hadouz01
 * @since 1.8.0
 */
object ChatterHome {

    private const val RADIUS = 20
    private const val HEIGHT = 10
    private const val MAX_MEMORIES = 20
    private const val KEY = "caraca_chatter_home"

    /**
     * Things worth missing: block groups ([ChatterBlocks]) and mob kinds a home can have.
     */
    val THINGS = setOf(
        "bed", "furnace", "campfire", "torch", "coal", "lantern", "cauldron", "barrel", "chest", "crafting_table", "bookshelf",
        "enchanting_table", "brewing_stand", "carpet", "wool", "window", "aquarium", "potted_plant", "flowers", "farmland", "crops",
        "berries", "apricorns", "composter", "beehive", "music", "painting", "item_frame", "armor_stand", "candle", "stairs",
        "fence", "door", "metal", "redstone", "lightning_rod", "copper", "snow", "ice", "water", "lava", "hay", "cake", "pc",
        "healer", "pasture", "glass", "cat", "wolf", "parrot", "cow", "sheep", "pig", "chicken", "horse", "villager"
    )

    /**
     * Where a trainer's respawn bed is, when it's in this world.
     *
     * @param player Trainer.
     * @param level World the Pokémon is in.
     */
    fun bedOf(player: ServerPlayer, level: ServerLevel): BlockPos? =
        player.respawnPosition?.takeIf { player.respawnDimension == level.dimension() }

    /**
     * Whether a spot is inside the home around a bed.
     *
     * @param bed The bed.
     * @param pos Spot to check.
     */
    fun isInside(bed: BlockPos, pos: BlockPos): Boolean =
        abs(pos.x - bed.x) <= RADIUS && abs(pos.z - bed.z) <= RADIUS && abs(pos.y - bed.y) <= HEIGHT

    /**
     * Other online trainers whose respawn bed is inside this trainer's home.
     *
     * @param player Trainer.
     * @param level World the Pokémon is in.
     */
    fun housematesOf(player: ServerPlayer, level: ServerLevel): List<ServerPlayer> {
        val bed = bedOf(player, level) ?: return emptyList()
        return player.server.playerList.players.filter { other ->
            other != player && bedOf(other, level)?.let { isInside(bed, it) } == true
        }
    }

    /**
     * Things a Pokémon remembers from home.
     *
     * @param pokemon Pokémon to read.
     */
    fun memoriesOf(pokemon: Pokemon): Set<String> =
        pokemon.persistentData.getList(KEY, Tag.TAG_STRING.toInt()).mapTo(LinkedHashSet()) { it.asString }

    /**
     * Notes things a Pokémon sees at home; the newest go last and the oldest are forgotten past [MAX_MEMORIES].
     *
     * @param pokemon Pokémon at home.
     * @param seen Block groups and mob kinds it sees; only [THINGS] are kept.
     */
    fun remember(pokemon: Pokemon, seen: Set<String>) {
        val worth = seen.filter { it in THINGS }
        if (worth.isEmpty()) return
        val list = memoriesOf(pokemon).toMutableList()
        list.removeAll(worth)
        list.addAll(worth)
        val tag = ListTag()
        list.takeLast(MAX_MEMORIES).forEach { tag.add(StringTag.valueOf(it)) }
        pokemon.persistentData.put(KEY, tag)
    }
}
