package com.caraca.customs.painting

import com.caraca.customs.stored.StoredPokemonBalls
import com.cobblemon.mod.common.item.PokeBallItem
import net.minecraft.world.Container
import net.minecraft.world.SimpleContainer
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.ContainerLevelAccess
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack

/**
 * The Poké Ball Changer's menu: one slot for the new ball, the player's inventory under it, and the list of the
 * player's Pokémon, sent apart by [PokeBallChanger.sendTargets]. Confirming moves the picked Pokémon into one ball of
 * the slot ([PokeBallChanger.apply]); its old ball is gone, like when it was caught.
 *
 * @param id Window id.
 * @param inventory Player's inventory.
 * @param access Where the changer is, to check the player is still close to it.
 *
 * @author hadouz01
 * @since 1.9.0
 */
class PokeBallChangerMenu(id: Int, inventory: Inventory, private val access: ContainerLevelAccess) :
    AbstractContainerMenu(BallPainting.CHANGER_MENU, id) {

    /**
     * Client side menu, filled by the server's slot updates.
     */
    constructor(id: Int, inventory: Inventory) : this(id, inventory, ContainerLevelAccess.NULL)

    companion object {
        /**
         * Top left of the new ball slot's item, in screen pixels from the changer's corner.
         */
        const val SLOT_X = 369
        const val SLOT_Y = 74

        /**
         * Size of the whole screen: the PC on the left, the changer panel and the player's inventory on the right.
         */
        const val SCREEN_WIDTH = 449
        const val SCREEN_HEIGHT = 205

        /**
         * Where the changer panel and the player's inventory are.
         */
        const val PANEL_X = 320
        const val PANEL_Y = 7
        const val INVENTORY_LEFT = 273
        const val INVENTORY_TOP = 104
    }

    private val container: Container = SimpleContainer(1)

    init {
        addSlot(object : Slot(container, 0, SLOT_X, SLOT_Y) {
            override fun mayPlace(stack: ItemStack): Boolean = stack.item is PokeBallItem && !StoredPokemonBalls.holdsPokemon(stack)
        })
        PokeBallPainterMenu.addInventory(::addSlot, inventory, INVENTORY_TOP, INVENTORY_LEFT)
    }

    /**
     * The ball the Pokémon goes into.
     */
    val ball: ItemStack get() = container.getItem(0)

    /**
     * Takes one ball from the slot.
     *
     * @return The ball taken, or an empty stack when there's none.
     */
    fun takeBall(): ItemStack {
        if (ball.item !is PokeBallItem) return ItemStack.EMPTY
        val taken = ball.split(1)
        container.setChanged()
        broadcastChanges()
        return taken
    }

    override fun quickMoveStack(player: Player, index: Int): ItemStack {
        val slot = slots.getOrNull(index)?.takeIf { it.hasItem() } ?: return ItemStack.EMPTY
        val stack = slot.item
        val original = stack.copy()
        val moved = when {
            index == 0 -> moveItemStackTo(stack, 1, slots.size, true)
            stack.item is PokeBallItem -> moveItemStackTo(stack, 0, 1, false)
            else -> false
        }
        if (!moved) return ItemStack.EMPTY
        if (stack.isEmpty) slot.setByPlayer(ItemStack.EMPTY) else slot.setChanged()
        return original
    }

    override fun stillValid(player: Player): Boolean = stillValid(access, player, BallPainting.CHANGER_BLOCK)

    override fun removed(player: Player) {
        super.removed(player)
        access.execute { _, _ -> clearContainer(player, container) }
    }
}
