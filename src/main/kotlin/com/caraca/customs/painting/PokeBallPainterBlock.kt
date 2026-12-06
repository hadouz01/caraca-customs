package com.caraca.customs.painting

import com.mojang.serialization.MapCodec
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.network.chat.Component
import net.minecraft.world.InteractionResult
import net.minecraft.world.MenuProvider
import net.minecraft.world.SimpleMenuProvider
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.ContainerLevelAccess
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.HorizontalDirectionalBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.phys.BlockHitResult

/**
 * The Poké Ball Painter placed in the world, a shelf full of colored discs. Right-clicking it opens the painter, where
 * a Poké Ball and some Apricorns become Colourful Balls ([PokeBallPainterMenu]). Like a crafting table, it keeps
 * nothing: whatever is left in it goes back to the player when the screen closes.
 *
 * @author hadouz01
 * @since 1.9.0
 */
class PokeBallPainterBlock(properties: Properties) : HorizontalDirectionalBlock(properties) {

    companion object {
        private val CODEC: MapCodec<PokeBallPainterBlock> = simpleCodec(::PokeBallPainterBlock)
        private val TITLE: Component = Component.translatable("container.caraca_customs.poke_ball_painter")
    }

    init {
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH))
    }

    override fun codec(): MapCodec<out HorizontalDirectionalBlock> = CODEC

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(FACING)
    }

    /**
     * Turns the front of the shelf to the player placing it.
     */
    override fun getStateForPlacement(context: BlockPlaceContext): BlockState =
        defaultBlockState().setValue(FACING, context.horizontalDirection.opposite)

    override fun useWithoutItem(state: BlockState, level: Level, pos: BlockPos, player: Player, hitResult: BlockHitResult): InteractionResult {
        if (!level.isClientSide) player.openMenu(state.getMenuProvider(level, pos))
        return InteractionResult.sidedSuccess(level.isClientSide)
    }

    override fun getMenuProvider(state: BlockState, level: Level, pos: BlockPos): MenuProvider =
        SimpleMenuProvider({ id, inventory, _ -> PokeBallPainterMenu(id, inventory, ContainerLevelAccess.create(level, pos)) }, TITLE)
}
