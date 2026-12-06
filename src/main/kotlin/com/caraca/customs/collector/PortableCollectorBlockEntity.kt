package com.caraca.customs.collector

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderLookup
import net.minecraft.core.NonNullList
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.world.ContainerHelper
import net.minecraft.world.WorldlyContainer
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.ChestMenu
import net.minecraft.world.inventory.MenuType
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity
import net.minecraft.world.level.block.state.BlockState
import kotlin.math.min

/**
 * The 9 slots of a Portable Collector. Items only go out: hoppers can take from any side, but nothing can be put in
 * through them. Players can still open it and move items.
 *
 * @author hadouz01
 * @since 1.10.11
 */
class PortableCollectorBlockEntity(pos: BlockPos, state: BlockState) :
    BaseContainerBlockEntity(PortableCollectors.BLOCK_ENTITY, pos, state), WorldlyContainer {

    companion object {
        private const val SIZE = 9
        private val SLOTS = IntArray(SIZE) { it }
    }

    private var items: NonNullList<ItemStack> = NonNullList.withSize(SIZE, ItemStack.EMPTY)

    /**
     * Puts a pasture's drop in, all of it or nothing, joining stacks of the same item first.
     *
     * @param stack Drop to put in.
     * @return Whether it fit.
     */
    fun insert(stack: ItemStack): Boolean {
        if (stack.isEmpty) return false
        var room = 0
        for (slot in items) {
            room += when {
                slot.isEmpty -> stack.maxStackSize
                ItemStack.isSameItemSameComponents(slot, stack) -> slot.maxStackSize - slot.count
                else -> 0
            }
        }
        if (room < stack.count) return false

        var left = stack.count
        for (slot in items.filter { !it.isEmpty && ItemStack.isSameItemSameComponents(it, stack) }) {
            val moved = min(left, slot.maxStackSize - slot.count)
            slot.grow(moved)
            left -= moved
        }
        for (index in items.indices) {
            if (left <= 0) break
            if (!items[index].isEmpty) continue
            val moved = min(left, stack.maxStackSize)
            items[index] = stack.copyWithCount(moved)
            left -= moved
        }
        setChanged()
        return true
    }

    override fun getDefaultName(): Component = Component.translatable("container.caraca_customs.portable_collector")

    override fun getItems(): NonNullList<ItemStack> = items

    override fun setItems(items: NonNullList<ItemStack>) {
        this.items = items
    }

    override fun getContainerSize(): Int = SIZE

    override fun createMenu(id: Int, inventory: Inventory): AbstractContainerMenu = ChestMenu(MenuType.GENERIC_9x1, id, inventory, this, 1)

    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.loadAdditional(tag, registries)
        items = NonNullList.withSize(SIZE, ItemStack.EMPTY)
        ContainerHelper.loadAllItems(tag, items, registries)
    }

    override fun saveAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.saveAdditional(tag, registries)
        ContainerHelper.saveAllItems(tag, items, registries)
    }

    override fun getSlotsForFace(side: Direction): IntArray = SLOTS

    override fun canPlaceItemThroughFace(slot: Int, stack: ItemStack, side: Direction?): Boolean = false

    override fun canTakeItemThroughFace(slot: Int, stack: ItemStack, side: Direction): Boolean = true
}
