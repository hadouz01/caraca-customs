package com.caraca.customs.collector

import com.mojang.serialization.MapCodec
import net.minecraft.core.BlockPos
import net.minecraft.world.Containers
import net.minecraft.world.InteractionResult
import net.minecraft.world.MenuProvider
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.BaseEntityBlock
import net.minecraft.world.level.block.RenderShape
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.BlockHitResult

/**
 * The Portable Collector placed in the world, a cube with a front on all four sides. Using it opens its 9 slots, and
 * breaking it drops what it holds.
 *
 * @author hadouz01
 * @since 1.10.11
 */
class PortableCollectorBlock(properties: Properties) : BaseEntityBlock(properties) {

    companion object {
        private val CODEC: MapCodec<PortableCollectorBlock> = simpleCodec(::PortableCollectorBlock)
    }

    override fun codec(): MapCodec<PortableCollectorBlock> = CODEC

    override fun newBlockEntity(pos: BlockPos, state: BlockState): BlockEntity = PortableCollectorBlockEntity(pos, state)

    override fun getRenderShape(state: BlockState): RenderShape = RenderShape.MODEL

    override fun useWithoutItem(state: BlockState, level: Level, pos: BlockPos, player: Player, hitResult: BlockHitResult): InteractionResult {
        if (!level.isClientSide) (level.getBlockEntity(pos) as? MenuProvider)?.let { player.openMenu(it) }
        return InteractionResult.sidedSuccess(level.isClientSide)
    }

    override fun onRemove(state: BlockState, level: Level, pos: BlockPos, newState: BlockState, moved: Boolean) {
        if (!state.`is`(newState.block)) {
            (level.getBlockEntity(pos) as? PortableCollectorBlockEntity)?.let { Containers.dropContents(level, pos, it) }
        }
        super.onRemove(state, level, pos, newState, moved)
    }
}
