package com.caraca.customs.armor

import com.caraca.customs.mixin.armor.MobGoalsAccessor
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.tags.DamageTypeTags
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.PathfinderMob
import net.minecraft.world.entity.ai.goal.Goal
import net.minecraft.world.entity.ai.util.DefaultRandomPos
import net.minecraft.world.entity.monster.Enemy
import net.minecraft.world.entity.player.Player
import net.minecraft.world.entity.projectile.Projectile
import net.minecraft.world.phys.AABB
import java.util.EnumSet

/**
 * What the Dawn Stone armor does, on top of what every set gives:
 *
 * - Monsters keep 8 blocks away from the wearer, even while hunting them.
 * - Ranged hits (arrows, Blaze fireballs, tridents and the like) deal a quarter of their damage.
 * - Monsters in the 7×7×7 area around the wearer catch fire. The fire isn't a hit, so it angers nobody and doesn't give
 *   a Dusk Stone wearer away.
 *
 * @author hadouz01
 * @since 1.10.3
 */
object DawnStoneEffects {

    private const val KEEP_AWAY = 8.0
    private const val FLEE_RANGE = 16
    private const val FLEE_SPEED = 1.2
    private const val PUSH = 0.2
    private const val FIRE_RADIUS = 3.0
    private const val FIRE_SECONDS = 3.0f
    private const val FIRE_TICKS = 20L
    private const val RANGED_DAMAGE = 0.25f
    private const val GOAL_PRIORITY = 0

    /**
     * Starts giving every monster that walks the urge to stay away from Dawn Stone wearers.
     */
    fun register() {
        ServerEntityEvents.ENTITY_LOAD.register { entity, _ ->
            if (entity is PathfinderMob && entity is Enemy) (entity as MobGoalsAccessor).`caraca$getGoalSelector`().addGoal(GOAL_PRIORITY, KeepAwayGoal(entity))
        }
    }

    /**
     * Burns the monsters around a wearer and pushes away the ones that don't walk by goals, like Slimes and Piglins.
     *
     * @param player Player to check.
     */
    fun tick(player: ServerPlayer) {
        if (!StoneArmor.wears(player, StoneArmorKind.DAWN) || player.isSpectator) return
        val level = player.serverLevel()
        if (level.gameTime % FIRE_TICKS == 0L) burnMonsters(level, player)
        level.getEntitiesOfClass(Mob::class.java, player.boundingBox.inflate(KEEP_AWAY)) { it is Enemy && it !is PathfinderMob }.forEach { mob ->
            val away = mob.position().subtract(player.position()).multiply(1.0, 0.0, 1.0)
            if (away.lengthSqr() < KEEP_AWAY * KEEP_AWAY && away.lengthSqr() > 0) mob.push(away.normalize().scale(PUSH))
        }
    }

    /**
     * Damage multiplier of a hit: a quarter for ranged hits on someone in Dawn Stone armor.
     *
     * @param entity Who's hit.
     * @param source What hit them.
     */
    @JvmStatic
    fun damageMultiplier(entity: LivingEntity, source: DamageSource): Float {
        val ranged = source.`is`(DamageTypeTags.IS_PROJECTILE) || source.directEntity is Projectile
        return if (ranged && StoneArmor.wears(entity, StoneArmorKind.DAWN)) RANGED_DAMAGE else 1.0f
    }

    private fun burnMonsters(level: ServerLevel, player: ServerPlayer) {
        val area = AABB(player.blockPosition()).inflate(FIRE_RADIUS)
        level.getEntitiesOfClass(Mob::class.java, area) { it is Enemy && !it.fireImmune() }.forEach { it.igniteForSeconds(FIRE_SECONDS) }
    }

    private fun nearestWearer(mob: Mob, range: Double): Player? = mob.level().players()
        .filter { !it.isSpectator && it.distanceToSqr(mob) < range * range && StoneArmor.wears(it, StoneArmorKind.DAWN) }
        .minByOrNull { it.distanceToSqr(mob) }

    /**
     * Makes a monster walk away from a Dawn Stone wearer closer than 8 blocks. It takes over movement, so the monster
     * stops chasing while it backs off.
     */
    private class KeepAwayGoal(private val mob: PathfinderMob) : Goal() {

        private var from: Player? = null

        init {
            flags = EnumSet.of(Flag.MOVE)
        }

        override fun canUse(): Boolean {
            from = nearestWearer(mob, KEEP_AWAY)
            return from != null
        }

        override fun canContinueToUse(): Boolean = from?.let { it.isAlive && nearestWearer(mob, KEEP_AWAY) === it } == true

        override fun start() = flee()

        override fun tick() {
            if (mob.navigation.isDone) flee()
        }

        override fun stop() {
            from = null
            mob.navigation.stop()
        }

        override fun requiresUpdateEveryTick(): Boolean = true

        private fun flee() {
            val player = from ?: return
            val spot = DefaultRandomPos.getPosAway(mob, FLEE_RANGE, KEEP_AWAY.toInt(), player.position()) ?: return
            mob.navigation.moveTo(spot.x, spot.y, spot.z, FLEE_SPEED)
        }
    }
}
