package com.caraca.customs.network

import net.minecraft.network.FriendlyByteBuf
import net.minecraft.resources.ResourceLocation

/**
 * One condition of an evolution, simplified for the Caracatron 3000. The client turns [kind] and [values] into text, so
 * items, moves, biomes and times show in the player's language.
 *
 * @property kind What it checks, like `level`, `friendship`, `time` or `held_item`.
 * @property values Raw values of the check, like a level, an item id or a time range.
 * @property inner Conditions inside it, for `any` (one of them) and `not` (none of them).
 *
 * @author hadouz01
 * @since 1.10.3
 */
data class CaracatronEvolutionRequirement(val kind: String, val values: List<String>, val inner: List<CaracatronEvolutionRequirement> = emptyList()) {

    /**
     * Writes this condition to a buffer.
     *
     * @param buf Buffer to write to.
     */
    fun write(buf: FriendlyByteBuf) {
        buf.writeUtf(kind)
        buf.writeCollection(values, FriendlyByteBuf::writeUtf)
        buf.writeCollection(inner) { out, requirement -> requirement.write(out) }
    }

    companion object {
        /**
         * Reads a condition written by [write].
         *
         * @param buf Source buffer.
         * @return The decoded condition.
         */
        fun read(buf: FriendlyByteBuf): CaracatronEvolutionRequirement = CaracatronEvolutionRequirement(
            kind = buf.readUtf(),
            values = buf.readList(FriendlyByteBuf::readUtf),
            inner = buf.readList(::read)
        )
    }
}

/**
 * One evolution of a species' evolution line: who evolves into whom, how, and what it needs.
 *
 * @property from Species that evolves.
 * @property fromForm Form that evolves, empty for the usual one.
 * @property to Species it becomes.
 * @property toForm Form it becomes, empty for the usual one.
 * @property method `level_up`, `trade`, `item_interaction` or `block_click`.
 * @property context Item used, block clicked or trade partner, empty when the method needs none.
 * @property consumesHeldItem Whether the held item is used up.
 * @property requirements Everything else it needs.
 *
 * @author hadouz01
 * @since 1.10.3
 */
data class CaracatronEvolutionStep(
    val from: ResourceLocation,
    val fromForm: String,
    val to: ResourceLocation,
    val toForm: String,
    val method: String,
    val context: String,
    val consumesHeldItem: Boolean,
    val requirements: List<CaracatronEvolutionRequirement>
) {
    /**
     * Writes this evolution to a buffer.
     *
     * @param buf Buffer to write to.
     */
    fun write(buf: FriendlyByteBuf) {
        buf.writeResourceLocation(from)
        buf.writeUtf(fromForm)
        buf.writeResourceLocation(to)
        buf.writeUtf(toForm)
        buf.writeUtf(method)
        buf.writeUtf(context)
        buf.writeBoolean(consumesHeldItem)
        buf.writeCollection(requirements) { out, requirement -> requirement.write(out) }
    }

    companion object {
        /**
         * Reads an evolution written by [write].
         *
         * @param buf Source buffer.
         * @return The decoded evolution.
         */
        fun read(buf: FriendlyByteBuf): CaracatronEvolutionStep = CaracatronEvolutionStep(
            from = buf.readResourceLocation(),
            fromForm = buf.readUtf(),
            to = buf.readResourceLocation(),
            toForm = buf.readUtf(),
            method = buf.readUtf(),
            context = buf.readUtf(),
            consumesHeldItem = buf.readBoolean(),
            requirements = buf.readList(CaracatronEvolutionRequirement::read)
        )
    }
}
