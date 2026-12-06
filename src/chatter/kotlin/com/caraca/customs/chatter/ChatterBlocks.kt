package com.caraca.customs.chatter

import com.cobblemon.mod.common.block.ApricornBlock
import com.cobblemon.mod.common.block.BerryBlock
import com.cobblemon.mod.common.block.HealingMachineBlock
import com.cobblemon.mod.common.block.PCBlock
import com.cobblemon.mod.common.block.PastureBlock
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.tags.BlockTags
import net.minecraft.tags.FluidTags
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.decoration.ItemFrame
import net.minecraft.world.entity.decoration.Painting
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.AbstractCauldronBlock
import net.minecraft.world.level.block.AbstractFurnaceBlock
import net.minecraft.world.level.block.BarrelBlock
import net.minecraft.world.level.block.BellBlock
import net.minecraft.world.level.block.BrewingStandBlock
import net.minecraft.world.level.block.ComposterBlock
import net.minecraft.world.level.block.FarmBlock
import net.minecraft.world.level.block.FlowerPotBlock
import net.minecraft.world.level.block.LadderBlock
import net.minecraft.world.level.block.LanternBlock
import net.minecraft.world.level.block.StairBlock
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.CampfireBlock
import net.minecraft.world.level.block.ChestBlock
import net.minecraft.world.level.block.CocoaBlock
import net.minecraft.world.level.block.CropBlock
import net.minecraft.world.level.block.NetherPortalBlock
import net.minecraft.world.level.block.NetherWartBlock
import net.minecraft.world.level.block.StemBlock
import net.minecraft.world.level.block.SweetBerryBushBlock
import net.minecraft.world.level.block.state.BlockState

/**
 * Groups of blocks a Pokémon notices around it, for the `block` condition of chatter lines, like `water` for a Fire type
 * to keep an eye on or `crops` for a Grass type to cheer about.
 *
 * Everything within [RADIUS] blocks around and [HEIGHT] blocks above and below counts, water only while the Pokémon
 * isn't standing in it.
 *
 * @author hadouz01
 * @since 1.8.0
 */
object ChatterBlocks {

    private const val RADIUS = 6
    private const val HEIGHT = 3
    private const val WATER = "water"
    private const val WINDOW = "window"
    private val HORIZONTAL = listOf(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST)
    private val SCULK = setOf(Blocks.SCULK, Blocks.SCULK_VEIN, Blocks.SCULK_SENSOR, Blocks.CALIBRATED_SCULK_SENSOR, Blocks.SCULK_SHRIEKER, Blocks.SCULK_CATALYST)
    private val AMETHYST = setOf(Blocks.AMETHYST_BLOCK, Blocks.BUDDING_AMETHYST, Blocks.AMETHYST_CLUSTER, Blocks.LARGE_AMETHYST_BUD, Blocks.MEDIUM_AMETHYST_BUD)
    private val MUSHROOMS = setOf(Blocks.RED_MUSHROOM, Blocks.BROWN_MUSHROOM, Blocks.RED_MUSHROOM_BLOCK, Blocks.BROWN_MUSHROOM_BLOCK, Blocks.MUSHROOM_STEM)
    private val SOUL = setOf(Blocks.SOUL_FIRE, Blocks.SOUL_CAMPFIRE, Blocks.SOUL_LANTERN, Blocks.SOUL_TORCH, Blocks.SOUL_WALL_TORCH)
    private val METAL = setOf(Blocks.IRON_BARS, Blocks.IRON_DOOR, Blocks.IRON_TRAPDOOR, Blocks.CHAIN, Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE)
    private val REDSTONE = setOf(Blocks.REDSTONE_WIRE, Blocks.REDSTONE_BLOCK, Blocks.REDSTONE_TORCH, Blocks.REDSTONE_WALL_TORCH, Blocks.REPEATER, Blocks.COMPARATOR)
    private val DRIPSTONE = setOf(Blocks.POINTED_DRIPSTONE, Blocks.DRIPSTONE_BLOCK)
    private val OBSIDIAN = setOf(Blocks.OBSIDIAN, Blocks.CRYING_OBSIDIAN)

    /**
     * Groups of the blocks around a spot.
     *
     * @param level World to look in.
     * @param center Where the Pokémon stands.
     * @param sees Whether the Pokémon sees a spot, to leave out what's behind it ([ChatterVision]); everything by default.
     * @return Group names, like `water`, `lava`, `crops`, `flowers`, `ore` or `healer`.
     */
    fun near(level: Level, center: BlockPos, sees: (Vec3) -> Boolean = { true }): Set<String> {
        val groups = HashSet<String>()
        val inWater = level.getFluidState(center).`is`(FluidTags.WATER)
        BlockPos.betweenClosed(center.offset(-RADIUS, -HEIGHT, -RADIUS), center.offset(RADIUS, HEIGHT, RADIUS)).forEach { pos ->
            val state = level.getBlockState(pos)
            if (state.isAir || !sees(Vec3.atCenterOf(pos))) return@forEach
            val fluid = state.fluidState
            if (!fluid.isEmpty) {
                if (fluid.`is`(FluidTags.WATER) && !inWater) groups += WATER
                if (fluid.`is`(FluidTags.LAVA)) groups += "lava"
            }
            groupsOf(state, groups)
            buildsOf(level, pos.immutable(), state, groups)
        }
        val area = AABB(center).inflate(RADIUS.toDouble(), HEIGHT.toDouble(), RADIUS.toDouble())
        level.getEntitiesOfClass(Entity::class.java, area) { (it is Painting || it is ItemFrame || it is ArmorStand) && sees(it.position()) }
            .forEach { entity ->
                groups += when (entity) {
                    is Painting -> "painting"
                    is ItemFrame -> "item_frame"
                    else -> "armor_stand"
                }
            }
        return groups
    }

    /**
     * Things players build and place: stairs, glass, windows (glass in a wall, framed by other blocks on one side at
     * least), aquariums (water with glass beside it), fences, doors, potted plants, farmland, workstations and
     * decorations.
     */
    private fun buildsOf(level: Level, pos: BlockPos, state: BlockState, groups: MutableSet<String>) {
        val block = state.block
        if (isGlass(state)) {
            groups += "glass"
            if (isWindow(level, pos)) groups += WINDOW
        }
        if (state.fluidState.`is`(FluidTags.WATER) && HORIZONTAL.any { isGlass(level.getBlockState(pos.relative(it))) }) groups += "aquarium"
        when (block) {
            is StairBlock -> groups += "stairs"
            is FlowerPotBlock -> if (block.potted != Blocks.AIR) groups += "potted_plant"
            is FarmBlock -> groups += "farmland"
            is AbstractFurnaceBlock -> groups += "furnace"
            is LanternBlock -> groups += "lantern"
            is BellBlock -> groups += "bell"
            is ComposterBlock -> groups += "composter"
            is BarrelBlock -> groups += "barrel"
            is BrewingStandBlock -> groups += "brewing_stand"
            is AbstractCauldronBlock -> groups += "cauldron"
            is LadderBlock -> groups += "ladder"
        }
        if (state.`is`(BlockTags.FENCES) || state.`is`(BlockTags.FENCE_GATES)) groups += "fence"
        if (state.`is`(BlockTags.DOORS)) groups += "door"
        if (state.`is`(BlockTags.WOOL_CARPETS)) groups += "carpet"
        if (state.`is`(BlockTags.WOOL)) groups += "wool"
        if (state.`is`(BlockTags.ALL_SIGNS)) groups += "sign"
        if (state.`is`(BlockTags.RAILS)) groups += "rail"
        if (state.`is`(BlockTags.CANDLES)) groups += "candle"
        if (state.`is`(BlockTags.SHULKER_BOXES)) groups += "shulker_box"
        when (block) {
            Blocks.CRAFTING_TABLE -> groups += "crafting_table"
            Blocks.BOOKSHELF, Blocks.CHISELED_BOOKSHELF, Blocks.LECTERN -> groups += "bookshelf"
            Blocks.ENCHANTING_TABLE -> groups += "enchanting_table"
            Blocks.JUKEBOX, Blocks.NOTE_BLOCK -> groups += "music"
            Blocks.COAL_BLOCK -> groups += "coal"
            Blocks.TORCH, Blocks.WALL_TORCH -> groups += "torch"
        }
    }

    private fun isGlass(state: BlockState): Boolean =
        state.`is`(ConventionalBlockTags.GLASS_BLOCKS) || state.`is`(ConventionalBlockTags.GLASS_PANES)

    /**
     * Glass in a wall: along one horizontal line, both sides are glass or solid blocks, and at least one block around it
     * (sides, above or below) is a solid block that isn't glass, the frame.
     */
    private fun isWindow(level: Level, pos: BlockPos): Boolean {
        fun wall(at: BlockPos): Boolean = level.getBlockState(at).let { isGlass(it) || it.isCollisionShapeFullBlock(level, at) }
        fun frame(at: BlockPos): Boolean = level.getBlockState(at).let { !isGlass(it) && it.isCollisionShapeFullBlock(level, at) }
        val inWall = wall(pos.east()) && wall(pos.west()) || wall(pos.north()) && wall(pos.south())
        return inWall && (HORIZONTAL.any { frame(pos.relative(it)) } || frame(pos.above()) || frame(pos.below()))
    }

    private fun groupsOf(state: BlockState, groups: MutableSet<String>) {
        val block = state.block
        when {
            block in SOUL || state.`is`(BlockTags.SOUL_FIRE_BASE_BLOCKS) -> groups += "soul"
            state.`is`(BlockTags.FIRE) -> groups += "fire"
            block is CampfireBlock && state.getValue(CampfireBlock.LIT) -> groups += "campfire"
        }
        when (block) {
            is BerryBlock -> groups += setOf("crops", "berries")
            is SweetBerryBushBlock -> groups += setOf("crops", "berries")
            is ApricornBlock -> groups += "apricorns"
            is CropBlock, is StemBlock, is CocoaBlock, is NetherWartBlock -> groups += "crops"
            is HealingMachineBlock -> groups += "healer"
            is PCBlock -> groups += "pc"
            is PastureBlock -> groups += "pasture"
            is ChestBlock -> groups += "chest"
            is NetherPortalBlock -> groups += "portal"
        }
        if (state.`is`(BlockTags.FLOWERS)) groups += "flowers"
        if (block in MUSHROOMS) groups += "mushroom"
        if (state.`is`(BlockTags.BEEHIVES)) groups += "beehive"
        if (state.`is`(BlockTags.SNOW)) groups += "snow"
        if (state.`is`(BlockTags.ICE)) groups += "ice"
        if (block == Blocks.MAGMA_BLOCK) groups += "magma"
        if (block == Blocks.CACTUS) groups += "cactus"
        if (state.`is`(ConventionalBlockTags.ORES)) groups += "ore"
        if (state.`is`(ConventionalBlockTags.DIAMOND_ORES) || state.`is`(ConventionalBlockTags.EMERALD_ORES) ||
            state.`is`(ConventionalBlockTags.STORAGE_BLOCKS_DIAMOND) || state.`is`(ConventionalBlockTags.STORAGE_BLOCKS_EMERALD)
        ) groups += "gems"
        if (state.`is`(ConventionalBlockTags.GOLD_ORES) || state.`is`(ConventionalBlockTags.STORAGE_BLOCKS_GOLD) ||
            state.`is`(ConventionalBlockTags.STORAGE_BLOCKS_RAW_GOLD)
        ) groups += "gold"
        if (state.`is`(ConventionalBlockTags.COPPER_ORES) || state.`is`(ConventionalBlockTags.STORAGE_BLOCKS_COPPER) ||
            state.`is`(ConventionalBlockTags.STORAGE_BLOCKS_RAW_COPPER)
        ) groups += "copper"
        if (block in METAL || state.`is`(BlockTags.ANVIL) || state.`is`(ConventionalBlockTags.STORAGE_BLOCKS_IRON) ||
            state.`is`(ConventionalBlockTags.STORAGE_BLOCKS_RAW_IRON)
        ) groups += "metal"
        if (block in AMETHYST) groups += "amethyst"
        if (block in DRIPSTONE) groups += "dripstone"
        if (block in OBSIDIAN) groups += "obsidian"
        if (block in SCULK) groups += "sculk"
        if (block in REDSTONE) groups += "redstone"
        if (block == Blocks.LIGHTNING_ROD) groups += "lightning_rod"
        if (block == Blocks.TNT) groups += "tnt"
        if (state.`is`(BlockTags.BEDS)) groups += "bed"
        if (block == Blocks.HAY_BLOCK) groups += "hay"
        if (state.`is`(BlockTags.CANDLE_CAKES) || block == Blocks.CAKE) groups += "cake"
        if (state.`is`(BlockTags.CORALS) || state.`is`(BlockTags.CORAL_BLOCKS)) groups += "coral"
    }
}
