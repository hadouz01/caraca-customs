package com.caraca.customs.conveyor

import com.caraca.customs.painting.PokeBallPainterMenu
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.ContainerData
import net.minecraft.world.inventory.ContainerLevelAccess
import net.minecraft.world.inventory.SimpleContainerData
import net.minecraft.world.item.ItemStack

/**
 * The Belt Conveyor's menu: only the player's inventory has slots, the balls are a grid the screen draws. Which balls
 * are picked and the mode reach the client as container data ([BeltConveyorBlockEntity.data]), and the screen's clicks
 * come back as menu buttons: a ball's place in [BeltConveyorBalls.picks] toggles it, [CONTINUOUS] and [INTERMITTENT] pick
 * the mode, [SELECT_BALLS] and [SELECT_MISC] pick or drop everything in a tab.
 *
 * @param id Window id.
 * @param inventory Player's inventory.
 * @param conveyor The conveyor, `null` on the client.
 * @param data Picked balls and mode.
 * @param access Where the conveyor is, to check the player is still close to it.
 *
 * @author hadouz01
 * @since 1.10.10
 */
class BeltConveyorMenu(
    id: Int,
    inventory: Inventory,
    private val conveyor: BeltConveyorBlockEntity?,
    private val data: ContainerData,
    private val access: ContainerLevelAccess
) : AbstractContainerMenu(BeltConveyors.MENU, id) {

    /**
     * Client side menu, filled by the server's data updates.
     */
    constructor(id: Int, inventory: Inventory) :
        this(id, inventory, null, SimpleContainerData(BeltConveyorBlockEntity.DATA_SIZE), ContainerLevelAccess.NULL)

    companion object {
        /**
         * Menu button ids that pick the mode, after the ball ones.
         */
        const val CONTINUOUS = 1000
        const val INTERMITTENT = 1001

        /**
         * Menu button ids of the select all button, one for each tab: they pick every ball, or every Misc item, or drop them
         * all when they were all picked.
         */
        const val SELECT_BALLS = 1002
        const val SELECT_MISC = 1003
    }

    init {
        PokeBallPainterMenu.addInventory(::addSlot, inventory, PokeBallPainterMenu.INVENTORY_TOP)
        addDataSlots(data)
    }

    /**
     * Whether the ball in a place of the grid is picked.
     *
     * @param index Place of the ball in [BeltConveyorBalls.picks].
     */
    fun isPicked(index: Int): Boolean {
        if (index !in 0 until BeltConveyorBlockEntity.PICK_LIMIT) return false
        return (data.get(index / BeltConveyorBlockEntity.BITS) and BeltConveyorBlockEntity.WORD_MASK) shr
            (index % BeltConveyorBlockEntity.BITS) and 1 == 1
    }

    /**
     * Whether the conveyor makes one of each picked ball in turn, instead of copies of one at a time.
     */
    val intermittent: Boolean get() = data.get(BeltConveyorBlockEntity.MODE_INDEX) == 1

    override fun clickMenuButton(player: Player, id: Int): Boolean {
        val conveyor = conveyor ?: return false
        when (id) {
            CONTINUOUS -> conveyor.setIntermittent(false)
            INTERMITTENT -> conveyor.setIntermittent(true)
            SELECT_BALLS -> conveyor.toggleAll(0, BeltConveyorBalls.all().size)
            SELECT_MISC -> conveyor.toggleAll(BeltConveyorBalls.all().size, BeltConveyorBalls.picks().size)
            in 0 until BeltConveyorBlockEntity.PICK_LIMIT -> conveyor.toggle(id)
            else -> return false
        }
        return true
    }

    override fun quickMoveStack(player: Player, index: Int): ItemStack = ItemStack.EMPTY

    override fun stillValid(player: Player): Boolean = stillValid(access, player, BeltConveyors.BLOCK)
}
