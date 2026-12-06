package com.caraca.customs.caracatron

import com.mojang.serialization.MapCodec
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerPlayer
import net.minecraft.util.Mth
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.block.BaseEntityBlock
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.RenderShape
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.IntegerProperty
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.VoxelShape

/**
 * The Caracatron 3000 placed in the world, by crouching and right-clicking a block with it. It floats there, lit like a
 * torch, its screen turned to one of the eight directions closest to the player who placed it ([ROTATION]), and opens
 * the Caracatron screen when right-clicked. The model is drawn by its block entity's renderer, so it can float.
 *
 * @author hadouz01
 * @since 1.7.11
 */
class CaracatronBlock(properties: Properties) : BaseEntityBlock(properties) {

    companion object {
        /**
         * Direction the screen faces, in eighths of a turn from south, going the same way as the player's yaw.
         */
        val ROTATION: IntegerProperty = IntegerProperty.create("rotation", 0, 7)

        private val CODEC: MapCodec<CaracatronBlock> = simpleCodec(::CaracatronBlock)
        private val SHAPE: VoxelShape = box(2.0, 3.0, 2.0, 14.0, 13.0, 14.0)
        private const val DIRECTIONS = 8
        private const val DEGREES_PER_DIRECTION = 360.0f / DIRECTIONS
        private const val HALF_TURN = 180.0f
    }

    init {
        registerDefaultState(stateDefinition.any().setValue(ROTATION, 0))
    }

    override fun codec(): MapCodec<out BaseEntityBlock> = CODEC

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(ROTATION)
    }

    /**
     * Turns the screen to the player placing it, snapped to the closest of the eight directions.
     */
    override fun getStateForPlacement(context: BlockPlaceContext): BlockState {
        val towardsPlayer = context.rotation + HALF_TURN
        return defaultBlockState().setValue(ROTATION, Math.floorMod(Mth.floor(towardsPlayer / DEGREES_PER_DIRECTION + 0.5f), DIRECTIONS))
    }

    override fun getRenderShape(state: BlockState): RenderShape = RenderShape.INVISIBLE

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape = SHAPE

    override fun getCloneItemStack(level: LevelReader, pos: BlockPos, state: BlockState): ItemStack = ItemStack(Caracatron.ITEM)

    /**
     * Opens the Caracatron screen, the same as using the item.
     */
    override fun useWithoutItem(state: BlockState, level: Level, pos: BlockPos, player: Player, hitResult: BlockHitResult): InteractionResult {
        if (player is ServerPlayer) Caracatron.open(player)
        return InteractionResult.sidedSuccess(level.isClientSide)
    }

    override fun newBlockEntity(pos: BlockPos, state: BlockState): BlockEntity = CaracatronBlockEntity(pos, state)
}
