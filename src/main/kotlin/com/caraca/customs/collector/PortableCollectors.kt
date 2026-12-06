package com.caraca.customs.collector

import com.caraca.CaracaCustoms
import com.cobblemon.mod.common.item.group.CobblemonItemGroups
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents
import net.minecraft.core.BlockPos
import net.minecraft.core.Registry
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockBehaviour
import net.minecraft.world.level.material.MapColor

/**
 * The Portable Collector: a block with 9 slots that catches what the Pokémon of Cobblemon's pastures nearby would drop
 * on the ground ([PastureDrops]). Hoppers can take its items out, nothing goes in through them.
 *
 * @author hadouz01
 * @since 1.10.11
 */
object PortableCollectors {

    private const val BLOCK_HARDNESS = 2.0f
    private const val RANGE = 2

    /**
     * The Portable Collector block.
     */
    val BLOCK: Block = PortableCollectorBlock(
        BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_BROWN)
            .sound(SoundType.WOOD)
            .strength(BLOCK_HARDNESS)
            .noOcclusion()
    )

    /**
     * Block entity of the Portable Collector.
     */
    val BLOCK_ENTITY: BlockEntityType<PortableCollectorBlockEntity> =
        BlockEntityType.Builder.of(::PortableCollectorBlockEntity, BLOCK).build(null)

    /**
     * Registers the block, its item and its block entity, and adds the item to Cobblemon's utility tab.
     */
    fun register() {
        val id = CaracaCustoms.id("portable_collector")
        Registry.register(BuiltInRegistries.BLOCK, id, BLOCK)
        val item = Registry.register(BuiltInRegistries.ITEM, id, BlockItem(BLOCK, Item.Properties()))
        Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id, BLOCK_ENTITY)
        ItemGroupEvents.modifyEntriesEvent(CobblemonItemGroups.UTILITY_ITEMS_KEY).register { it.accept(item) }
    }

    /**
     * Puts what a pasture's Pokémon dropped in the first Portable Collector within 2 blocks of it on every axis (a cube
     * of 5 by 5 by 5 around the collector) that has room for all of it.
     *
     * @param level Level of the pasture.
     * @param pasture Position of the pasture's block entity.
     * @param stack What was dropped.
     * @return Whether a collector took it.
     */
    fun collect(level: ServerLevel, pasture: BlockPos, stack: ItemStack): Boolean {
        for (pos in BlockPos.betweenClosed(pasture.offset(-RANGE, -RANGE, -RANGE), pasture.offset(RANGE, RANGE, RANGE))) {
            if (!level.isLoaded(pos) || !level.getBlockState(pos).`is`(BLOCK)) continue
            if ((level.getBlockEntity(pos) as? PortableCollectorBlockEntity)?.insert(stack) == true) return true
        }
        return false
    }
}
