package com.caraca.customs.conveyor

import net.minecraft.world.item.Item
import net.minecraft.world.item.Items

/**
 * The things a Belt Conveyor makes that aren't Poké Balls, the ones on the Misc tab of its screen. Each one has its own
 * recipe, a number of one item for a number of another, and takes the same 5 seconds as a ball. The conveyor always shows
 * a plain Poké Ball going across for them.
 *
 * @author hadouz01
 * @since 1.10.11
 */
object BeltConveyorMisc {

    /**
     * One thing the conveyor makes.
     *
     * @property result Item it makes.
     * @property amount How many of them one craft gives.
     * @property needs What one craft takes, every one of them.
     */
    class Entry(val result: Item, val amount: Int, val needs: List<Need>) {

        constructor(result: Item, amount: Int, ingredient: Item, needed: Int) : this(result, amount, listOf(Need(listOf(ingredient), needed)))
    }

    /**
     * One ingredient of an entry.
     *
     * @property items Items that count for it, the first one the container has is used.
     * @property count How many of them one craft uses.
     */
    class Need(val items: List<Item>, val count: Int)

    /**
     * Everything on the Misc tab, in the order of its grid.
     */
    val ENTRIES: List<Entry> = listOf(
        Entry(Items.BREAD, 1, Items.WHEAT, 6),
        Entry(Items.BONE_MEAL, 3, Items.BONE, 1),
        Entry(Items.BONE_MEAL, 27, Items.BONE_BLOCK, 1),
        Entry(Items.PAPER, 3, Items.SUGAR_CANE, 3),
        Entry(Items.TORCH, 8, listOf(Need(listOf(Items.COAL, Items.CHARCOAL), 1), Need(listOf(Items.STICK), 1))),
        Entry(Items.ARROW, 4, listOf(Need(listOf(Items.FLINT), 1), Need(listOf(Items.STICK), 1), Need(listOf(Items.FEATHER), 1))),
        Entry(Items.RAIL, 16, listOf(Need(listOf(Items.IRON_INGOT), 6), Need(listOf(Items.STICK), 1))),
        Entry(
            Items.POWERED_RAIL, 6,
            listOf(Need(listOf(Items.GOLD_INGOT), 6), Need(listOf(Items.STICK), 1), Need(listOf(Items.REDSTONE), 1))
        ),
        Entry(Items.BOOK, 1, listOf(Need(listOf(Items.PAPER), 3), Need(listOf(Items.LEATHER), 1))),
        Entry(Items.GLASS_BOTTLE, 3, Items.GLASS, 3),
        Entry(Items.GOLDEN_CARROT, 1, listOf(Need(listOf(Items.GOLD_NUGGET), 8), Need(listOf(Items.CARROT), 1))),
        Entry(Items.GOLD_INGOT, 1, Items.GOLD_NUGGET, 9),
        Entry(Items.IRON_INGOT, 1, Items.IRON_NUGGET, 9)
    )

    /**
     * Items whose recipes are read from the game, not written here (every crafting recipe of the server that makes a
     * ladder, so wooden ladders of other mods like Carved count), made like the balls.
     */
    val RECIPE_ITEMS: List<Item> = listOf(Items.LADDER)

    /**
     * The items of [ENTRIES], in the same order, each one once even when it has several recipes, then [RECIPE_ITEMS].
     */
    val ITEMS: List<Item> = ENTRIES.map { it.result }.distinct() + RECIPE_ITEMS

    /**
     * Finds the recipes that make an item. The conveyor uses the first one whose ingredient the container behind it has.
     *
     * @param item Item to look for.
     * @return Its entries, empty when it isn't a Misc item.
     */
    fun entriesOf(item: Item): List<Entry> = ENTRIES.filter { it.result === item }
}
