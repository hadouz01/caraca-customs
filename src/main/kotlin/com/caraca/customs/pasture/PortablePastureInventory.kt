package com.caraca.customs.pasture

import net.minecraft.core.Direction
import net.minecraft.world.SimpleContainer
import net.minecraft.world.WorldlyContainer
import net.minecraft.world.item.ItemStack

/**
 * The bottom compartment of a Portable Pasture, as big as two chests. Loot and eggs land here, and items only go out:
 * hoppers and pipes can take from any side, but nothing can be put in through them.
 *
 * @author hadouz01
 * @since 1.10.1
 */
class PortablePastureInventory : SimpleContainer(SIZE), WorldlyContainer {

    companion object {
        /**
         * Slots of the compartment, two single chests.
         */
        const val SIZE = 54

        private val SLOTS = IntArray(SIZE) { it }
    }

    /**
     * Puts a new item in, all of it or nothing.
     *
     * @param stack Loot or egg to put in.
     * @return Whether it fit.
     */
    fun insert(stack: ItemStack): Boolean {
        if (stack.isEmpty || !canAddItem(stack)) return false
        addItem(stack)
        return true
    }

    override fun canPlaceItem(slot: Int, stack: ItemStack): Boolean = false

    override fun getSlotsForFace(side: Direction): IntArray = SLOTS

    override fun canPlaceItemThroughFace(slot: Int, stack: ItemStack, side: Direction?): Boolean = false

    override fun canTakeItemThroughFace(slot: Int, stack: ItemStack, side: Direction): Boolean = true
}
