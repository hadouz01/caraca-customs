package com.caraca.customs.painting

import com.caraca.customs.balls.CustomBallRegistry
import com.caraca.customs.balls.modules.BallTier
import com.caraca.customs.stored.StoredPokemonBalls
import com.cobblemon.mod.common.item.PokeBallItem
import com.cobblemon.mod.common.pokeball.PokeBall
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.Container
import net.minecraft.world.SimpleContainer
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.ContainerLevelAccess
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack

/**
 * The Poké Ball Painter's menu: one slot for the ball to paint and 3 rows of 2 Apricorn slots, where the top row paints
 * the top lid, the middle row the band and the bottom row the bottom lid ([rowColor]). A row left empty keeps the base
 * ball's color, and so does its sparkle when none is picked. Painting ([paint]) makes as many Colourful Balls
 * as the smallest stack used allows, taking one of each used stack per ball, and puts them in the player's inventory.
 *
 * @param id Window id.
 * @param inventory Player's inventory.
 * @param access Where the painter is, to check the player is still close to it.
 *
 * @author hadouz01
 * @since 1.9.0
 */
class PokeBallPainterMenu(id: Int, inventory: Inventory, private val access: ContainerLevelAccess) :
    AbstractContainerMenu(BallPainting.PAINTER_MENU, id) {

    /**
     * Client side menu, filled by the server's slot updates.
     */
    constructor(id: Int, inventory: Inventory) : this(id, inventory, ContainerLevelAccess.NULL)

    companion object {
        /**
         * Top left of the ball slot's item, in screen pixels from the painter's corner.
         */
        const val BASE_X = 26
        const val BASE_Y = 6

        /**
         * Top left of the first Apricorn slot's item, and the distance to the next one.
         */
        const val GRID_X = 17
        const val GRID_Y = 31
        const val GRID_STEP = 18

        /**
         * Size of the painter's part of the screen, and where the player's inventory starts below it.
         */
        const val PAINTER_WIDTH = 176
        const val PAINTER_HEIGHT = 96
        const val INVENTORY_LEFT = 0
        const val INVENTORY_TOP = 98

        private const val SLOT_STEP = 18
        private const val SLOT_MARGIN = 8
        private const val HOTBAR_GAP = 4
        private const val GRID_ROWS = 3
        private const val GRID_COLUMNS = 2
        private const val CONTAINER_SLOTS = 1 + GRID_ROWS * GRID_COLUMNS
        private val LID_ROWS = listOf(0, GRID_ROWS - 1)
        private const val INVENTORY_ROWS = 3
        private const val ROW_SLOTS = 9

        /**
         * Adds the player's inventory and hotbar to a menu, in a panel at [left], [top].
         *
         * @param menu Slot adder of the menu.
         * @param inventory Player's inventory.
         * @param top Top of the inventory panel.
         * @param left Left of the inventory panel.
         */
        fun addInventory(menu: (Slot) -> Unit, inventory: Inventory, top: Int, left: Int = INVENTORY_LEFT) {
            for (row in 0 until INVENTORY_ROWS) for (column in 0 until ROW_SLOTS) {
                val x = left + SLOT_MARGIN + column * SLOT_STEP
                menu(Slot(inventory, ROW_SLOTS + row * ROW_SLOTS + column, x, top + SLOT_MARGIN + row * SLOT_STEP))
            }
            val hotbarY = top + SLOT_MARGIN + INVENTORY_ROWS * SLOT_STEP + HOTBAR_GAP
            for (column in 0 until ROW_SLOTS) menu(Slot(inventory, column, left + SLOT_MARGIN + column * SLOT_STEP, hotbarY))
        }
    }

    private val container: Container = SimpleContainer(CONTAINER_SLOTS)

    init {
        addSlot(BallSlot(container, 0, BASE_X, BASE_Y))
        for (row in 0 until GRID_ROWS) for (column in 0 until GRID_COLUMNS) {
            addSlot(ApricornSlot(container, 1 + row * GRID_COLUMNS + column, GRID_X + column * GRID_STEP, GRID_Y + row * GRID_STEP))
        }
        addInventory(::addSlot, inventory, INVENTORY_TOP)
    }

    /**
     * The ball being painted.
     */
    val base: ItemStack get() = container.getItem(0)

    /**
     * Stacks of one row of the grid, top to bottom.
     *
     * @param row Row, 0 to 2.
     */
    fun row(row: Int): List<ItemStack> = (0 until GRID_COLUMNS).map { container.getItem(1 + row * GRID_COLUMNS + it) }

    /**
     * Color a row paints its part with: one Apricorn gives its color, mixed with the color the part already has when
     * the two mix (a gray lid and a Blue Apricorn make Iris); two Apricorns give their mix.
     *
     * @param row Row, 0 to 2.
     * @param current Color the part has now, `null` when it isn't one of the paint colors.
     * @return The color, `null` for an empty row or two Apricorns that don't mix ([unmixedRows]).
     */
    fun rowColor(row: Int, current: PaintColor?): PaintColor? {
        val colors = row(row).mapNotNull(PaintColor::ofApricorn)
        return when (colors.size) {
            0 -> null
            1 -> current?.let { PaintColor.mix(it, colors[0]) } ?: colors[0]
            else -> PaintColor.mix(colors[0], colors[1])
        }
    }

    /**
     * Rows holding two Apricorns that don't mix, which keep the painter from painting.
     */
    fun unmixedRows(): List<Int> = (0 until GRID_ROWS).filter { row ->
        val colors = row(row).mapNotNull(PaintColor::ofApricorn)
        colors.size == 2 && PaintColor.mix(colors[0], colors[1]) == null
    }

    /**
     * What painting now would give, one ball of it, or an empty stack when there's nothing to paint.
     *
     * @param sparkle Sparkle picked, `null` to keep the base ball's.
     */
    fun result(sparkle: String?): ItemStack {
        val base = base
        if (!BallPainting.isPaintable(base)) return ItemStack.EMPTY
        val ball = (base.item as? PokeBallItem)?.pokeBall ?: return ItemStack.EMPTY
        if (unmixedRows().isNotEmpty()) return ItemStack.EMPTY
        val noApricorns = (1 until CONTAINER_SLOTS).none { PaintColor.ofApricorn(container.getItem(it)) != null }
        if (noApricorns && sparkle == null) return ItemStack.EMPTY
        val under = base.get(BallPainting.PAINT) ?: paintOf(ball)
        val colors = (0 until GRID_ROWS).map { rowColor(it, under.part(it)) }

        val paint = BallPaint(colors[0], colors[1], colors[2], sparkle, named = namedColor(under)).over(under)
        return ItemStack(BallPainting.colourfulItemFor(ball)).apply { set(BallPainting.PAINT, paint) }
    }

    /**
     * Apricorn color naming the painted ball: both lids painted with two Apricorns of one color (user rule: 4 Apricorns
     * of a color on the lids, whatever the band). A lid row left empty keeps what the ball had, so painting only the band
     * of a named ball keeps its name.
     *
     * @param under Paint the ball has now.
     */
    private fun namedColor(under: BallPaint): PaintColor? = LID_ROWS.map { row ->
        val colors = row(row).mapNotNull(PaintColor::ofApricorn)
        when {
            colors.isEmpty() -> under.named
            colors.size == GRID_COLUMNS && colors.distinct().size == 1 -> colors[0]
            else -> null
        }
    }.distinct().singleOrNull()

    /**
     * Paint a ball already has before being painted: a regular ball, plain or ancient, keeps its own top lid color and a
     * white bottom lid (user rule), except the ancient ones, whose bottom lid is cream; other parts are left to the
     * ball's own look. Cobblemon's own balls with the name of a regular one (its Poké Ball, Azure Ball...) look the same,
     * so they count as regular too.
     *
     * @param ball Ball being painted.
     */
    private fun paintOf(ball: PokeBall): BallPaint {
        val id = ball.name
        val regular = CustomBallRegistry.getBallByName(id.path)?.props?.tier == BallTier.REGULAR
        val bottom = (if (BallPainting.isAncient(ball)) PaintColor.CREAM else PaintColor.WHITE).takeIf { regular }
        return BallPaint(top = PaintColor.topOfBall(id), bottom = bottom, sparkle = id.path.replace("_", ""), base = id)
    }

    /**
     * How many balls painting now makes: the smallest count among the ball and the Apricorns used.
     */
    fun count(): Int {
        val used = listOf(base) + (1 until CONTAINER_SLOTS).map(container::getItem).filterNot { it.isEmpty }
        return used.minOf { it.count }
    }

    /**
     * Paints the balls, taking one ball and one of each Apricorn used per Colourful Ball made.
     *
     * @param player Player painting.
     * @param sparkle Sparkle picked, `null` to keep the base ball's.
     */
    fun paint(player: ServerPlayer, sparkle: String?) {
        val result = result(sparkle)
        if (result.isEmpty) return
        val count = count()
        base.shrink(count)
        (1 until CONTAINER_SLOTS).map(container::getItem).filterNot { it.isEmpty }.forEach { it.shrink(count) }
        container.setChanged()
        player.inventory.placeItemBackInInventory(result.copyWithCount(count))
        broadcastChanges()
    }

    override fun quickMoveStack(player: Player, index: Int): ItemStack {
        val slot = slots.getOrNull(index)?.takeIf { it.hasItem() } ?: return ItemStack.EMPTY
        val stack = slot.item
        val original = stack.copy()
        val moved = when {
            index < CONTAINER_SLOTS -> moveItemStackTo(stack, CONTAINER_SLOTS, slots.size, true)
            BallPainting.isPaintable(stack) -> moveItemStackTo(stack, 0, 1, false)
            PaintColor.ofApricorn(stack) != null -> moveItemStackTo(stack, 1, CONTAINER_SLOTS, false)
            else -> false
        }
        if (!moved) return ItemStack.EMPTY
        if (stack.isEmpty) slot.setByPlayer(ItemStack.EMPTY) else slot.setChanged()
        return original
    }

    override fun stillValid(player: Player): Boolean = stillValid(access, player, BallPainting.PAINTER_BLOCK)

    override fun removed(player: Player) {
        super.removed(player)
        access.execute { _, _ -> clearContainer(player, container) }
    }

    /**
     * Only takes the balls that can be painted ([BallPainting.isPaintable]), regular and ancient regular ones, and never
     * one holding a Pokémon.
     */
    private class BallSlot(container: Container, index: Int, x: Int, y: Int) : Slot(container, index, x, y) {
        override fun mayPlace(stack: ItemStack): Boolean = BallPainting.isPaintable(stack) && !StoredPokemonBalls.holdsPokemon(stack)
    }

    /**
     * Only takes Apricorns.
     */
    private class ApricornSlot(container: Container, index: Int, x: Int, y: Int) : Slot(container, index, x, y) {
        override fun mayPlace(stack: ItemStack): Boolean = PaintColor.ofApricorn(stack) != null
    }
}
