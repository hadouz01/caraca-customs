package com.caraca.customs.pasture

import com.cobblemon.mod.common.pokemon.Pokemon
import ludichat.cobbreeding.BreedingUtilities
import ludichat.cobbreeding.Cobbreeding
import ludichat.cobbreeding.CustomProperties
import ludichat.cobbreeding.EggUtilities
import ludichat.cobbreeding.utils.CobbreedingFile
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.BooleanProperty
import net.minecraft.world.level.storage.LevelResource

/**
 * Cobbreeding eggs for Portable Pastures. Cobbreeding only breeds in Cobblemon's own pasture, so the same thing happens
 * here: with breeding turned on in the pasture screen and a pair that can breed, an egg comes after Cobbreeding's
 * breeding time and goes into the compartment. Eggs only start hatching once they're in a player's inventory, like any
 * Cobbreeding egg.
 *
 * Only touched with Cobbreeding installed, its classes don't exist otherwise.
 *
 * @author hadouz01
 * @since 1.10.1
 */
object PortablePastureBreeding {

    /**
     * Cobbreeding's block properties (an egg waiting and breeding on), which its pasture screen button turns on and off.
     */
    fun properties(): List<BooleanProperty> = listOf(CustomProperties.HAS_EGG, CustomProperties.BREEDING_ACTIVATED)

    /**
     * Removes a broken pasture from Cobbreeding's files, so it stops counting toward its owner's limit of pastures with
     * breeding on.
     *
     * @param level Level of the pasture.
     * @param pos Position of its bottom half.
     */
    fun forget(level: ServerLevel, pos: BlockPos) {
        val folder = level.server.getWorldPath(LevelResource.ROOT).resolve("pokemon").resolve(Cobbreeding.MOD_ID)
        val pastures = folder.resolve("pastures").toFile()
        val owner = CobbreedingFile.getUuid(pastures, pos.toString())
        CobbreedingFile.removeCompoundTag(pastures, pos.toString())
        if (owner != null) {
            val id = owner.toString()
            CobbreedingFile.removeCompoundTag(folder.resolve(id.take(2)).resolve(id).toFile(), pos.toString())
        }
    }

    /**
     * Moves the pasture's egg timer on by one tick, laying an egg in the compartment when it's done.
     *
     * @param level Level of the pasture.
     * @param pos Position of the pasture's bottom half.
     * @param state Its block state.
     * @param pokemon Pokémon in it.
     * @param storage The pasture's compartment and timer.
     */
    fun tick(level: ServerLevel, pos: BlockPos, state: BlockState, pokemon: List<Pokemon>, storage: PortablePastureStorage) {
        if (!state.hasProperty(CustomProperties.BREEDING_ACTIVATED)) return
        val config = Cobbreeding.config
        if (level.gameTime % config.mirrorHerbTimeInTicks == 0L) BreedingUtilities.applyMirrorHerb(pokemon)

        val eggs = BreedingUtilities.getPossibleEggs(pokemon)
        if (!state.getValue(CustomProperties.BREEDING_ACTIVATED) || eggs.isEmpty()) {
            if (storage.`caraca$eggStart`() >= 0) storage.`caraca$setEggStart`(-1L)
            return
        }

        var start = storage.`caraca$eggStart`()
        if (start < 0) {
            start = level.gameTime
            storage.`caraca$setEggStart`(start)
        }
        var ticks = storage.`caraca$eggTicks`()
        if (ticks <= 0) {
            ticks = level.random.nextIntBetweenInclusive(config.minBreedingTimeInTicks, config.maxBreedingTimeInTicks)
            storage.`caraca$setEggTicks`(ticks)
        }
        if (level.gameTime - start < ticks) return

        val egg = BreedingUtilities.chooseEgg(eggs)?.let { EggUtilities.getEggFromPokemonProperties(it, null) } ?: return
        if (!storage.`caraca$compartment`().insert(egg)) return
        storage.`caraca$setEggStart`(level.gameTime)
        storage.`caraca$setEggTicks`(-1)
        if (!state.getValue(CustomProperties.HAS_EGG)) level.setBlockAndUpdate(pos, state.setValue(CustomProperties.HAS_EGG, true))
        level.playSound(null, pos, SoundEvents.CHICKEN_EGG, SoundSource.BLOCKS, 1.0f, 1.0f)
    }
}
