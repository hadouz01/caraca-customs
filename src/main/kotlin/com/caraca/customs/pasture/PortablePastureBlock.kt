package com.caraca.customs.pasture

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.CobblemonBlockEntities
import com.cobblemon.mod.common.CobblemonBlocks
import com.cobblemon.mod.common.CobblemonNetwork
import com.cobblemon.mod.common.CobblemonSounds
import com.cobblemon.mod.common.api.pasture.PastureLink
import com.cobblemon.mod.common.api.pasture.PastureLinkManager
import com.cobblemon.mod.common.api.pasture.PasturePermissionControllers
import com.cobblemon.mod.common.block.PastureBlock
import com.cobblemon.mod.common.block.entity.PokemonPastureBlockEntity
import com.cobblemon.mod.common.net.messages.client.pasture.OpenPasturePacket
import com.cobblemon.mod.common.util.isInBattle
import com.mojang.serialization.MapCodec
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundSource
import net.minecraft.world.Containers
import net.minecraft.world.InteractionResult
import net.minecraft.world.SimpleMenuProvider
import net.minecraft.world.WorldlyContainer
import net.minecraft.world.WorldlyContainerHolder
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.ChestMenu
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Explosion
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelAccessor
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.block.BaseEntityBlock
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.HorizontalDirectionalBlock
import net.minecraft.world.level.block.LevelEvent
import net.minecraft.world.level.block.Mirror
import net.minecraft.world.level.block.RenderShape
import net.minecraft.world.level.block.Rotation
import net.minecraft.world.level.block.SimpleWaterloggedBlock
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityTicker
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.block.state.properties.BooleanProperty
import net.minecraft.world.level.gameevent.GameEvent
import net.minecraft.world.level.material.FluidState
import net.minecraft.world.level.material.Fluids
import net.minecraft.world.level.pathfinder.PathComputationType
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.VoxelShape
import java.util.UUID
import java.util.function.BiConsumer

/**
 * The Portable Pasture placed in the world, two blocks tall like Cobblemon's pasture, with the same block entity, screen
 * and rules. Using it opens the pasture screen; crouching and using it opens its compartment. The block entity ticks
 * through [PortablePastures.tick], where the Pokémon stay inside instead of walking around.
 *
 * Its shape, placing, breaking and screen follow Cobblemon's `PastureBlock` (MPL-2.0), which can't be extended.
 *
 * @author hadouz01
 * @since 1.10.1
 */
class PortablePastureBlock(properties: Properties) : BaseEntityBlock(properties), SimpleWaterloggedBlock, WorldlyContainerHolder {

    companion object {
        private val CODEC: MapCodec<PortablePastureBlock> = simpleCodec(::PortablePastureBlock)
        private val FACING = HorizontalDirectionalBlock.FACING
        private val PART = PastureBlock.PART
        private val ON = PastureBlock.ON
        private val WATERLOGGED = BlockStateProperties.WATERLOGGED
        private val TITLE: Component = Component.translatable("container.caraca_customs.portable_pasture")
    }

    init {
        var state = stateDefinition.any()
            .setValue(FACING, Direction.NORTH)
            .setValue(PART, PastureBlock.PasturePart.BOTTOM)
            .setValue(ON, false)
            .setValue(WATERLOGGED, false)
        breedingProperties().forEach { state = state.setValue(it, false) }
        registerDefaultState(state)
    }

    override fun codec(): MapCodec<out BaseEntityBlock> = CODEC

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(FACING, PART, ON, WATERLOGGED)
        breedingProperties().forEach { builder.add(it) }
    }

    private fun breedingProperties(): List<BooleanProperty> =
        if (PortablePastures.breedingLoaded) PortablePastureBreeding.properties() else emptyList()

    override fun newBlockEntity(pos: BlockPos, state: BlockState): BlockEntity? =
        if (isBase(state)) PokemonPastureBlockEntity(pos, state) else null

    override fun <T : BlockEntity> getTicker(level: Level, state: BlockState, type: BlockEntityType<T>): BlockEntityTicker<T>? {
        if (level.isClientSide || type != CobblemonBlockEntities.PASTURE || !isBase(state)) return null
        return BlockEntityTicker { tickLevel, pos, tickState, blockEntity ->
            PortablePastures.tick(tickLevel as ServerLevel, pos, tickState, blockEntity as PokemonPastureBlockEntity)
        }
    }

    override fun getRenderShape(state: BlockState): RenderShape = RenderShape.MODEL

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState? {
        val above = context.clickedPos.above()
        val level = context.level
        if (level.isOutsideBuildHeight(above) || !level.getBlockState(above).canBeReplaced(context)) return null
        return defaultBlockState()
            .setValue(FACING, context.horizontalDirection)
            .setValue(WATERLOGGED, level.getFluidState(context.clickedPos).type == Fluids.WATER)
    }

    override fun canSurvive(state: BlockState, level: LevelReader, pos: BlockPos): Boolean = true

    override fun isPathfindable(state: BlockState, type: PathComputationType): Boolean = false

    /**
     * Places the top half and makes the placer the owner.
     */
    override fun setPlacedBy(level: Level, pos: BlockPos, state: BlockState, placer: LivingEntity?, stack: ItemStack) {
        val top = state.setValue(PART, PastureBlock.PasturePart.TOP).setValue(WATERLOGGED, level.getFluidState(pos.above()).type == Fluids.WATER)
        level.setBlock(pos.above(), top, UPDATE_ALL)
        level.blockUpdated(pos, Blocks.AIR)
        state.updateNeighbourShapes(level, pos, UPDATE_ALL)
        if (level is ServerLevel && placer is ServerPlayer) {
            val pasture = level.getBlockEntity(pos) as? PokemonPastureBlockEntity ?: return
            pasture.ownerId = placer.uuid
            pasture.ownerName = placer.gameProfile.name
            pasture.setChanged()
        }
    }

    /**
     * Opens the pasture screen, or the compartment while crouching.
     */
    override fun useWithoutItem(state: BlockState, level: Level, pos: BlockPos, player: Player, hitResult: BlockHitResult): InteractionResult {
        if (player !is ServerPlayer || player.isInBattle()) return InteractionResult.sidedSuccess(level.isClientSide)
        val basePos = basePosOf(state, pos)
        val pasture = level.getBlockEntity(basePos) as? PokemonPastureBlockEntity ?: return InteractionResult.SUCCESS
        if (player.isShiftKeyDown) {
            val compartment = (pasture as PortablePastureStorage).`caraca$compartment`()
            player.openMenu(SimpleMenuProvider({ id, inventory, _ -> ChestMenu.sixRows(id, inventory, compartment) }, TITLE))
            level.gameEvent(player, GameEvent.CONTAINER_OPEN, pos)
            return InteractionResult.SUCCESS
        }

        val pcId = Cobblemon.storage.getPC(player).uuid
        val linkId = UUID.randomUUID()
        val permissions = PasturePermissionControllers.permit(player, pasture)
        CobblemonNetwork.sendPacketToPlayer(
            player,
            OpenPasturePacket(pcId, linkId, pasture.getMaxTethered(), pasture.tetheredPokemon.mapNotNull { it.toDTO(player) }, permissions)
        )
        val dimension = ResourceLocation.tryParse(level.dimensionTypeRegistration().registeredName) ?: return InteractionResult.SUCCESS
        PastureLinkManager.createLink(player.uuid, PastureLink(linkId, pcId, dimension, basePos, permissions))
        level.playSound(null, pos, CobblemonSounds.PC_ON, SoundSource.BLOCKS, 0.5f, 1.0f)
        level.gameEvent(player, GameEvent.BLOCK_OPEN, pos)
        return InteractionResult.SUCCESS
    }

    /**
     * Gets the compartment for hoppers and pipes, from either half.
     */
    override fun getContainer(state: BlockState, level: LevelAccessor, pos: BlockPos): WorldlyContainer? =
        (level.getBlockEntity(basePosOf(state, pos)) as? PortablePastureStorage)?.`caraca$compartment`()

    override fun playerWillDestroy(level: Level, pos: BlockPos, state: BlockState, player: Player): BlockState {
        breakBase(level, state, pos)
        if (!level.isClientSide && player.isCreative && !isBase(state)) {
            val basePos = pos.below()
            val baseState = level.getBlockState(basePos)
            if (baseState.`is`(this) && isBase(baseState)) {
                breakBase(level, baseState, basePos)
                val replacement = if (baseState.fluidState.`is`(Fluids.WATER)) Blocks.WATER.defaultBlockState() else Blocks.AIR.defaultBlockState()
                level.setBlock(basePos, replacement, UPDATE_ALL or UPDATE_SUPPRESS_DROPS)
                level.levelEvent(player, LevelEvent.PARTICLES_DESTROY_BLOCK, basePos, getId(baseState))
            }
        }
        return super.playerWillDestroy(level, pos, state, player)
    }

    override fun onExplosionHit(state: BlockState, level: Level, pos: BlockPos, explosion: Explosion, dropConsumer: BiConsumer<ItemStack, BlockPos>) {
        val interaction = explosion.blockInteraction
        if (interaction == Explosion.BlockInteraction.DESTROY || interaction == Explosion.BlockInteraction.DESTROY_WITH_DECAY) {
            val basePos = basePosOf(state, pos)
            breakBase(level, level.getBlockState(basePos), basePos)
        }
        super.onExplosionHit(state, level, pos, explosion, dropConsumer)
    }

    override fun updateShape(
        state: BlockState,
        direction: Direction,
        neighborState: BlockState,
        level: LevelAccessor,
        pos: BlockPos,
        neighborPos: BlockPos
    ): BlockState {
        if (state.getValue(WATERLOGGED)) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level))
        if (neighborState.`is`(this)) return state
        if (!isBase(state) && neighborPos == pos.below()) return Blocks.AIR.defaultBlockState()
        if (isBase(state) && neighborPos == pos.above()) {
            breakBase(level, state, pos)
            return Blocks.AIR.defaultBlockState()
        }
        return state
    }

    override fun onRemove(state: BlockState, level: Level, pos: BlockPos, newState: BlockState, moved: Boolean) {
        if (!state.`is`(newState.block)) super.onRemove(state, level, pos, newState, moved)
    }

    /**
     * Same shape as Cobblemon's pasture facing the same way.
     */
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape =
        CobblemonBlocks.PASTURE.defaultBlockState()
            .setValue(FACING, state.getValue(FACING))
            .setValue(PART, state.getValue(PART))
            .getShape(level, pos, context)

    override fun rotate(state: BlockState, rotation: Rotation): BlockState = state.setValue(FACING, rotation.rotate(state.getValue(FACING)))

    override fun mirror(state: BlockState, mirror: Mirror): BlockState = state.rotate(mirror.getRotation(state.getValue(FACING)))

    override fun getFluidState(state: BlockState): FluidState =
        if (state.getValue(WATERLOGGED)) Fluids.WATER.getSource(false) else super.getFluidState(state)

    private fun isBase(state: BlockState): Boolean = state.getValue(PART) == PastureBlock.PasturePart.BOTTOM

    private fun basePosOf(state: BlockState, pos: BlockPos): BlockPos = if (isBase(state)) pos else pos.below()

    /**
     * Drops the compartment's items and lets the Pokémon go back to the PC, once, from the bottom half.
     */
    private fun breakBase(level: LevelAccessor, state: BlockState, pos: BlockPos) {
        if (!state.`is`(this) || !isBase(state)) return
        val pasture = level.getBlockEntity(pos) as? PokemonPastureBlockEntity ?: return
        if (level is Level && !level.isClientSide) {
            val compartment = (pasture as PortablePastureStorage).`caraca$compartment`()
            Containers.dropContents(level, pos, compartment)
            compartment.clearContent()
            if (PortablePastures.breedingLoaded && level is ServerLevel) PortablePastureBreeding.forget(level, pos)
        }
        pasture.onBroken()
    }
}
