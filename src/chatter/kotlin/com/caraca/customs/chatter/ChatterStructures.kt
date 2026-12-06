package com.caraca.customs.chatter

import net.minecraft.core.BlockPos
import net.minecraft.core.registries.Registries
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.levelgen.structure.BoundingBox

/**
 * Structures with a piece within [RADIUS] blocks around and [HEIGHT] blocks above and below a Pokémon, for the
 * `structure` condition. Each structure gives its id path (like `village_plains` or `ancient_city`), its namespace (the
 * mod that adds it, like `minecraft`, `cobblemon`, `terralith`, `t_and_t`, `aether` or `nova_structures`) and the groups
 * its name falls in by keywords ([GROUPS]), so lines work for any mod's structures: a modded tower is a `tower`, a
 * modded tavern a `tavern`.
 *
 * @author hadouz01
 * @since 1.8.0
 */
object ChatterStructures {

    private const val RADIUS = 20
    private const val HEIGHT = 10

    /**
     * Keyword groups, checked against the structure's id path: a structure joins every group with a keyword in it.
     */
    private val GROUPS = mapOf(
        "village" to listOf("village", "town", "hamlet", "settlement"),
        "outpost" to listOf("outpost", "pillager", "camp", "watchtower", "barracks"),
        "tower" to listOf("tower", "spire", "lighthouse"),
        "castle" to listOf("castle", "keep", "citadel", "fortress", "fort", "bastion", "stronghold"),
        "mansion" to listOf("mansion", "manor"),
        "temple" to listOf("temple", "pyramid", "shrine", "monument", "altar", "sanctuary"),
        "ruins" to listOf("ruin", "ruined", "remnant", "trail_ruins", "abandoned"),
        "dungeon" to listOf("dungeon", "trial_chambers", "trial", "labyrinth", "catacomb", "crypt", "tomb", "vault"),
        "mine" to listOf("mineshaft", "mine", "quarry"),
        "ship" to listOf("ship", "boat", "wreck", "galleon"),
        "house" to listOf("house", "hut", "cabin", "cottage", "igloo", "shack", "farm", "lodge"),
        "tavern" to listOf("tavern", "inn", "pub"),
        "underwater" to listOf("ocean", "underwater", "monument", "reef", "sunken"),
        "deep" to listOf("ancient_city", "deep", "sculk"),
        "portal" to listOf("portal"),
        "end" to listOf("end_city", "end_ship"),
        "nether" to listOf("bastion", "fortress", "nether"),
        "graveyard" to listOf("graveyard", "cemetery", "grave"),
        "well" to listOf("well", "fountain"),
        "sky" to listOf("sky", "floating", "aercloud", "cloud")
    )

    /**
     * Structures around a spot.
     *
     * @param level World to look in.
     * @param center Where the Pokémon stands.
     * @param radius Blocks around to look, [RADIUS] by default.
     * @param height Blocks above and below to look, [HEIGHT] by default.
     * @return Id paths, namespaces and keyword groups of the structures around, empty when there are none.
     */
    fun near(level: ServerLevel, center: BlockPos, radius: Int = RADIUS, height: Int = HEIGHT): Set<String> {
        val area = BoundingBox(center.x - radius, center.y - height, center.z - radius, center.x + radius, center.y + height, center.z + radius)
        val registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
        val found = HashSet<String>()
        val from = ChunkPos(BlockPos(area.minX(), 0, area.minZ()))
        val to = ChunkPos(BlockPos(area.maxX(), 0, area.maxZ()))
        for (x in from.x..to.x) for (z in from.z..to.z) {
            if (!level.hasChunk(x, z)) continue
            level.structureManager().startsForStructure(ChunkPos(x, z)) { true }.forEach { start ->
                if (!start.isValid || start.pieces.none { it.boundingBox.intersects(area) }) return@forEach
                val id = registry.getKey(start.structure) ?: return@forEach
                found += id.path
                found += id.namespace
                GROUPS.forEach { (group, words) -> if (words.any { it in id.path }) found += group }
            }
        }
        return found
    }
}
