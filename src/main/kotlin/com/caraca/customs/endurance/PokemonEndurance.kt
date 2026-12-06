package com.caraca.customs.endurance

import com.caraca.customs.config.Feature
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.util.party
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents
import net.minecraft.server.level.ServerPlayer
import net.minecraft.tags.DamageTypeTags
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.damagesource.DamageTypes
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.player.Player

/**
 * Pokémon that never faint from mobs or the world ([Feature.POKEMON_ENDURANCE]): a hit that would leave a Pokémon below
 * 1 HP leaves it at 1 HP instead, wild ones included, whether it comes from a Zombie, a Creeper's explosion, a Drowned's
 * trident, lava or drowning. Hits from players (and their arrows) and from other Pokémon, `/kill` and the void still
 * count; battles don't use these hits at all.
 *
 * With [Feature.POKEMON_RETREAT], a player's Pokémon goes back in its ball when it's left at 1 HP by a mob, or when its
 * trainer starts hitting a mob while it's at 1 HP, unless its nature is Bold or Brave: those keep fighting.
 *
 * @author hadouz01
 * @since 1.8.0
 */
object PokemonEndurance {

    private const val MIN_HEALTH = 1f
    private val FEARLESS = setOf("bold", "brave")

    /**
     * Starts watching the hits Pokémon and mobs take.
     */
    fun register() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(::allowDamage)
        ServerLivingEntityEvents.AFTER_DAMAGE.register { entity, source, _, _, _ -> onDamage(entity, source) }
    }

    private fun allowDamage(entity: LivingEntity, source: DamageSource, amount: Float): Boolean {
        if (entity !is PokemonEntity || !Feature.POKEMON_ENDURANCE.isEnabled || counts(source)) return true
        if (entity.health - amount >= MIN_HEALTH) return true
        entity.health = MIN_HEALTH
        if (entity.ownerUUID != null && entity.pokemon.currentHealth > 1) entity.pokemon.currentHealth = 1
        if (source.entity is Mob) retreat(entity)
        return false
    }

    /**
     * When a player hits a mob, their sent out Pokémon down to 1 HP leave the fight.
     */
    private fun onDamage(entity: LivingEntity, source: DamageSource) {
        val player = source.entity as? ServerPlayer ?: return
        if (entity !is Mob || entity is PokemonEntity) return
        player.party().mapNotNull { it.entity }.filter { it.health <= MIN_HEALTH }.forEach(::retreat)
    }

    /**
     * Whether a hit counts in full: from a player or another Pokémon, `/kill` or the void.
     */
    private fun counts(source: DamageSource): Boolean =
        source.entity is Player || source.entity is PokemonEntity || source.`is`(DamageTypes.GENERIC_KILL) ||
            source.`is`(DamageTypeTags.BYPASSES_INVULNERABILITY)

    private fun retreat(entity: PokemonEntity) {
        if (!Feature.POKEMON_RETREAT.isEnabled || entity.ownerUUID == null || entity.isBattling) return
        if (entity.pokemon.nature.name.path in FEARLESS) return
        entity.recallWithAnimation()
    }
}
