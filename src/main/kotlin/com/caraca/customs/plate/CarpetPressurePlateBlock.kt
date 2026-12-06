package com.caraca.customs.plate

import com.mojang.serialization.MapCodec
import net.minecraft.ChatFormatting
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.PressurePlateBlock
import net.minecraft.world.level.block.state.BlockBehaviour
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.BlockSetType
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.VoxelShape

/**
 * A pressure plate that looks like a carpet and only players can press. Mobs, items, arrows and minecarts never power
 * it, and neither do players in spectator mode.
 *
 * @property color Color of the carpet.
 *
 * @author hadouz01
 * @since 1.10.9
 */
class CarpetPressurePlateBlock(val color: DyeColor, properties: Properties) : PressurePlateBlock(BlockSetType.STONE, properties) {

    companion object {
        private const val FULL_SIGNAL = 15
        private val SHAPE: VoxelShape = box(0.0, 0.0, 0.0, 16.0, 1.0, 16.0)
        private val PRESSED_SHAPE: VoxelShape = box(0.0, 0.0, 0.0, 16.0, 0.5, 16.0)
        private val TOUCH_AREA = AABB(0.0, 0.0, 0.0, 1.0, 0.25, 1.0)
    }

    private val codec: MapCodec<PressurePlateBlock> by lazy { BlockBehaviour.simpleCodec { CarpetPressurePlateBlock(color, it) } }

    override fun codec(): MapCodec<PressurePlateBlock> = codec

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape =
        if (getSignalForState(state) > 0) PRESSED_SHAPE else SHAPE

    override fun getSignalStrength(level: Level, pos: BlockPos): Int {
        val players = level.getEntitiesOfClass(Player::class.java, TOUCH_AREA.move(pos)) {
            !it.isSpectator && !it.isIgnoringBlockTriggers
        }
        return if (players.isEmpty()) 0 else FULL_SIGNAL
    }

    override fun appendHoverText(stack: ItemStack, context: Item.TooltipContext, tooltip: MutableList<Component>, flag: TooltipFlag) {
        tooltip.add(Component.translatable("tooltip.caraca_customs.carpet_pressure_plate").withStyle(ChatFormatting.GRAY))
    }
}
