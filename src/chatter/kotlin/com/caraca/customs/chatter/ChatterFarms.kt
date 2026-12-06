package com.caraca.customs.chatter

import com.cobblemon.mod.common.block.BerryBlock
import net.minecraft.core.BlockPos
import net.minecraft.core.SectionPos
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.CropBlock
import net.minecraft.world.level.block.FarmBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.levelgen.Heightmap
import java.util.UUID
import kotlin.math.abs

/**
 * Plantations within [RADIUS] blocks around and [HEIGHT] blocks above and below a trainer's Pokémon, for the `farm`
 * condition, so a Pokémon staring at a Farmer can bring up the wheat field down the road. Gives what's planted (`wheat`,
 * `beetroot`, `carrot`, `potato`, `pumpkin`, `melon`, `sugar_cane`, `nether_wart`, `berries` for Cobblemon's berry
 * trees), `crops` for any of them or other modded crops, `farmland` for empty tilled soil, and `big` past [BIG_FARM]
 * planted spots.
 *
 * Only what's on top of the ground counts, looked at every [STEP] blocks (fields are bigger than that), and only in
 * loaded chunks. One look per trainer serves all their Pokémon for [REFRESH_TICKS], until they move [MOVE] blocks away.
 *
 * @author hadouz01
 * @since 1.8.1
 */
object ChatterFarms {

    private const val RADIUS = 80
    private const val HEIGHT = 15
    private const val STEP = 2
    private const val REFRESH_TICKS = 600L
    private const val MOVE = 16
    private const val BIG_FARM = 48
    private const val CROPS = "crops"
    private const val FARMLAND = "farmland"
    private const val BIG = "big"

    private class Look(val pos: BlockPos, val dimension: ResourceKey<Level>, val time: Long, val farm: Set<String>)

    private val looks = HashMap<UUID, Look>()

    /**
     * Plantations around a trainer's Pokémon.
     *
     * @param player Trainer.
     * @param level World the Pokémon is in.
     * @param pos Where the Pokémon stands.
     * @param now Game time.
     */
    fun near(player: ServerPlayer, level: ServerLevel, pos: BlockPos, now: Long): Set<String> {
        val last = looks[player.uuid]
        if (last != null && last.dimension == level.dimension() && now - last.time < REFRESH_TICKS && last.pos.closerThan(pos, MOVE.toDouble())) {
            return last.farm
        }
        return look(level, pos).also { looks[player.uuid] = Look(pos, level.dimension(), now, it) }
    }

    /**
     * Forgets a trainer's last look, when they leave.
     *
     * @param player Trainer.
     */
    fun forget(player: ServerPlayer) {
        looks -= player.uuid
    }

    private fun look(level: ServerLevel, center: BlockPos): Set<String> {
        val farm = HashSet<String>()
        var planted = 0
        val cursor = BlockPos.MutableBlockPos()
        for (x in center.x - RADIUS..center.x + RADIUS step STEP) for (z in center.z - RADIUS..center.z + RADIUS step STEP) {
            if (!level.hasChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z))) continue
            val top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1
            if (abs(top - center.y) > HEIGHT) continue
            val state = level.getBlockState(cursor.set(x, top, z))
            val kind = kindOf(state) ?: continue
            farm += kind
            if (kind != FARMLAND) {
                farm += CROPS
                planted++
            }
        }
        if (planted >= BIG_FARM) farm += BIG
        return farm
    }

    private fun kindOf(state: BlockState): String? = when {
        state.`is`(Blocks.WHEAT) -> "wheat"
        state.`is`(Blocks.BEETROOTS) -> "beetroot"
        state.`is`(Blocks.CARROTS) -> "carrot"
        state.`is`(Blocks.POTATOES) -> "potato"
        state.`is`(Blocks.PUMPKIN_STEM) || state.`is`(Blocks.ATTACHED_PUMPKIN_STEM) -> "pumpkin"
        state.`is`(Blocks.MELON_STEM) || state.`is`(Blocks.ATTACHED_MELON_STEM) -> "melon"
        state.`is`(Blocks.SUGAR_CANE) -> "sugar_cane"
        state.`is`(Blocks.NETHER_WART) -> "nether_wart"
        state.block is BerryBlock -> "berries"
        state.block is CropBlock -> CROPS
        state.block is FarmBlock -> FARMLAND
        else -> null
    }
}
