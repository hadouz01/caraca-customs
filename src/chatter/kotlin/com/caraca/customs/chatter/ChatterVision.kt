package com.caraca.customs.chatter

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.ai.behavior.EntityTracker
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.phys.Vec3

/**
 * What a Pokémon can see: the half of the world in front of its head, 180 degrees, unless its species sees almost all
 * around it (the `wide_eyes` body group, like owls, horses, chameleons or dragonflies), and only with nothing in the way
 * for entities.
 *
 * @author hadouz01
 * @since 1.8.0
 */
object ChatterVision {

    /**
     * Body group of species that see all around them.
     */
    const val WIDE_EYES = "wide_eyes"

    /**
     * Whether a Pokémon sees all around it.
     *
     * @param entity The Pokémon.
     */
    fun seesAround(entity: PokemonEntity): Boolean = WIDE_EYES in ChatterLibrary.speciesOf(entity.pokemon.species).bodies

    /**
     * The entity a Pokémon is looking at right now (its brain's look target), like a Villager it turned to or the wild
     * Pokémon in front of it; `null` when it's looking at nothing in particular.
     *
     * @param entity The Pokémon.
     */
    fun gazeOf(entity: PokemonEntity): Entity? = runCatching {
        if (!entity.brain.hasMemoryValue(MemoryModuleType.LOOK_TARGET)) return@runCatching null
        (entity.brain.getMemory(MemoryModuleType.LOOK_TARGET).orElse(null) as? EntityTracker)?.entity
    }.getOrNull()

    /**
     * Whether a spot is in front of the Pokémon's head, on the horizontal plane.
     *
     * @param entity The Pokémon.
     * @param target Spot to check.
     * @param around Whether the Pokémon sees all around it ([seesAround]), to skip the angle.
     */
    fun inFront(entity: PokemonEntity, target: Vec3, around: Boolean): Boolean {
        if (around) return true
        val look = Vec3.directionFromRotation(0f, entity.yHeadRot)
        val toTarget = Vec3(target.x - entity.x, 0.0, target.z - entity.z)
        return toTarget.lengthSqr() < 1.0 || look.dot(toTarget) >= 0.0
    }
}
