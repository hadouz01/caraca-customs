package com.caraca.customs.painting

import com.mojang.serialization.MapCodec
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionResult
import net.minecraft.world.MenuProvider
import net.minecraft.world.SimpleMenuProvider
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.ContainerLevelAccess
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.BaseEntityBlock
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.HorizontalDirectionalBlock
import net.minecraft.world.level.block.RenderShape
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.VoxelShape

/**
 * The Poké Ball Changer placed in the world, a black monitor whose screen glows in the viewer's own Caracatron color
 * (drawn by its block entity's renderer). Right-clicking it opens the changer, where any Pokémon of the party or the PC
 * can be moved into another Poké Ball ([PokeBallChangerMenu]).
 *
 * @author hadouz01
 * @since 1.9.0
 */
class PokeBallChangerBlock(properties: Properties) : BaseEntityBlock(properties) {

    companion object {
        /**
         * Direction the screen faces.
         */
        val FACING = HorizontalDirectionalBlock.FACING

        private val CODEC: MapCodec<PokeBallChangerBlock> = simpleCodec(::PokeBallChangerBlock)
        private val TITLE: Component = Component.translatable("container.caraca_customs.poke_ball_changer")
        private val SHAPE: VoxelShape = box(1.0, 0.0, 1.0, 15.0, 16.0, 15.0)
    }

    init {
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH))
    }

    override fun codec(): MapCodec<out BaseEntityBlock> = CODEC

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(FACING)
    }

    /**
     * Turns the screen to the player placing it.
     */
    override fun getStateForPlacement(context: BlockPlaceContext): BlockState =
        defaultBlockState().setValue(FACING, context.horizontalDirection.opposite)

    override fun getRenderShape(state: BlockState): RenderShape = RenderShape.MODEL

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape = SHAPE

    override fun useWithoutItem(state: BlockState, level: Level, pos: BlockPos, player: Player, hitResult: BlockHitResult): InteractionResult {
        if (player is ServerPlayer) {
            player.openMenu(state.getMenuProvider(level, pos))
            PokeBallChanger.sendTargets(player)
        }
        return InteractionResult.sidedSuccess(level.isClientSide)
    }

    override fun getMenuProvider(state: BlockState, level: Level, pos: BlockPos): MenuProvider =
        SimpleMenuProvider({ id, inventory, _ -> PokeBallChangerMenu(id, inventory, ContainerLevelAccess.create(level, pos)) }, TITLE)

    override fun newBlockEntity(pos: BlockPos, state: BlockState): BlockEntity = PokeBallChangerBlockEntity(pos, state)
}

/**
 * Block entity of the Poké Ball Changer. It holds nothing, it's only there so the screen can be drawn in each viewer's
 * own color.
 *
 * @author hadouz01
 * @since 1.9.0
 */
class PokeBallChangerBlockEntity(pos: BlockPos, state: BlockState) : BlockEntity(BallPainting.CHANGER_BLOCK_ENTITY, pos, state)
