package com.caraca.customs.furnace

import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.InteractionResult
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.context.UseOnContext

/**
 * Turns a placed furnace of the tier before into one of [tier], keeping what's inside, its fire and its cooking. The
 * Copper upgrader works on a plain Furnace.
 *
 * @property tier Tier the furnace turns into.
 *
 * @author hadouz01
 * @since 1.10.2
 */
class FurnaceUpgraderItem(val tier: FurnaceTier, properties: Properties) : Item(properties) {

    override fun useOn(context: UseOnContext): InteractionResult {
        val level = context.level
        val pos = context.clickedPos
        val state = level.getBlockState(pos)
        if (!TieredFurnaces.canUpgrade(state, tier)) return InteractionResult.PASS
        if (level is ServerLevel) {
            TieredFurnaces.upgrade(level, pos, state, tier)
            if (context.player?.abilities?.instabuild != true) context.itemInHand.shrink(1)
            level.playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1.0f, 1.0f)
        }
        return InteractionResult.sidedSuccess(level.isClientSide)
    }

    override fun appendHoverText(stack: ItemStack, context: TooltipContext, lines: MutableList<Component>, flag: TooltipFlag) {
        val from = TieredFurnaces.blockBefore(tier).name
        val to = TieredFurnaces.blockOf(tier).name
        lines.add(Component.translatable("tooltip.caraca_customs.furnace_upgrader.use", from, to).withStyle(ChatFormatting.GRAY))
    }
}
