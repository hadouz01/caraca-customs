package com.caraca.customs.armor

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.minecraft.core.BlockPos
import net.minecraft.resources.ResourceKey
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.LightBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.material.Fluids
import java.util.UUID

/**
 * The torch light of stone armor: a player wearing any piece carries an invisible Light block at their head, or at
 * their feet when the head is inside something, moved as they walk and taken away when the armor comes off, the player
 * leaves or the server stops. Four pieces, of any sets, shine as bright as the Caracatron. It works on servers with no lighting mod on the clients.
 *
 * @author hadouz01
 * @since 1.10.3
 */
object StoneArmorLight {

    private const val TORCH_LIGHT = 14
    private const val FULL_LIGHT = 15
    private const val FULL_PIECES = 4

    private val lights = HashMap<UUID, Spot>()

    /**
     * Starts taking the lights away when players leave or the server stops.
     */
    fun register() {
        ServerPlayConnectionEvents.DISCONNECT.register { handler, server -> clear(server, handler.player.uuid) }
        ServerLifecycleEvents.SERVER_STOPPING.register { server -> lights.keys.toList().forEach { clear(server, it) } }
    }

    /**
     * Moves a player's light to where they are now, or takes it away when they wear no stone armor.
     *
     * @param player Player to light.
     */
    fun tick(player: ServerPlayer) {
        val level = player.serverLevel()
        val old = lights[player.uuid]
        val pieces = StoneArmor.piecesWorn(player)
        val brightness = if (pieces >= FULL_PIECES) FULL_LIGHT else TORCH_LIGHT
        val spot = if (pieces > 0 && !player.isSpectator) spotOf(player, old) else null
        val current = old?.let { level.getBlockState(it.pos) }
        if (old != null && old == spot && current != null && isLight(current) && current.getValue(LightBlock.LEVEL) == brightness) return
        if (old != null && old != spot) clear(player.server, player.uuid)
        if (spot == null) return
        val state = level.getBlockState(spot.pos)
        val waterlogged = state.fluidState.isSourceOfType(Fluids.WATER)
        level.setBlock(spot.pos, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, brightness).setValue(BlockStateProperties.WATERLOGGED, waterlogged), 3)
        lights[player.uuid] = spot
    }

    private fun spotOf(player: ServerPlayer, old: Spot?): Spot? {
        val level = player.serverLevel()
        val head = BlockPos.containing(player.eyePosition)
        val pos = listOf(head, player.blockPosition()).firstOrNull { pos ->
            val state = level.getBlockState(pos)
            state.isAir || (state.`is`(Blocks.WATER) && state.fluidState.isSource) || (old == Spot(level.dimension(), pos) && isLight(state))
        } ?: return null
        return Spot(level.dimension(), pos.immutable())
    }

    private fun isLight(state: BlockState): Boolean = state.`is`(Blocks.LIGHT)

    private fun clear(server: MinecraftServer, player: UUID) {
        val spot = lights.remove(player) ?: return
        val level = server.getLevel(spot.dimension) ?: return
        if (!level.isLoaded(spot.pos)) return
        val state = level.getBlockState(spot.pos)
        if (!isLight(state) || lights.values.any { it == spot }) return
        val left = if (state.getValue(BlockStateProperties.WATERLOGGED)) Blocks.WATER.defaultBlockState() else Blocks.AIR.defaultBlockState()
        level.setBlock(spot.pos, left, 3)
    }

    /**
     * Where a player's light is.
     */
    private data class Spot(val dimension: ResourceKey<Level>, val pos: BlockPos)
}
