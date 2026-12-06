package com.caraca.customs.pasture

import com.caraca.customs.collector.PortableCollectors
import com.cobblemon.mod.common.api.drop.ItemDropEntry
import com.cobblemon.mod.common.block.entity.PokemonPastureBlockEntity
import com.cobblemon.mod.common.pokemon.Pokemon
import com.mojang.serialization.JsonOps
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.component.DataComponentPatch
import net.minecraft.core.registries.Registries
import net.minecraft.resources.RegistryOps
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.tags.TagKey
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.ItemStack
import java.util.UUID
import kotlin.random.Random

/**
 * The loot of the Pokémon in a pasture, Cobblemon's and the Portable Pasture alike, with no other mod needed. Each
 * Pokémon has its own countdown, in game minutes (a day is 1440, so mods that speed the day up or slow it down are
 * followed), around the average of [PastureDropConfig.dropMinutes]: half to one and a half
 * times of it. When it ends, the Pokémon rolls its whole drop table as if it had been defeated: every item entry has its
 * own chance, so a table can give several items at once or none. Items in the blocklist never drop.
 *
 * In Cobblemon's pasture the items go into a Portable Collector within reach ([PortableCollectors.collect]) or, when none has
 * room, fall on the ground near the Pokémon. In the Portable Pasture they appear straight in
 * the compartment, and what doesn't fit is dropped in front of the block.
 *
 * Countdowns live in memory only, a restart gives everyone a new one.
 *
 * @author hadouz01
 * @since 1.10.1
 */
object PastureDrops {

    private const val TICKS_PER_DAY = 24000.0
    private const val MINUTES_PER_DAY = 1440.0
    private const val MIN_FACTOR = 0.5
    private const val MAX_FACTOR = 1.5
    private const val MAX_STEP = 1200L
    private const val CLEAN_TICKS = 1200L
    private const val TAG_PREFIX = '#'

    private val clocks = HashMap<UUID, Clock>()

    /**
     * Countdown of one Pokémon.
     *
     * @property last Time of the day when it was last counted.
     * @property remaining Day ticks left until its next roll.
     * @property touched Game time it was last counted.
     */
    private class Clock(var last: Long, var remaining: Double, var touched: Long)

    /**
     * One tick of a Cobblemon pasture: its Pokémon drop their items near themselves.
     *
     * @param level Level of the pasture.
     * @param pasture Its block entity.
     */
    @JvmStatic
    fun tickRegular(level: ServerLevel, pasture: PokemonPastureBlockEntity) {
        val pokemon = pasture.tetheredPokemon.mapNotNull { it.getPokemon() }
        tick(level, pokemon) { pastured, stack ->
            if (PortableCollectors.collect(level, pasture.blockPos, stack)) return@tick
            val entity = pastured.entity
            val at = entity?.position()
            if (at != null) {
                level.addFreshEntity(ItemEntity(level, at.x, at.y + 0.3, at.z, stack))
            } else {
                spill(level, pasture.blockPos, Direction.UP, stack)
            }
        }
    }

    /**
     * One tick of a Portable Pasture: its Pokémon put their items straight into the compartment.
     *
     * @param level Level of the pasture.
     * @param pos Position of the pasture's bottom half.
     * @param facing Way the pasture faces, where what doesn't fit in the compartment lands.
     * @param pokemon Pokémon in it.
     * @param compartment Where the loot goes.
     */
    fun tickPortable(level: ServerLevel, pos: BlockPos, facing: Direction, pokemon: List<Pokemon>, compartment: PortablePastureInventory) {
        tick(level, pokemon) { _, stack ->
            if (!compartment.insert(stack)) spill(level, pos, facing, stack)
        }
    }

    private fun tick(level: ServerLevel, pokemon: List<Pokemon>, deliver: (Pokemon, ItemStack) -> Unit) {
        val now = level.dayTime
        val gameTime = level.gameTime
        if (gameTime % CLEAN_TICKS == 0L) clocks.values.removeIf { gameTime - it.touched > CLEAN_TICKS }

        for (pastured in pokemon) {
            val clock = clocks.getOrPut(pastured.uuid) { Clock(now, interval(level), gameTime) }
            val step = now - clock.last
            clock.last = now
            clock.touched = gameTime
            if (pastured.isFainted()) continue
            if (step in 1..MAX_STEP) clock.remaining -= step
            if (clock.remaining > 0) continue

            clock.remaining = interval(level)
            roll(level, pastured).forEach { deliver(pastured, it) }
        }
    }

    private fun interval(level: ServerLevel): Double {
        val average = PastureDropConfig.current.dropMinutes * TICKS_PER_DAY / MINUTES_PER_DAY
        return average * (MIN_FACTOR + level.random.nextDouble() * (MAX_FACTOR - MIN_FACTOR))
    }

    /**
     * Rolls every item entry of the Pokémon's drop table on its own, like a defeated Pokémon of the same kind.
     */
    private fun roll(level: ServerLevel, pokemon: Pokemon): List<ItemStack> {
        val blocked = PastureDropConfig.current.blocklist
        val stacks = ArrayList<ItemStack>()
        for (entry in pokemon.form.drops.entries.filterIsInstance<ItemDropEntry>()) {
            if (!entry.canDrop(pokemon) || Random.nextFloat() * 100F >= entry.percentage) continue
            val stack = stackOf(level, entry)
            if (!stack.isEmpty && !isBlocked(stack, blocked)) stacks.add(stack)
        }
        return stacks
    }

    private fun stackOf(level: ServerLevel, drop: ItemDropEntry): ItemStack {
        val item = level.registryAccess().registryOrThrow(Registries.ITEM).getOptional(drop.item).orElse(null) ?: return ItemStack.EMPTY
        val count = drop.quantityRange?.random() ?: drop.quantity
        if (count <= 0) return ItemStack.EMPTY
        val stack = ItemStack(item, count)
        drop.components?.let { components ->
            DataComponentPatch.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, level.registryAccess()), components)
                .result().ifPresent(stack::applyComponents)
        }
        return stack
    }

    private fun isBlocked(stack: ItemStack, blocked: List<String>): Boolean = blocked.any { entry ->
        if (entry.startsWith(TAG_PREFIX)) {
            val id = ResourceLocation.tryParse(entry.substring(1)) ?: return@any false
            stack.`is`(TagKey.create(Registries.ITEM, id))
        } else {
            ResourceLocation.tryParse(entry) == stack.itemHolder.unwrapKey().map { it.location() }.orElse(null)
        }
    }

    private fun spill(level: ServerLevel, pos: BlockPos, facing: Direction, stack: ItemStack) {
        val target = pos.relative(facing)
        level.addFreshEntity(ItemEntity(level, target.x + 0.5, target.y + 0.3, target.z + 0.5, stack))
    }
}
