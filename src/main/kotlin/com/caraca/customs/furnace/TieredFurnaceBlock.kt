package com.caraca.customs.furnace

import com.mojang.serialization.MapCodec
import net.minecraft.ChatFormatting
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.chat.Component
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.stats.Stats
import net.minecraft.util.RandomSource
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.AbstractFurnaceBlock
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityTicker
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockBehaviour
import net.minecraft.world.level.block.state.BlockState

/**
 * An upgraded furnace, shaped like a Blast Furnace whose eight corners stick out a bit: those corners are what touches
 * the blocks next to it. Works like a plain Furnace, only faster ([TieredFurnaceBlockEntity]).
 *
 * @property tier Tier of the furnace.
 *
 * @author hadouz01
 * @since 1.10.2
 */
class TieredFurnaceBlock(val tier: FurnaceTier, properties: Properties) : AbstractFurnaceBlock(properties) {

    companion object {
        private const val SOUND_CHANCE = 0.1
        private const val FRONT_OFFSET = 0.5
        private const val SPREAD = 0.6
        private const val MAX_HEIGHT = 6.0 / 16.0
    }

    private val codec: MapCodec<TieredFurnaceBlock> by lazy { BlockBehaviour.simpleCodec { TieredFurnaceBlock(tier, it) } }

    override fun codec(): MapCodec<TieredFurnaceBlock> = codec

    override fun newBlockEntity(pos: BlockPos, state: BlockState): BlockEntity = TieredFurnaceBlockEntity(pos, state)

    override fun <T : BlockEntity> getTicker(level: Level, state: BlockState, type: BlockEntityType<T>): BlockEntityTicker<T>? =
        createFurnaceTicker(level, type, TieredFurnaces.BLOCK_ENTITY)

    override fun openContainer(level: Level, pos: BlockPos, player: Player) {
        val furnace = level.getBlockEntity(pos) as? TieredFurnaceBlockEntity ?: return
        player.openMenu(furnace)
        player.awardStat(Stats.INTERACT_WITH_FURNACE)
    }

    override fun animateTick(state: BlockState, level: Level, pos: BlockPos, random: RandomSource) {
        if (!state.getValue(LIT)) return
        val x = pos.x + 0.5
        val y = pos.y.toDouble()
        val z = pos.z + 0.5
        if (random.nextDouble() < SOUND_CHANCE) {
            level.playLocalSound(x, y, z, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 1.0f, 1.0f, false)
        }
        val facing = state.getValue(FACING)
        val spread = random.nextDouble() * SPREAD - SPREAD / 2
        val dx = if (facing.axis == Direction.Axis.X) facing.stepX * FRONT_OFFSET else spread
        val dz = if (facing.axis == Direction.Axis.Z) facing.stepZ * FRONT_OFFSET else spread
        val dy = random.nextDouble() * MAX_HEIGHT
        level.addParticle(ParticleTypes.SMOKE, x + dx, y + dy, z + dz, 0.0, 0.0, 0.0)
        level.addParticle(ParticleTypes.FLAME, x + dx, y + dy, z + dz, 0.0, 0.0, 0.0)
    }

    override fun appendHoverText(stack: ItemStack, context: Item.TooltipContext, lines: MutableList<Component>, flag: TooltipFlag) {
        lines.add(Component.translatable("tooltip.caraca_customs.${tier.path}_furnace.speed").withStyle(ChatFormatting.GRAY))
    }
}
