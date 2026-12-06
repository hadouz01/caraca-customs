package com.caraca.customs.conveyor

import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant
import net.fabricmc.fabric.api.transfer.v1.storage.Storage
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.Container
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.CraftingRecipe
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.entity.BarrelBlockEntity
import net.minecraft.world.level.block.entity.ChestBlockEntity
import net.minecraft.world.level.block.entity.HopperBlockEntity
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage
import kotlin.math.min

/**
 * What a Belt Conveyor takes materials from and puts balls in: a vanilla chest, barrel or shulker box (a [Container]) or
 * one of Sophisticated Storage's (a Fabric Transfer [Storage], since its inventories aren't containers).
 *
 * @author hadouz01
 * @since 1.10.11
 */
abstract class ConveyorInventory {

    protected abstract val size: Int

    protected abstract fun stackAt(slot: Int): ItemStack

    /**
     * Looks for the slots holding the ingredients of a recipe, without taking anything.
     *
     * @param recipe Recipe to find.
     * @return How many items to take from each slot, or `null` when something is missing.
     */
    fun pick(recipe: CraftingRecipe): IntArray? {
        val left = IntArray(size) { stackAt(it).count }
        val taken = IntArray(size)
        for (ingredient in recipe.ingredients) {
            if (ingredient.isEmpty) continue
            val slot = left.indices.firstOrNull { left[it] > 0 && ingredient.test(stackAt(it)) } ?: return null
            left[slot]--
            taken[slot]++
        }
        return taken
    }

    /**
     * Looks for an amount of one item, without taking anything.
     *
     * @param item Item to find.
     * @param amount How many are needed.
     * @return How many items to take from each slot, or `null` when there aren't enough.
     */
    fun pick(item: Item, amount: Int): IntArray? {
        val taken = IntArray(size)
        var left = amount
        for (slot in 0 until size) {
            val stack = stackAt(slot)
            if (!stack.`is`(item)) continue
            taken[slot] = min(stack.count, left)
            left -= taken[slot]
            if (left == 0) return taken
        }
        return null
    }

    /**
     * Looks for every ingredient of a Misc recipe, without taking anything. An ingredient that accepts several items uses
     * the first one the inventory has enough of.
     *
     * @param needs Ingredients to find.
     * @return How many items to take from each slot, or `null` when something is missing.
     */
    fun pick(needs: List<BeltConveyorMisc.Need>): IntArray? {
        val total = IntArray(size)
        for (need in needs) {
            val found = need.items.firstNotNullOfOrNull { pick(it, need.count) } ?: return null
            found.forEachIndexed { slot, count -> total[slot] += count }
        }
        return total
    }

    /**
     * Takes what [pick] found.
     *
     * @param taken Amount to take from each slot.
     */
    abstract fun take(taken: IntArray)

    /**
     * Whether a stack fits in the inventory.
     *
     * @param stack Stack to place.
     */
    abstract fun fits(stack: ItemStack): Boolean

    /**
     * Puts a stack in the inventory.
     *
     * @param stack Stack to place, shrunk by what went in.
     */
    abstract fun insert(stack: ItemStack)

    private class Vanilla(private val container: Container) : ConveyorInventory() {

        override val size: Int get() = container.containerSize

        override fun stackAt(slot: Int): ItemStack = container.getItem(slot)

        override fun take(taken: IntArray) {
            taken.forEachIndexed { slot, count -> if (count > 0) container.removeItem(slot, count) }
            container.setChanged()
        }

        override fun fits(stack: ItemStack): Boolean {
            var left = stack.count
            for (slot in 0 until container.containerSize) {
                left -= roomIn(slot, stack)
                if (left <= 0) return true
            }
            return false
        }

        override fun insert(stack: ItemStack) {
            for (slot in 0 until container.containerSize) {
                if (stack.isEmpty) break
                if (container.getItem(slot).isEmpty) continue
                val moved = min(roomIn(slot, stack).coerceAtLeast(0), stack.count)
                container.getItem(slot).grow(moved)
                stack.shrink(moved)
            }
            for (slot in 0 until container.containerSize) {
                if (stack.isEmpty) break
                if (!container.getItem(slot).isEmpty) continue
                val moved = min(roomIn(slot, stack), stack.count)
                if (moved > 0) container.setItem(slot, stack.split(moved))
            }
            container.setChanged()
        }

        private fun roomIn(slot: Int, stack: ItemStack): Int {
            if (!container.canPlaceItem(slot, stack)) return 0
            val there = container.getItem(slot)
            if (there.isEmpty) return min(stack.maxStackSize, container.maxStackSize)
            if (!ItemStack.isSameItemSameComponents(there, stack)) return 0
            return min(there.maxStackSize, container.maxStackSize) - there.count
        }
    }

    private class Transfer(private val storage: Storage<ItemVariant>) : ConveyorInventory() {

        private val variants = ArrayList<ItemVariant>()
        private val stacks = ArrayList<ItemStack>()

        init {
            for (view in storage) {
                if (view.isResourceBlank || view.amount <= 0) continue
                variants.add(view.resource)
                stacks.add(view.resource.toStack(min(view.amount, Int.MAX_VALUE.toLong()).toInt()))
            }
        }

        override val size: Int get() = stacks.size

        override fun stackAt(slot: Int): ItemStack = stacks[slot]

        override fun take(taken: IntArray) {
            Transaction.openOuter().use { transaction ->
                for ((slot, count) in taken.withIndex()) {
                    if (count > 0 && storage.extract(variants[slot], count.toLong(), transaction) != count.toLong()) return
                }
                transaction.commit()
            }
        }

        override fun fits(stack: ItemStack): Boolean {
            Transaction.openOuter().use { transaction ->
                return storage.insert(ItemVariant.of(stack), stack.count.toLong(), transaction) == stack.count.toLong()
            }
        }

        override fun insert(stack: ItemStack) {
            Transaction.openOuter().use { transaction ->
                val moved = storage.insert(ItemVariant.of(stack), stack.count.toLong(), transaction)
                transaction.commit()
                stack.shrink(moved.toInt())
            }
        }
    }

    companion object {
        private const val SOPHISTICATED_STORAGE = "sophisticatedstorage"
        private val SOPHISTICATED_CONTAINERS = setOf("chest", "barrel", "limited_barrel", "shulker_box")

        /**
         * Finds the chest, barrel or shulker box at a position: vanilla's, or Sophisticated Storage's chests, barrels,
         * limited barrels and shulker boxes. Double chests work as one.
         *
         * @param level Level of the position.
         * @param pos Position of the block.
         * @param face Side of the block the conveyor touches.
         * @return The inventory, or `null` when the block isn't one of them.
         */
        fun at(level: Level, pos: BlockPos, face: Direction): ConveyorInventory? {
            val entity = level.getBlockEntity(pos) ?: return null
            if (entity is ChestBlockEntity || entity is BarrelBlockEntity || entity is ShulkerBoxBlockEntity) {
                return HopperBlockEntity.getContainerAt(level, pos)?.let(::Vanilla)
            }
            val key = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(entity.type)
            if (key?.namespace != SOPHISTICATED_STORAGE || key.path !in SOPHISTICATED_CONTAINERS) return null
            return ItemStorage.SIDED.find(level, pos, face)?.let(::Transfer)
        }
    }
}
