package com.caraca.customs.chatter

import net.minecraft.core.BlockPos
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.ai.village.poi.PoiManager
import net.minecraft.world.entity.ai.village.poi.PoiTypes
import net.minecraft.world.level.Level
import java.util.UUID
import kotlin.math.abs

/**
 * The trainer's village: when there's a village structure (vanilla or from any mod, by [ChatterStructures]' `village`
 * group) or a bell within [RADIUS] blocks around and [HEIGHT] blocks above and below their respawn bed, that whole area
 * is "our village". Pokémon there say lines with `home_village: inside`, and villagers and NPCs standing in it are
 * `mob_ours`, so they can be "the farmer back home".
 *
 * The bigger area sits on top of the home itself ([ChatterHome]), which keeps its own smaller size. Each trainer's
 * village is looked for once every [REFRESH_TICKS] or when their bed moves, and only kept in memory.
 *
 * @author hadouz01
 * @since 1.8.1
 */
object ChatterVillage {

    private const val RADIUS = 80
    private const val HEIGHT = 15
    private const val REFRESH_TICKS = 1200L
    private const val VILLAGE = "village"

    private class Check(val bed: BlockPos, val dimension: ResourceKey<Level>, val time: Long, val found: Boolean)

    private val checks = HashMap<UUID, Check>()

    /**
     * Center of the trainer's village, their respawn bed, when there's a village around it in this world.
     *
     * @param player Trainer.
     * @param level World the Pokémon is in.
     * @param now Game time.
     */
    fun of(player: ServerPlayer, level: ServerLevel, now: Long): BlockPos? {
        val bed = ChatterHome.bedOf(player, level) ?: return null
        val last = checks[player.uuid]
        val check = if (last != null && last.bed == bed && last.dimension == level.dimension() && now - last.time < REFRESH_TICKS) {
            last
        } else {
            Check(bed, level.dimension(), now, hasVillage(level, bed)).also { checks[player.uuid] = it }
        }
        return bed.takeIf { check.found }
    }

    /**
     * Whether a spot is inside the village area around a bed.
     *
     * @param bed The bed.
     * @param pos Spot to check.
     */
    fun isInside(bed: BlockPos, pos: BlockPos): Boolean =
        abs(pos.x - bed.x) <= RADIUS && abs(pos.z - bed.z) <= RADIUS && abs(pos.y - bed.y) <= HEIGHT

    /**
     * Forgets a trainer's village, when they leave.
     *
     * @param player Trainer.
     */
    fun forget(player: ServerPlayer) {
        checks -= player.uuid
    }

    private fun hasVillage(level: ServerLevel, bed: BlockPos): Boolean {
        if (VILLAGE in ChatterStructures.near(level, bed, RADIUS, HEIGHT)) return true
        return level.poiManager.getInSquare({ it.`is`(PoiTypes.MEETING) }, bed, RADIUS, PoiManager.Occupancy.ANY)
            .anyMatch { abs(it.pos.y - bed.y) <= HEIGHT }
    }
}
