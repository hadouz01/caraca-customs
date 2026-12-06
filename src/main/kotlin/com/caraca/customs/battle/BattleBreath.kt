package com.caraca.customs.battle

import com.cobblemon.mod.common.battles.BattleRegistry
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.damagesource.DamageTypes
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player

/**
 * Players in a Pokémon battle hold their breath: under water their air neither goes down nor comes back, and they never
 * drown, so a battle started in a lake can't kill them.
 *
 * The air is frozen by [com.caraca.customs.mixin.battle.BattleAirSupplyMixin] on both sides, since the client works out
 * its own air bar too. The server reads the battle from Cobblemon's battle registry, the client from [clientInBattle].
 *
 * @author hadouz01
 * @since 1.10.8
 */
object BattleBreath {

    /**
     * Whether the player on this client is in a battle, set by the client entrypoint. Dedicated servers never ask.
     */
    @JvmField
    var clientInBattle: () -> Boolean = { false }

    /**
     * Blocks drowning damage for players in a battle.
     */
    fun register() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register { entity, source, _ ->
            !(source.`is`(DamageTypes.DROWN) && holdsBreath(entity))
        }
    }

    /**
     * Whether an entity keeps its air as it is right now.
     *
     * @param entity Entity breathing.
     * @return `true` for a player in a Pokémon battle.
     */
    @JvmStatic
    fun holdsBreath(entity: LivingEntity): Boolean = when {
        entity !is Player -> false
        entity.level().isClientSide -> clientInBattle()
        entity is ServerPlayer -> BattleRegistry.getBattleByParticipatingPlayer(entity) != null
        else -> false
    }
}
