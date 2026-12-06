package com.caraca.customs.armor

import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.block.ApricornBlock
import com.cobblemon.mod.common.block.BerryBlock
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.tags.BlockTags
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.BambooSaplingBlock
import net.minecraft.world.level.block.BambooStalkBlock
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.BushBlock
import net.minecraft.world.level.block.CactusBlock
import net.minecraft.world.level.block.ChorusFlowerBlock
import net.minecraft.world.level.block.ChorusPlantBlock
import net.minecraft.world.level.block.CocoaBlock
import net.minecraft.world.level.block.GrowingPlantBlock
import net.minecraft.world.level.block.LeavesBlock
import net.minecraft.world.level.block.SugarCaneBlock
import net.minecraft.world.level.block.VineBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.IntegerProperty

/**
 * The Leaf Stone armor's harvests: plants broken by the wearer drop twice as much, and so do berry trees, Apricorns,
 * sweet berries and glow berries picked by hand. A plant that isn't grown never doubles its own item, so placing and
 * breaking a flower or a pumpkin doesn't make more of it. Farmland under the wearer is never trampled.
 *
 * @author hadouz01
 * @since 1.10.3
 */
object LeafStoneHarvests {

    private const val AGE = "age"

    /**
     * Starts doubling Cobblemon's berry and Apricorn harvests.
     */
    fun register() {
        CobblemonEvents.BERRY_HARVEST.subscribe(Priority.LOWEST) { event ->
            if (doubles(event.player)) event.drops.addAll(event.drops.map(ItemStack::copy))
        }
        CobblemonEvents.APRICORN_HARVESTED.subscribe(Priority.LOWEST) { event ->
            if (!doubles(event.player)) return@subscribe
            val grown = event.apricorn.block().defaultBlockState().setValue(ApricornBlock.AGE, ApricornBlock.MAX_AGE)
            Block.getDrops(grown, event.world, event.pos, null).forEach { Block.popResource(event.world, event.pos, it) }
        }
    }

    /**
     * Checks whether someone harvests twice as much: a player in Leaf Stone armor.
     *
     * @param entity Who's harvesting.
     */
    @JvmStatic
    fun doubles(entity: Entity?): Boolean = entity is Player && StoneArmor.wears(entity, StoneArmorKind.LEAF)

    /**
     * Checks whether a player keeps farmland from being trampled.
     *
     * @param player Player falling on it.
     */
    @JvmStatic
    fun keepsFarmland(player: Player): Boolean = StoneArmor.wears(player, StoneArmorKind.LEAF)

    /**
     * Drops of a block broken by someone, doubled when it's a plant and they wear Leaf Stone armor.
     *
     * @param drops What the block drops.
     * @param state The block broken.
     * @param entity Who broke it.
     * @return The drops to give.
     */
    @JvmStatic
    fun dropsOf(drops: List<ItemStack>, state: BlockState, entity: Entity?): List<ItemStack> {
        if (drops.isEmpty() || !isPlant(state) || !doubles(entity)) return drops
        val grown = isGrown(state)
        val own = state.block.asItem()
        return drops + drops.filter { grown || !it.`is`(own) }.map(ItemStack::copy)
    }

    /**
     * A stack picked from a plant by hand, like sweet berries, doubled for someone in Leaf Stone armor.
     *
     * @param stack What was picked.
     * @param entity Who picked it.
     */
    @JvmStatic
    fun picked(stack: ItemStack, entity: Entity?): ItemStack = if (doubles(entity)) stack.copyWithCount(stack.count * 2) else stack

    /**
     * Drops one more glow berry after someone in Leaf Stone armor picked them.
     *
     * @param entity Who picked them.
     * @param level Level of the vine.
     * @param pos Position of the vine.
     */
    @JvmStatic
    fun pickedGlowBerries(entity: Entity?, level: Level, pos: BlockPos) {
        if (level is ServerLevel && doubles(entity)) Block.popResource(level, pos, ItemStack(Items.GLOW_BERRIES))
    }

    private fun isPlant(state: BlockState): Boolean {
        val block = state.block
        return block is BushBlock || block is SugarCaneBlock || block is CactusBlock || block is BambooStalkBlock ||
            block is BambooSaplingBlock || block is CocoaBlock || block is VineBlock || block is GrowingPlantBlock ||
            block is ChorusPlantBlock || block is ChorusFlowerBlock || block is LeavesBlock || block is BerryBlock ||
            block is ApricornBlock || state.`is`(BlockTags.CROPS) || state.`is`(Blocks.MELON) || state.`is`(Blocks.PUMPKIN)
    }

    private fun isGrown(state: BlockState): Boolean {
        val age = state.properties.firstOrNull { it.name == AGE } as? IntegerProperty ?: return false
        return state.getValue(age) == age.possibleValues.max()
    }
}
