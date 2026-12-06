package com.caraca.customs.furnace

import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.FurnaceMenu
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.RecipeType
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity
import net.minecraft.world.level.block.state.BlockState
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The inside of an upgraded furnace: a plain Furnace that cooks its tier's times faster (`AbstractFurnaceCookTimeMixin`)
 * and burns its fuel just as much faster, so each fuel still cooks as many items as in a plain Furnace, like the Blast
 * Furnace does. It opens the plain Furnace screen and uses its recipes.
 *
 * @author hadouz01
 * @since 1.10.2
 */
class TieredFurnaceBlockEntity(pos: BlockPos, state: BlockState) :
    AbstractFurnaceBlockEntity(TieredFurnaces.BLOCK_ENTITY, pos, state, RecipeType.SMELTING) {

    /**
     * Tier of the furnace this belongs to.
     */
    val tier: FurnaceTier
        get() = (blockState.block as? TieredFurnaceBlock)?.tier ?: FurnaceTier.COPPER

    /**
     * Cook time of a recipe in this furnace.
     *
     * @param ticks Cook time of the recipe in a plain Furnace.
     * @return The time divided by the tier's speed, at least 1 tick.
     */
    fun cookTimeOf(ticks: Int): Int = max(1, (ticks / tier.speed).roundToInt())

    override fun getDefaultName(): Component = blockState.block.name

    override fun createMenu(id: Int, inventory: Inventory): AbstractContainerMenu = FurnaceMenu(id, inventory, this, dataAccess)

    override fun getBurnDuration(stack: ItemStack): Int {
        val ticks = super.getBurnDuration(stack)
        return if (ticks <= 0) 0 else max(1, (ticks / tier.speed).roundToInt())
    }
}
