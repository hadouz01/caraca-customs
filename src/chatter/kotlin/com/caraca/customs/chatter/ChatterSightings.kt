package com.caraca.customs.chatter

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.util.party
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.Mob
import java.util.UUID

/**
 * What each Pokémon of a party has seen, so it only talks about what's in front of it or was a moment ago:
 *
 * - Entities (mobs and other Pokémon) in its field of view ([ChatterVision]) count as seen for [GLANCE_TICKS] (5
 *   seconds) after they leave it.
 * - Mobs it saw, or that hurt it or its trainer, are remembered for [MEMORY_TICKS] (3 minutes) while they're still
 *   around, for lines about "that monster from before".
 * - Groups of blocks it saw ([ChatterBlocks]) count for [GLANCE_TICKS] too.
 *
 * Kept in memory, one slot per Pokémon of a party (up to 6 per trainer): a Pokémon that leaves every party, like one
 * moved to the PC, is forgotten on the next look.
 *
 * @author hadouz01
 * @since 1.8.0
 */
object ChatterSightings {

    /**
     * How far a Pokémon notices a mob, in blocks.
     */
    const val SIGHT_RADIUS = 8.0

    /**
     * How far a Pokémon notices other Pokémon, in blocks.
     */
    const val POKEMON_RADIUS = 24.0

    private const val GLANCE_TICKS = 100L
    private const val MEMORY_TICKS = 3 * 1200L
    private const val RECALL_RADIUS = 48.0

    private class Slot {
        val glances = HashMap<UUID, Long>()
        val mobs = HashMap<UUID, Long>()
        val blocks = HashMap<String, Long>()
    }

    private val slots = HashMap<UUID, Slot>()

    /**
     * Mobs a Pokémon can see right now: close, in front of it and with nothing in the way.
     *
     * @param entity The Pokémon out of its ball.
     */
    fun inSight(entity: PokemonEntity): List<Mob> {
        val around = ChatterVision.seesAround(entity)
        return entity.level().getEntitiesOfClass(Mob::class.java, entity.boundingBox.inflate(SIGHT_RADIUS)) { mob ->
            mob !is PokemonEntity && mob.isAlive && ChatterVision.inFront(entity, mob.position(), around) && entity.hasLineOfSight(mob)
        }
    }

    /**
     * Other Pokémon a Pokémon can see right now.
     *
     * @param entity The Pokémon out of its ball.
     */
    fun pokemonInSight(entity: PokemonEntity): List<PokemonEntity> {
        val around = ChatterVision.seesAround(entity)
        return entity.level().getEntitiesOfClass(PokemonEntity::class.java, entity.boundingBox.inflate(POKEMON_RADIUS)) { other ->
            other !== entity && other.isAlive && ChatterVision.inFront(entity, other.position(), around) && entity.hasLineOfSight(other)
        }
    }

    /**
     * Notes what a trainer's sent out Pokémon see now, and the mobs that last hurt them or the trainer.
     *
     * @param player Trainer whose Pokémon look around.
     * @param now Game time.
     */
    fun look(player: ServerPlayer, now: Long) {
        player.party().forEach { pokemon ->
            val entity = pokemon.entity ?: return@forEach
            if (!entity.isAlive) return@forEach
            val slot = slots.getOrPut(pokemon.uuid) { Slot() }
            slot.glances.values.removeIf { now - it > GLANCE_TICKS }
            slot.mobs.values.removeIf { now - it > MEMORY_TICKS }
            slot.blocks.values.removeIf { now - it > GLANCE_TICKS }
            inSight(entity).forEach {
                slot.glances[it.uuid] = now
                slot.mobs[it.uuid] = now
            }
            pokemonInSight(entity).forEach { slot.glances[it.uuid] = now }
            listOfNotNull(entity.lastHurtByMob, player.lastHurtByMob).filterIsInstance<Mob>().forEach { slot.mobs[it.uuid] = now }
        }
    }

    /**
     * Forgets the Pokémon that are in no online trainer's party anymore, like the ones sent to the PC.
     *
     * @param server Running server.
     */
    fun prune(server: MinecraftServer) {
        val party = server.playerList.players.flatMapTo(HashSet()) { player -> player.party().map { it.uuid } }
        slots.keys.retainAll(party)
    }

    /**
     * Whether a Pokémon saw an entity in the last 5 seconds, from [look].
     *
     * @param entity The Pokémon.
     * @param other Entity to check.
     * @param now Game time.
     */
    fun glanced(entity: PokemonEntity, other: Entity, now: Long): Boolean {
        val glance = slots[entity.pokemon.uuid]?.glances?.get(other.uuid) ?: return false
        return now - glance <= GLANCE_TICKS
    }

    /**
     * Mobs a Pokémon saw lately that are still alive and around, the ones in sight right now included.
     *
     * @param entity The Pokémon out of its ball.
     * @param now Game time.
     */
    fun recent(entity: PokemonEntity, now: Long): List<Mob> {
        val level = entity.level() as? ServerLevel ?: return emptyList()
        return slots[entity.pokemon.uuid]?.mobs.orEmpty()
            .filter { (_, time) -> now - time <= MEMORY_TICKS }
            .mapNotNull { (id, _) -> level.getEntity(id) as? Mob }
            .filter { it.isAlive && it.distanceToSqr(entity) <= RECALL_RADIUS * RECALL_RADIUS }
    }

    /**
     * Groups of blocks a Pokémon sees now plus the ones it saw in the last 5 seconds, noting the ones it sees.
     *
     * @param entity The Pokémon.
     * @param seenNow Groups in front of it right now.
     * @param now Game time.
     */
    fun blocks(entity: PokemonEntity, seenNow: Set<String>, now: Long): Set<String> {
        val slot = slots.getOrPut(entity.pokemon.uuid) { Slot() }
        seenNow.forEach { slot.blocks[it] = now }
        return seenNow + slot.blocks.filterValues { now - it <= GLANCE_TICKS }.keys
    }

    /**
     * Forgets what a Pokémon saw.
     *
     * @param pokemon Id of the Pokémon.
     */
    fun forget(pokemon: UUID) {
        slots -= pokemon
    }
}
