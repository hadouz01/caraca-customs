package com.caraca.customs.caracatron

import com.caraca.customs.config.DynamicConfig
import com.caraca.customs.config.Feature
import com.caraca.customs.network.CaracatronMaterialHarvest
import com.cobblemon.mod.common.CobblemonItems
import com.cobblemon.mod.common.block.ApricornBlock
import com.cobblemon.mod.common.block.BerryBlock
import com.cobblemon.mod.common.block.NutBushBlock
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.commands.arguments.blocks.BlockStateParser
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.tags.TagKey
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.CaveVines
import net.minecraft.world.level.block.CaveVinesBlock
import net.minecraft.world.level.block.CocoaBlock
import net.minecraft.world.level.block.CropBlock
import net.minecraft.world.level.block.NetherWartBlock
import net.minecraft.world.level.block.SweetBerryBushBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.IntegerProperty
import net.minecraft.util.RandomSource
import net.minecraft.world.level.storage.loot.LootParams
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets
import net.minecraft.world.level.storage.loot.parameters.LootContextParams
import net.minecraft.world.phys.Vec3
import org.slf4j.LoggerFactory
import java.nio.file.Files

/**
 * Plants that give items when right-clicked while grown, for the Caracatron's materials page.
 *
 * Apricorns, berries, Galarica Nut bushes, sweet berry bushes and glow berry vines always count. With RightClickHarvest
 * installed, grown crops, cocoa and nether wart count too, minus the item the mod replants.
 *
 * @author hadouz01
 * @since 1.7.11
 */
object CaracatronHarvests {

    /**
     * Mod id of RightClickHarvest, which lets crops, cocoa and nether wart be harvested with a right click.
     */
    private const val RIGHT_CLICK_HARVEST = "rightclickharvest"
    private val RIGHT_CLICK_HARVEST_BLACKLIST = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(RIGHT_CLICK_HARVEST, "blacklist"))
    private val REQUIRE_HOE = Regex("\"?requireHoe\"?\\s*:\\s*(true|false)")

    private const val ROLLS = 400
    private const val SWEET_BERRY_AGE = 3

    private val LOGGER = LoggerFactory.getLogger("caraca_customs/caracatron_harvests")

    /**
     * Gets every plant giving an item when right-clicked. Runs on the server thread.
     *
     * @param item Item identifier.
     * @param lootHarvests Harvests read from loot tables, from [buildLootHarvests].
     */
    fun harvestsOf(item: ResourceLocation, lootHarvests: Map<ResourceLocation, List<CaracatronMaterialHarvest>>): List<CaracatronMaterialHarvest> {
        return berryHarvests(item) + lootHarvests[item].orEmpty()
    }

    /**
     * Cobblemon berry trees giving the item, with the yield the mod gives them, or Cobblemon's own while berry mechanics
     * are off.
     */
    private fun berryHarvests(item: ResourceLocation): List<CaracatronMaterialHarvest> {
        return BuiltInRegistries.BLOCK.filterIsInstance<BerryBlock>().mapNotNull { block ->
            val berry = block.berry() ?: return@mapNotNull null
            if (berry.item().let(BuiltInRegistries.ITEM::getKey) != item) return@mapNotNull null
            val (min, max) = if (Feature.BERRY_MECHANICS.isEnabled) {
                DynamicConfig.getConfigFor(berry.identifier.toString()).let { it.minYield to it.maxYield }
            } else {
                berry.baseYield.first to berry.baseYield.last
            }
            harvest(block.defaultBlockState().setValue(BerryBlock.AGE, BerryBlock.FRUIT_AGE), min, max, 1.0f)
        }
    }

    /**
     * Works out the harvests that come from loot tables, rolling each one [ROLLS] times. Built with the materials index,
     * off the server thread, so it never rolls with the world's own random.
     *
     * @param server Running server.
     */
    fun buildLootHarvests(server: MinecraftServer): Map<ResourceLocation, List<CaracatronMaterialHarvest>> {
        val level = server.overworld()
        val rightClickHarvest = FabricLoader.getInstance().isModLoaded(RIGHT_CLICK_HARVEST)
        val hoe = rightClickHarvest && requiresHoe()
        val harvests = mutableMapOf<ResourceLocation, MutableList<CaracatronMaterialHarvest>>()
        fun add(item: Item, harvest: CaracatronMaterialHarvest) {
            harvests.getOrPut(BuiltInRegistries.ITEM.getKey(item)) { mutableListOf() } += harvest
        }

        BuiltInRegistries.BLOCK.forEach { block ->
            runCatching {
                when {
                    block is ApricornBlock && DynamicConfig.data.apricornDropBoostEnabled -> add(
                        block.apricorn.item(),
                        harvest(grown(block, ApricornBlock.AGE, ApricornBlock.MAX_AGE), DynamicConfig.data.apricornMinDrop, DynamicConfig.data.apricornMaxDrop, 1.0f)
                    )
                    block is ApricornBlock -> rolled(level, grown(block, ApricornBlock.AGE, ApricornBlock.MAX_AGE), null).forEach { (item, drop) ->
                        add(item, drop)
                    }
                    block is NutBushBlock -> add(CobblemonItems.GALARICA_NUTS, harvest(grown(block, NutBushBlock.AGE, NutBushBlock.MAX_AGE), 1, 2, 1.0f))
                    block is SweetBerryBushBlock -> add(
                        Items.SWEET_BERRIES,
                        harvest(grown(block, SweetBerryBushBlock.AGE, SWEET_BERRY_AGE), 2, 3, 1.0f)
                    )
                    block is CaveVinesBlock -> add(Items.GLOW_BERRIES, harvest(block.defaultBlockState().setValue(CaveVines.BERRIES, true), 1, 1, 1.0f))
                    rightClickHarvest && isRightClickCrop(block) -> {
                        val state = matureState(block) ?: return@forEach
                        if (state.`is`(RIGHT_CLICK_HARVEST_BLACKLIST)) return@forEach
                        val replant = block.getCloneItemStack(level, BlockPos.ZERO, state).item
                        rolled(level, state, replant, RIGHT_CLICK_HARVEST, hoe).forEach { (item, drop) -> add(item, drop) }
                    }
                }
            }.onFailure { LOGGER.warn("Couldn't work out the right-click harvest of {}", BuiltInRegistries.BLOCK.getKey(block), it) }
        }
        return harvests
    }

    private fun isRightClickCrop(block: Block): Boolean = block is CropBlock || block is CocoaBlock || block is NetherWartBlock

    private fun matureState(block: Block): BlockState? = when (block) {
        is CropBlock -> block.getStateForAge(block.maxAge)
        is CocoaBlock -> grown(block, CocoaBlock.AGE, CocoaBlock.MAX_AGE)
        is NetherWartBlock -> grown(block, NetherWartBlock.AGE, NetherWartBlock.MAX_AGE)
        else -> null
    }

    private fun grown(block: Block, age: IntegerProperty, value: Int): BlockState {
        return block.defaultBlockState().setValue(age, value)
    }

    /**
     * Rolls a grown plant's loot table with an empty hand and sums up what it gave.
     *
     * @param replant Item a harvest mod keeps to replant, one taken out of each roll, or `null`.
     * @return Every item given, with how many and how often.
     */
    private fun rolled(
        level: ServerLevel,
        state: BlockState,
        replant: Item?,
        mod: String? = null,
        hoe: Boolean = false
    ): List<Pair<Item, CaracatronMaterialHarvest>> {
        val table = level.server.reloadableRegistries().getLootTable(state.block.lootTable)
        val params = LootParams.Builder(level)
            .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
            .withParameter(LootContextParams.TOOL, ItemStack.EMPTY)
            .withParameter(LootContextParams.BLOCK_STATE, state)
            .create(LootContextParamSets.BLOCK)
        val random = RandomSource.create()
        val counts = mutableMapOf<Item, MutableList<Int>>()
        repeat(ROLLS) {
            val drops = table.getRandomItems(params, random.nextLong())
            val roll = drops.groupingBy { it.item }.fold(0) { total, stack -> total + stack.count }.toMutableMap()
            if (replant != null) roll.computeIfPresent(replant) { _, count -> count - 1 }
            roll.forEach { (item, count) -> if (count > 0) counts.getOrPut(item) { mutableListOf() } += count }
        }
        return counts.map { (item, given) -> item to harvest(state, given.min(), given.max(), given.size / ROLLS.toFloat(), mod, hoe) }
    }

    private fun harvest(state: BlockState, min: Int, max: Int, chance: Float, mod: String? = null, hoe: Boolean = false): CaracatronMaterialHarvest {
        return CaracatronMaterialHarvest(BlockStateParser.serialize(state), min, max, chance, mod, hoe)
    }

    /**
     * Reads RightClickHarvest's `requireHoe` option from its config file, off when it can't be read (the mod's default).
     */
    private fun requiresHoe(): Boolean {
        val configDir = FabricLoader.getInstance().configDir
        return listOf("$RIGHT_CLICK_HARVEST.json5", "$RIGHT_CLICK_HARVEST.json").firstNotNullOfOrNull { name ->
            runCatching { REQUIRE_HOE.find(Files.readString(configDir.resolve(name)))?.groupValues?.get(1) }.getOrNull()
        } == "true"
    }
}
