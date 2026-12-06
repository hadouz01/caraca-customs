package com.caraca.customs.pasture

import com.caraca.CaracaCustoms
import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.CobblemonNetwork.sendPacket
import com.cobblemon.mod.common.advancement.CobblemonCriteria
import com.cobblemon.mod.common.api.pasture.PastureLinkManager
import com.cobblemon.mod.common.block.PastureBlock
import com.cobblemon.mod.common.block.entity.PokemonPastureBlockEntity
import com.cobblemon.mod.common.item.group.CobblemonItemGroups
import com.cobblemon.mod.common.net.messages.client.pasture.PokemonPasturedPacket
import com.cobblemon.mod.common.pokemon.Pokemon
import net.fabricmc.fabric.api.event.player.UseBlockCallback
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.Registry
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.Container
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.Item
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.HorizontalDirectionalBlock
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.entity.BarrelBlockEntity
import net.minecraft.world.level.block.entity.ChestBlockEntity
import net.minecraft.world.level.block.entity.HopperBlockEntity
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity
import net.minecraft.world.level.block.state.BlockBehaviour
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.material.MapColor
import net.minecraft.world.level.material.PushReaction
import net.minecraft.world.phys.AABB
import java.util.UUID

/**
 * The Portable Pasture: a pasture whose Pokémon stay inside the block instead of walking around, so there are no
 * entities to tick or draw. It keeps everything else a pasture does (the screen, metabolism, drops of its own and
 * Cobbreeding eggs), and what they make lands in a compartment as big as two chests, emptied by hoppers or straight
 * into a chest, barrel or shulker box placed right below it.
 *
 * It's a block of its own sharing Cobblemon's pasture block entity, which accepts it through `PastureBlockEntityTypeMixin`.
 *
 * @author hadouz01
 * @since 1.10.1
 */
object PortablePastures {

    private const val COBBREEDING_ID = "cobbreeding"
    private const val BLOCK_HARDNESS = 2.0f
    private const val LIGHT_ON = 13
    private const val TRANSFER_TICKS = 8L
    private const val VIEWER_TICKS = 10L
    private const val VIEWER_RANGE = 5.0
    private const val NO_ENTITY = -1

    /**
     * Whether Cobbreeding is installed, so pastures lay eggs.
     */
    val breedingLoaded: Boolean = FabricLoader.getInstance().isModLoaded(COBBREEDING_ID)

    /**
     * The Portable Pasture placed in the world.
     */
    val BLOCK: Block = PortablePastureBlock(
        BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_BROWN)
            .sound(SoundType.WOOD)
            .strength(BLOCK_HARDNESS)
            .noOcclusion()
            .pushReaction(PushReaction.BLOCK)
            .lightLevel { if (it.getValue(PastureBlock.ON) && it.getValue(PastureBlock.PART) == PastureBlock.PasturePart.TOP) LIGHT_ON else 0 }
    )

    private val ITEM: Item = BlockItem(BLOCK, Item.Properties())

    /**
     * Registers the block and its item, adds it to Cobblemon's utility tab and lets crouching players open the compartment
     * with anything in hand, since vanilla skips a block's use when a crouching player holds an item.
     */
    fun register() {
        Registry.register(BuiltInRegistries.BLOCK, CaracaCustoms.id("portable_pasture"), BLOCK)
        Registry.register(BuiltInRegistries.ITEM, CaracaCustoms.id("portable_pasture"), ITEM)
        ItemGroupEvents.modifyEntriesEvent(CobblemonItemGroups.UTILITY_ITEMS_KEY).register { it.accept(ITEM) }

        UseBlockCallback.EVENT.register { player, level, hand, hit ->
            val state = level.getBlockState(hit.blockPos)
            if (hand != InteractionHand.MAIN_HAND || !player.isShiftKeyDown || player.isSpectator || !isPortable(state)) {
                return@register InteractionResult.PASS
            }
            if (!level.isClientSide) state.useWithoutItem(level, player, hit)
            InteractionResult.sidedSuccess(level.isClientSide)
        }
    }

    /**
     * Checks a block state of Cobblemon's pasture block entity.
     *
     * @param state Block state of the block entity.
     * @return Whether it's a Portable Pasture.
     */
    @JvmStatic
    fun isPortable(state: BlockState): Boolean = state.`is`(BLOCK)

    /**
     * One tick of a Portable Pasture: what Cobblemon's pasture ticker does without its walking Pokémon, then loot, eggs,
     * the chest below and the screen light.
     *
     * @param level Level of the pasture.
     * @param pos Position of its bottom half.
     * @param state Its block state.
     * @param pasture Its block entity.
     */
    fun tick(level: ServerLevel, pos: BlockPos, state: BlockState, pasture: PokemonPastureBlockEntity) {
        pasture.ticksUntilCheck--
        if (pasture.ticksUntilCheck <= 0) pasture.checkPokemon()

        val pokemon = pasture.tetheredPokemon.mapNotNull { it.getPokemon() }
        pokemon.forEach {
            if (it.currentFullness > 0) it.tickMetabolism(1)
            if (it.interactionCooldowns.any()) it.tickInteractionCooldown(1)
        }

        val storage = pasture as PortablePastureStorage
        val compartment = storage.`caraca$compartment`()
        PastureDrops.tickPortable(level, pos, state.getValue(HorizontalDirectionalBlock.FACING), pokemon, compartment)
        if (breedingLoaded) PortablePastureBreeding.tick(level, pos, state, pokemon, storage)
        if (level.gameTime % TRANSFER_TICKS == 0L) moveDown(level, pos, compartment)
        if (level.gameTime % VIEWER_TICKS == 0L) turnOn(level, pos, state, hasViewer(level, pos))
    }

    /**
     * Whether a player can add a Pokémon, like Cobblemon's check minus the count of Pokémon walking nearby, since these
     * don't walk.
     *
     * @param pasture The pasture.
     * @param player Player adding it.
     * @param pokemon Pokémon added.
     * @param maxPerPlayer How many each player can have in it.
     */
    @JvmStatic
    fun canAdd(pasture: PokemonPastureBlockEntity, player: ServerPlayer, pokemon: Pokemon, maxPerPlayer: Int): Boolean {
        val forPlayer = pasture.tetheredPokemon.count { it.playerId == player.uuid }
        return forPlayer < maxPerPlayer && pasture.tetheredPokemon.size < pasture.getMaxTethered() && !pokemon.isFainted()
    }

    /**
     * Puts a Pokémon in the pasture without sending it out, like Cobblemon's tether with no entity.
     *
     * @param pasture The pasture.
     * @param player Player putting it in.
     * @param pokemon Pokémon put in.
     * @return Always `true`.
     */
    @JvmStatic
    fun tether(pasture: PokemonPastureBlockEntity, player: ServerPlayer, pokemon: Pokemon): Boolean {
        val tethering = PokemonPastureBlockEntity.Tethering(
            pasture.minRoamPos,
            pasture.maxRoamPos,
            player.uuid,
            player.gameProfile.name,
            UUID.randomUUID(),
            pokemon.uuid,
            Cobblemon.storage.getPC(player).uuid,
            NO_ENTITY,
            pasture.blockPos
        )
        pokemon.tetheringId = tethering.tetheringId
        pasture.tetheredPokemon.add(tethering)
        tethering.toDTO(player)?.let { player.sendPacket(PokemonPasturedPacket(it)) }
        pasture.setChanged()
        CobblemonCriteria.PASTURE_USE.trigger(player, pokemon)
        return true
    }

    /**
     * Moves what fits of the compartment into a chest, double chest, barrel or shulker box right below.
     */
    private fun moveDown(level: ServerLevel, pos: BlockPos, compartment: PortablePastureInventory) {
        if (compartment.isEmpty) return
        val below = pos.below()
        when (level.getBlockEntity(below)) {
            is ChestBlockEntity, is BarrelBlockEntity, is ShulkerBoxBlockEntity -> Unit
            else -> return
        }
        val target: Container = HopperBlockEntity.getContainerAt(level, below) ?: return
        var moved = false
        for (slot in 0 until compartment.containerSize) {
            val stack = compartment.getItem(slot)
            if (stack.isEmpty) continue
            val left = HopperBlockEntity.addItem(compartment, target, stack.copy(), Direction.UP)
            if (left.count != stack.count) {
                compartment.setItem(slot, left)
                moved = true
            }
        }
        if (moved) {
            compartment.setChanged()
            target.setChanged()
        }
    }

    private fun hasViewer(level: ServerLevel, pos: BlockPos): Boolean {
        val dimension = ResourceLocation.tryParse(level.dimensionTypeRegistration().registeredName)
        return level.getEntitiesOfClass(ServerPlayer::class.java, AABB(pos).inflate(VIEWER_RANGE)) { player ->
            PastureLinkManager.getLinkByPlayer(player)?.let { it.pos == pos && it.dimension == dimension } == true
        }.isNotEmpty()
    }

    private fun turnOn(level: ServerLevel, pos: BlockPos, state: BlockState, on: Boolean) {
        if (state.getValue(PastureBlock.ON) == on) return
        val top = level.getBlockState(pos.above())
        if (top.`is`(BLOCK)) level.setBlockAndUpdate(pos.above(), top.setValue(PastureBlock.ON, on))
        level.setBlockAndUpdate(pos, state.setValue(PastureBlock.ON, on))
    }
}
