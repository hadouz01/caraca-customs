package com.caraca.customs.conveyor

import com.mojang.serialization.MapCodec
import net.minecraft.ChatFormatting
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.network.chat.Component
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.BaseEntityBlock
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.HorizontalDirectionalBlock
import net.minecraft.world.level.block.Mirror
import net.minecraft.world.level.block.RenderShape
import net.minecraft.world.level.block.Rotation
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityTicker
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BooleanProperty
import net.minecraft.world.level.block.state.properties.DirectionProperty
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.VoxelShape

/**
 * Belt Conveyor block. `FACING` is the way the balls travel: placed, it lies across the player's view with the lights end
 * (where it takes materials from) always on the left and the receiving end on the right. The containers at both ends are
 * looked up while it works, so they can be placed before or after it. Using it opens the screen where the balls it makes are picked, and using it while crouching turns it on or off.
 *
 * @author hadouz01
 * @since 1.10.10
 */
class BeltConveyorBlock(properties: Properties) : BaseEntityBlock(properties) {

    companion object {
        val FACING: DirectionProperty = HorizontalDirectionalBlock.FACING
        val ACTIVE: BooleanProperty = BooleanProperty.create("active")
        val ENABLED: BooleanProperty = BooleanProperty.create("enabled")
        private val CODEC: MapCodec<BeltConveyorBlock> = simpleCodec(::BeltConveyorBlock)
        private val SHAPE: VoxelShape = box(0.0, 0.0, 0.0, 16.0, 10.0, 16.0)
        private const val TOOLTIP_LINES = 4
    }

    init {
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(ACTIVE, false).setValue(ENABLED, true))
    }

    override fun codec(): MapCodec<BeltConveyorBlock> = CODEC

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(FACING, ACTIVE, ENABLED)
    }

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState =
        defaultBlockState().setValue(FACING, context.horizontalDirection.clockWise)

    override fun rotate(state: BlockState, rotation: Rotation): BlockState =
        state.setValue(FACING, rotation.rotate(state.getValue(FACING)))

    override fun mirror(state: BlockState, mirror: Mirror): BlockState = state.rotate(mirror.getRotation(state.getValue(FACING)))

    override fun getRenderShape(state: BlockState): RenderShape = RenderShape.MODEL

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape = SHAPE

    override fun newBlockEntity(pos: BlockPos, state: BlockState): BlockEntity = BeltConveyorBlockEntity(pos, state)

    override fun <T : BlockEntity> getTicker(level: Level, state: BlockState, type: BlockEntityType<T>): BlockEntityTicker<T>? {
        if (level.isClientSide) {
            return createTickerHelper(type, BeltConveyors.BLOCK_ENTITY) { world, pos, current, _ ->
                if (current.getValue(ACTIVE)) BeltConveyors.workingHook?.invoke(world, pos)
            }
        }
        return createTickerHelper(type, BeltConveyors.BLOCK_ENTITY) { world, pos, current, conveyor -> conveyor.serverTick(world, pos, current) }
    }

    override fun useWithoutItem(state: BlockState, level: Level, pos: BlockPos, player: Player, hit: BlockHitResult): InteractionResult {
        if (!level.isClientSide) {
            val conveyor = level.getBlockEntity(pos) as? BeltConveyorBlockEntity ?: return InteractionResult.PASS
            if (player.isShiftKeyDown) {
                val on = conveyor.toggleEnabled()
                level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.3f, if (on) 0.6f else 0.5f)
                player.displayClientMessage(Component.translatable("message.caraca_customs.belt_conveyor.${if (on) "on" else "off"}"), true)
            } else {
                player.openMenu(conveyor)
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide)
    }

    override fun appendHoverText(stack: ItemStack, context: Item.TooltipContext, lines: MutableList<Component>, flag: TooltipFlag) {
        for (line in 0 until TOOLTIP_LINES) {
            lines.add(Component.translatable("tooltip.caraca_customs.belt_conveyor.$line").withStyle(ChatFormatting.GRAY))
        }
    }
}
