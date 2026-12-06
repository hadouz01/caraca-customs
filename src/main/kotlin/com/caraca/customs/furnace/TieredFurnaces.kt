package com.caraca.customs.furnace

import com.caraca.CaracaCustoms
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents
import net.minecraft.core.BlockPos
import net.minecraft.core.Registry
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.CreativeModeTabs
import net.minecraft.world.item.Item
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.AbstractFurnaceBlock
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockBehaviour
import net.minecraft.world.level.block.state.BlockState
import java.util.EnumMap
import kotlin.math.roundToInt

/**
 * Upgraded furnaces: Copper, Iron, Gold, Diamond and Nethermond Furnaces, each cooking faster than the one before
 * ([FurnaceTier]), and the upgraders that turn a placed furnace into the next tier without breaking it.
 *
 * @author hadouz01
 * @since 1.10.2
 */
object TieredFurnaces {

    private const val COOK_TIME_KEY = "CookTime"
    private const val COOK_TIME_TOTAL_KEY = "CookTimeTotal"
    private const val NETHERMOND_RESISTANCE = 1200.0f

    private val blocks = EnumMap<FurnaceTier, TieredFurnaceBlock>(FurnaceTier::class.java)

    init {
        for (tier in FurnaceTier.entries) {
            val properties = BlockBehaviour.Properties.ofFullCopy(Blocks.BLAST_FURNACE).noOcclusion()
            if (tier == FurnaceTier.NETHERMOND) properties.explosionResistance(NETHERMOND_RESISTANCE)
            blocks[tier] = TieredFurnaceBlock(tier, properties)
        }
    }

    /**
     * Block entity shared by every tier.
     */
    val BLOCK_ENTITY: BlockEntityType<TieredFurnaceBlockEntity> =
        BlockEntityType.Builder.of(::TieredFurnaceBlockEntity, *blocks.values.toTypedArray()).build(null)

    /**
     * Registers the furnaces, their block entity and the upgraders, and adds them to the functional blocks tab after
     * the Blast Furnace.
     */
    fun register() {
        val items = mutableListOf<Item>()
        val upgraders = mutableListOf<Item>()
        for ((tier, block) in blocks) {
            val id = CaracaCustoms.id("${tier.path}_furnace")
            Registry.register(BuiltInRegistries.BLOCK, id, block)
            val properties = Item.Properties()
            if (tier == FurnaceTier.NETHERMOND) properties.fireResistant()
            items += Registry.register(BuiltInRegistries.ITEM, id, BlockItem(block, properties))
            upgraders += Registry.register(BuiltInRegistries.ITEM, CaracaCustoms.id("${tier.path}_furnace_upgrader"), FurnaceUpgraderItem(tier, Item.Properties()))
        }
        Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, CaracaCustoms.id("tiered_furnace"), BLOCK_ENTITY)

        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register { entries ->
            entries.addAfter(Items.BLAST_FURNACE, *(items + upgraders).toTypedArray())
        }
    }

    /**
     * The furnace block of a tier.
     *
     * @param tier The tier.
     */
    fun blockOf(tier: FurnaceTier): Block = blocks.getValue(tier)

    /**
     * The furnace an upgrader of [tier] works on: the tier before, or a plain Furnace for Copper.
     *
     * @param tier Tier of the upgrader.
     */
    fun blockBefore(tier: FurnaceTier): Block = tier.previous?.let(::blockOf) ?: Blocks.FURNACE

    /**
     * Whether an upgrader of [tier] works on a placed block.
     *
     * @param state State of the block.
     * @param tier Tier of the upgrader.
     */
    fun canUpgrade(state: BlockState, tier: FurnaceTier): Boolean = state.`is`(blockBefore(tier))

    /**
     * Swaps a placed furnace for one of [tier], keeping its items, name, fire and recipe experience. The cooking of the
     * item inside goes on at the new speed.
     *
     * @param level Level of the furnace.
     * @param pos Its position.
     * @param state Its current state.
     * @param tier Tier it turns into.
     */
    fun upgrade(level: ServerLevel, pos: BlockPos, state: BlockState, tier: FurnaceTier) {
        val old = level.getBlockEntity(pos) ?: return
        val registries = level.registryAccess()
        val tag = old.saveWithoutMetadata(registries)
        val ratio = (tier.previous?.speed ?: 1.0) / tier.speed
        tag.putShort(COOK_TIME_KEY, (tag.getShort(COOK_TIME_KEY) * ratio).roundToInt().toShort())
        tag.putShort(COOK_TIME_TOTAL_KEY, (tag.getShort(COOK_TIME_TOTAL_KEY) * ratio).roundToInt().coerceAtLeast(1).toShort())

        val upgraded = blockOf(tier).defaultBlockState()
            .setValue(AbstractFurnaceBlock.FACING, state.getValue(AbstractFurnaceBlock.FACING))
            .setValue(AbstractFurnaceBlock.LIT, state.getValue(AbstractFurnaceBlock.LIT))
        level.removeBlockEntity(pos)
        level.setBlock(pos, upgraded, Block.UPDATE_ALL)
        level.getBlockEntity(pos)?.let {
            it.loadWithComponents(tag, registries)
            it.setChanged()
        }
    }
}
