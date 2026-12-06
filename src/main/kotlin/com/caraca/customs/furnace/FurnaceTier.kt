package com.caraca.customs.furnace

/**
 * The tiers of upgraded furnaces, from Copper to Nethermond. Each one cooks [speed] times faster than a plain Furnace
 * and is made from the tier before it (the Copper Furnace from a plain Furnace).
 *
 * @property path Name of the material, prefix of the furnace and upgrader ids.
 * @property speed How many times faster than a plain Furnace it cooks.
 *
 * @author hadouz01
 * @since 1.10.2
 */
enum class FurnaceTier(val path: String, val speed: Double) {
    COPPER("copper", 1.5),
    IRON("iron", 2.0),
    GOLD("gold", 3.0),
    DIAMOND("diamond", 4.5),
    NETHERMOND("nethermond", 8.0);

    /**
     * The tier this one is made from, or `null` for Copper, which is made from a plain Furnace.
     */
    val previous: FurnaceTier?
        get() = entries.getOrNull(ordinal - 1)
}
