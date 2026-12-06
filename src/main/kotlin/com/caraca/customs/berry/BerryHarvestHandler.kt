package com.caraca.customs.berry

import com.caraca.customs.config.BerryConfigEntry
import com.caraca.customs.config.DynamicConfig
import com.caraca.customs.config.Feature
import com.caraca.customs.mulch.MulchTracker
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.events.berry.BerryHarvestEvent
import com.cobblemon.mod.common.api.events.berry.BerryYieldCalculationEvent
import com.cobblemon.mod.common.api.mulch.MulchVariant
import com.cobblemon.mod.common.block.entity.BerryBlockEntity
import net.minecraft.core.registries.Registries
import net.minecraft.util.RandomSource
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.item.HoeItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.enchantment.EnchantmentHelper
import net.minecraft.world.item.enchantment.Enchantments

/**
 * Berry yields, Rich Mulch, mulch uses and Hoe Fortune drops.
 *
 * - [BerryYieldCalculationEvent]: applies the configured yield and Rich Mulch, then uses up one mulch use.
 * - [BerryHarvestEvent]: adds the Hoe Fortune drops, since it's the only event that knows who's harvesting.
 *
 * Both do nothing while [Feature.BERRY_MECHANICS] is off.
 *
 * @author hadouz01
 * @since 1.0.0
 */
object BerryHarvestHandler {

    private const val RICH_MULCH_YIELD_MULTIPLIER = 2

    /**
     * Registers the yield and harvest listeners on Cobblemon's events.
     */
    fun register() {
        CobblemonEvents.BERRY_YIELD.subscribe { event -> handleBerryYield(event) }
        CobblemonEvents.BERRY_HARVEST.subscribe { event -> handleBerryHarvest(event) }
    }

    /**
     * Replaces the native yield with the configured bounds, applies Rich Mulch and consumes one mulch use.
     *
     * @param event Yield calculation event.
     */
    private fun handleBerryYield(event: BerryYieldCalculationEvent) {
        if (!Feature.BERRY_MECHANICS.isEnabled) return
        val config = DynamicConfig.getConfigFor(event.berry.identifier.toString())
        val blockEntity = event.world.getBlockEntity(event.pos)
        val isRichMulchActive = (blockEntity as? BerryBlockEntity)?.mulchVariant == MulchVariant.RICH

        event.yield = calculateBaseYield(config, isRichMulchActive)

        (blockEntity as? MulchTracker)?.`caraca$consumeMulchHarvest`()
    }

    /**
     * Appends extra berries to the harvest drops based on the player's held Fortune hoe.
     *
     * @param event Harvest event.
     */
    private fun handleBerryHarvest(event: BerryHarvestEvent) {
        if (!Feature.BERRY_MECHANICS.isEnabled) return
        val berryItem = event.berry.item() ?: return
        val perRoll = DynamicConfig.getConfigFor(event.berry.identifier.toString()).fortuneBonus
        val bonus = calculateHoeFortuneBonus(event.player, event.world.random, perRoll)
        if (bonus > 0) {
            event.drops += ItemStack(berryItem, bonus)
        }
    }

    /**
     * Rolls the base berry amount within the configured bounds, already kept under [DynamicConfig.MAX_YIELD_CAP] by
     * [DynamicConfig.getConfigFor]. Rich Mulch doubles both bounds, never going below [DynamicConfig.MIN_RICH_MULCH_YIELD]
     * or above [DynamicConfig.MAX_RICH_MULCH_YIELD].
     *
     * @param config Settings of the berry.
     * @param isRichMulch Whether the berry has Rich Mulch.
     */
    private fun calculateBaseYield(config: BerryConfigEntry, isRichMulch: Boolean): Int {
        if (!isRichMulch) return (config.minYield..config.maxYield).random()
        return (richMulchYield(config.minYield)..richMulchYield(config.maxYield)).random()
    }

    private fun richMulchYield(yield: Int): Int {
        return (yield * RICH_MULCH_YIELD_MULTIPLIER).coerceIn(DynamicConfig.MIN_RICH_MULCH_YIELD, DynamicConfig.MAX_RICH_MULCH_YIELD)
    }

    /**
     * Rolls one chance per Fortune level of the held hoe, each success adding the berry's Fortune Quantity Bonus. Apricorns
     * use it too ([ApricornHarvestHandler]).
     *
     * @param entity Entity harvesting.
     * @param random Random used for the rolls.
     * @param perRoll Berries each successful roll adds.
     * @return How many extra berries drop.
     */
    internal fun calculateHoeFortuneBonus(entity: LivingEntity, random: RandomSource, perRoll: Int): Int {
        val hoeStack = resolveHeldHoe(entity) ?: return 0
        val fortuneLevel = resolveFortuneLevel(entity, hoeStack)
        val chancePerLevel = DynamicConfig.data.globalHoeFortuneChance

        return (0 until fortuneLevel).count { random.nextFloat() < chancePerLevel } * perRoll
    }

    /**
     * Finds a held [HoeItem] stack, checking the main hand first and the offhand second.
     *
     * @param entity Entity holding the item.
     * @return Matching hoe stack, or `null` if none is held.
     */
    private fun resolveHeldHoe(entity: LivingEntity): ItemStack? {
        return InteractionHand.entries
            .map(entity::getItemInHand)
            .firstOrNull { it.item is HoeItem }
    }

    /**
     * Gets the Fortune level of the hoe.
     *
     * @param entity Entity, for the registries.
     * @param stack Hoe stack.
     * @return Fortune level, or 0 without it.
     */
    private fun resolveFortuneLevel(entity: LivingEntity, stack: ItemStack): Int {
        val fortune = entity.level().registryAccess()
            .lookupOrThrow(Registries.ENCHANTMENT)
            .getOrThrow(Enchantments.FORTUNE)
        return EnchantmentHelper.getItemEnchantmentLevel(fortune, stack)
    }
}
