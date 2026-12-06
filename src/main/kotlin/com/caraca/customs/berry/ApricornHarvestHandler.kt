package com.caraca.customs.berry

import com.caraca.customs.armor.LeafStoneHarvests
import com.caraca.customs.config.DynamicConfig
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.events.farming.ApricornHarvestEvent
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.Block
import net.minecraft.world.phys.AABB

/**
 * The Apricorn drop boost: with it on, picking a grown Apricorn gives between the configured fewest and most of it,
 * plus the same Hoe Fortune bonus as berries. Cobblemon's loot table already dropped one, so only the rest is added.
 * The Apricorn Seeds of a harvest follow the configured chance, boost on or off. Breaking the Apricorn block keeps its
 * usual drops.
 *
 * @author hadouz01
 * @since 1.10.3
 */
object ApricornHarvestHandler {

    /**
     * Starts adding the extra Apricorns to every harvest.
     */
    fun register() {
        CobblemonEvents.APRICORN_HARVESTED.subscribe { event -> handleHarvest(event) }
    }

    /**
     * Drops the extra Apricorns of a harvest, twice over for a Leaf Stone armor wearer, whose own doubling only copies
     * the Apricorn of the loot table.
     *
     * @param event Harvest event.
     */
    private fun handleHarvest(event: ApricornHarvestEvent) {
        val data = DynamicConfig.data
        val random = event.world.random
        val multiplier = if (LeafStoneHarvests.doubles(event.player)) 2 else 1
        var apricorns = multiplier
        if (data.apricornDropBoostEnabled) {
            val rolled = data.apricornMinDrop + random.nextInt(data.apricornMaxDrop - data.apricornMinDrop + 1)
            val fortune = BerryHarvestHandler.calculateHoeFortuneBonus(event.player, random, data.defaultBerryConfig.fortuneBonus)
            val extra = (rolled - 1 + fortune) * multiplier
            if (extra > 0) Block.popResource(event.world, event.pos, ItemStack(event.apricorn.item(), extra))
            apricorns += extra
        }
        dropSeeds(event, apricorns, data.apricornSeedChance)
    }

    /**
     * Swaps the seed Cobblemon's loot table just dropped (its own 10%) for the configured chance, rolled for each Apricorn.
     * The whole part of the chance is a sure seed per Apricorn and the rest a chance of one more.
     *
     * @param event Harvest event.
     * @param apricorns Apricorns the harvest gave.
     * @param chance Chance of a seed per Apricorn.
     */
    private fun dropSeeds(event: ApricornHarvestEvent, apricorns: Int, chance: Float) {
        val seed = event.apricorn.seed()
        val area = AABB(event.pos)
        event.world.getEntitiesOfClass(ItemEntity::class.java, area) { it.tickCount == 0 && it.item.`is`(seed) }.forEach { it.discard() }
        val random = event.world.random
        val whole = chance.toInt()
        val fraction = chance - whole
        var seeds = whole * apricorns
        repeat(apricorns) { if (random.nextFloat() < fraction) seeds++ }
        if (seeds > 0) Block.popResource(event.world, event.pos, ItemStack(seed, seeds))
    }
}
