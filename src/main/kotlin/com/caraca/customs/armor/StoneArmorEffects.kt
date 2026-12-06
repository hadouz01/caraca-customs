package com.caraca.customs.armor

import com.caraca.CaracaCustoms
import com.caraca.customs.mixin.armor.AbstractFurnaceBlockEntityAccessor
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.minecraft.core.BlockPos
import net.minecraft.core.Holder
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.tags.DamageTypeTags
import net.minecraft.util.Mth
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.ai.attributes.Attribute
import net.minecraft.world.entity.ai.attributes.AttributeModifier
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.ai.memory.MemoryStatus
import net.minecraft.world.entity.monster.Enemy
import net.minecraft.world.entity.monster.warden.Warden
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.AbstractFurnaceBlock
import net.minecraft.world.level.block.BonemealableBlock
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.GrassBlock
import net.minecraft.world.level.block.LevelEvent
import net.minecraft.world.level.block.LiquidBlock
import net.minecraft.world.level.block.MossBlock
import net.minecraft.world.level.block.NyliumBlock
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.CollisionContext
import java.util.UUID
import kotlin.math.abs

/**
 * What each evolution stone armor does while at least two working pieces of it are worn ([StoneArmor.wears]). Every
 * set also gives 5 more health points and a torch's light ([StoneArmorLight]).
 *
 * - Fire Stone: no fire or lava damage, furnaces nearby burn without fuel, hits set the target on fire.
 * - Leaf Stone: walking bone meals the plants nearby, no trampled farmland and twice the plant drops ([LeafStoneHarvests]).
 * - Water Stone: breathing, swimming, mining and fighting under water like on land.
 * - Moon Stone: faster walking, higher jumps, soft falls with no fall damage and no trampled farmland.
 * - Ice Stone: water freezes under the wearer's feet and powder snow does no harm.
 * - Dusk Stone: no mob goes after the wearer, unless they hit a monster in the last 1.5 seconds, Endermen can be looked
 *   at, hits wither the target.
 * - Dawn Stone: monsters keep away, ranged hits do a quarter, monsters nearby burn ([DawnStoneEffects]).
 *
 * Effects that change movement are attribute modifiers, since players move on their own client.
 *
 * @author hadouz01
 * @since 1.10.1
 */
object StoneArmorEffects {

    private const val AREA_RADIUS = 1
    private const val LEAF_TICKS = 10L
    private const val DUSK_TICKS = 10L
    private const val DUSK_RANGE = 32.0
    private const val ICE_RADIUS = 3
    private const val FROSTED_ICE_MIN_TICKS = 60
    private const val FROSTED_ICE_MAX_TICKS = 120
    private const val BURN_SECONDS = 4.0f
    private const val WITHER_TICKS = 100
    private const val WITHER_AMPLIFIER = 1
    private const val MIN_STEP_SQR = 1.0E-4
    private const val HEATED_BURN_TICKS = 2
    private const val DUSK_REVEAL_TICKS = 30L

    private val MODIFIERS: Map<StoneArmorKind, List<Bonus>> = mapOf(
        StoneArmorKind.WATER to listOf(
            Bonus(Attributes.OXYGEN_BONUS, "water_stone_breath", 1024.0, AttributeModifier.Operation.ADD_VALUE),
            Bonus(Attributes.WATER_MOVEMENT_EFFICIENCY, "water_stone_swim", 1.0, AttributeModifier.Operation.ADD_VALUE),
            Bonus(Attributes.SUBMERGED_MINING_SPEED, "water_stone_mining", 0.8, AttributeModifier.Operation.ADD_VALUE)
        ),
        StoneArmorKind.MOON to listOf(
            Bonus(Attributes.MOVEMENT_SPEED, "moon_stone_speed", 0.2, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
            Bonus(Attributes.JUMP_STRENGTH, "moon_stone_jump", 0.1, AttributeModifier.Operation.ADD_VALUE),
            Bonus(Attributes.GRAVITY, "moon_stone_gravity", -0.3, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
            Bonus(Attributes.FALL_DAMAGE_MULTIPLIER, "moon_stone_fall", -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
        )
    )

    private val HEALTH = Bonus(Attributes.MAX_HEALTH, "stone_armor_health", 10.0, AttributeModifier.Operation.ADD_VALUE)

    private val lastPositions = HashMap<UUID, Vec3>()
    private val revealedUntil = HashMap<UUID, Long>()
    private val lastBonemeal = HashMap<UUID, Long>()

    /**
     * Starts checking every player each tick and listening to damage.
     */
    fun register() {
        StoneArmorLight.register()
        LeafStoneHarvests.register()
        DawnStoneEffects.register()
        ServerTickEvents.END_SERVER_TICK.register { server -> server.playerList.players.forEach(::tick) }
        ServerLivingEntityEvents.ALLOW_DAMAGE.register { entity, source, _ -> !isImmune(entity, source) }
        ServerLivingEntityEvents.ALLOW_DAMAGE.register { entity, source, _ ->
            revealOnHit(entity, source)
            true
        }
        ServerLivingEntityEvents.AFTER_DAMAGE.register { entity, source, _, taken, blocked ->
            if (!blocked && taken > 0) onHit(entity, source)
        }
        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ ->
            lastPositions -= handler.player.uuid
            lastBonemeal -= handler.player.uuid
            revealedUntil -= handler.player.uuid
        }
    }

    private fun tick(player: ServerPlayer) {
        val level = player.serverLevel()
        val now = level.gameTime
        val position = player.position()
        val moved = lastPositions.put(player.uuid, position)?.let { last ->
            val dx = position.x - last.x
            val dz = position.z - last.z
            dx * dx + dz * dz > MIN_STEP_SQR
        } == true

        MODIFIERS.forEach { (kind, bonuses) ->
            val wearing = StoneArmor.wears(player, kind)
            bonuses.forEach { it.apply(player, wearing) }
        }
        HEALTH.apply(player, StoneArmor.wearsAny(player))
        StoneArmorLight.tick(player)
        DawnStoneEffects.tick(player)

        if (StoneArmor.wears(player, StoneArmorKind.FIRE) && player.isOnFire) player.clearFire()
        if (StoneArmor.wears(player, StoneArmorKind.WATER) && player.isUnderWater) player.airSupply = player.maxAirSupply
        if (StoneArmor.wears(player, StoneArmorKind.ICE)) {
            player.ticksFrozen = 0
            if (moved && player.onGround() && !player.isPassenger) freezeWater(level, player)
        }
        if (moved && StoneArmor.wears(player, StoneArmorKind.LEAF) && now - (lastBonemeal[player.uuid] ?: Long.MIN_VALUE / 2) >= LEAF_TICKS) {
            lastBonemeal[player.uuid] = now
            growPlants(level, player.blockPosition())
        }
        if (now % DUSK_TICKS == 0L && StoneArmor.wears(player, StoneArmorKind.DUSK) && !isRevealed(player)) calmMobs(level, player)
    }

    /**
     * Checks whether a mob may go after someone: never after a player wearing Dusk Stone armor, unless they hit a
     * monster in the last 1.5 seconds.
     *
     * @param target Who the mob wants to go after.
     * @return Whether it's hidden from mobs.
     */
    @JvmStatic
    fun isHidden(target: LivingEntity?): Boolean = target is Player && StoneArmor.wears(target, StoneArmorKind.DUSK) && !isRevealed(target)

    private fun isRevealed(player: Player): Boolean = (revealedUntil[player.uuid] ?: return false) > player.level().gameTime

    private fun revealOnHit(target: LivingEntity, source: DamageSource) {
        val attacker = source.entity as? Player ?: return
        if (target !is Enemy || !StoneArmor.wears(attacker, StoneArmorKind.DUSK)) return
        revealedUntil[attacker.uuid] = attacker.level().gameTime + DUSK_REVEAL_TICKS
    }

    /**
     * Checks whether someone sees under lava like on land: anyone in Fire Stone armor. Read by the client's fog.
     *
     * @param entity Who's looking.
     */
    @JvmStatic
    fun seesInLava(entity: Entity?): Boolean = entity is LivingEntity && StoneArmor.wears(entity, StoneArmorKind.FIRE)

    /**
     * Multiplier of a player's mining speed: Water Stone armor takes away the 5× slowdown of mining while floating in
     * water, Minecraft's other water slowdown is lifted by the mining speed attribute.
     *
     * @param player Player mining.
     */
    @JvmStatic
    fun miningMultiplier(player: Player): Float =
        if (!player.onGround() && player.isInWater && StoneArmor.wears(player, StoneArmorKind.WATER)) 5.0f else 1.0f

    /**
     * Keeps a furnace burning without fuel while a player in Fire Stone armor is in the 3×3×3 area around it and it has
     * something to cook. Called at the start of each furnace tick.
     *
     * @param level Level of the furnace.
     * @param pos Its position.
     * @param state Its block state.
     * @param furnace The furnace.
     */
    @JvmStatic
    fun heatFurnace(level: Level, pos: BlockPos, state: BlockState, furnace: AbstractFurnaceBlockEntity) {
        if (furnace.getItem(0).isEmpty || !isHeated(level, pos)) return
        val access = furnace as AbstractFurnaceBlockEntityAccessor
        if (access.`caraca$getLitTime`() >= HEATED_BURN_TICKS) return
        access.`caraca$setLitTime`(HEATED_BURN_TICKS)
        access.`caraca$setLitDuration`(HEATED_BURN_TICKS)
        if (state.hasProperty(AbstractFurnaceBlock.LIT) && !state.getValue(AbstractFurnaceBlock.LIT)) {
            level.setBlock(pos, state.setValue(AbstractFurnaceBlock.LIT, true), 3)
        }
    }

    private fun isHeated(level: Level, pos: BlockPos): Boolean = level.players().any { player ->
        !player.isSpectator &&
            abs(player.blockX - pos.x) <= AREA_RADIUS && abs(player.blockY - pos.y) <= AREA_RADIUS && abs(player.blockZ - pos.z) <= AREA_RADIUS &&
            StoneArmor.wears(player, StoneArmorKind.FIRE)
    }

    private fun isImmune(entity: LivingEntity, source: DamageSource): Boolean =
        (source.`is`(DamageTypeTags.IS_FIRE) && StoneArmor.wears(entity, StoneArmorKind.FIRE)) ||
            (source.`is`(DamageTypeTags.IS_FREEZING) && StoneArmor.wears(entity, StoneArmorKind.ICE))

    private fun onHit(target: LivingEntity, source: DamageSource) {
        val attacker = source.entity as? LivingEntity ?: return
        if (attacker === target) return
        if (StoneArmor.wears(attacker, StoneArmorKind.FIRE)) target.igniteForSeconds(BURN_SECONDS)
        if (StoneArmor.wears(attacker, StoneArmorKind.DUSK)) target.addEffect(MobEffectInstance(MobEffects.WITHER, WITHER_TICKS, WITHER_AMPLIFIER), attacker)
    }

    private fun growPlants(level: ServerLevel, feet: BlockPos) {
        for (pos in BlockPos.betweenClosed(feet.offset(-AREA_RADIUS, -1, -AREA_RADIUS), feet.offset(AREA_RADIUS, 1, AREA_RADIUS))) {
            val state = level.getBlockState(pos)
            val block = state.block as? BonemealableBlock ?: continue
            if (block is GrassBlock || block is NyliumBlock || block is MossBlock) continue
            if (!block.isValidBonemealTarget(level, pos, state)) continue
            val at = pos.immutable()
            if (block.isBonemealSuccess(level, level.random, at, state)) block.performBonemeal(level, level.random, at, state)
            level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_PLANT_GROWTH, at, 0)
        }
    }

    private fun freezeWater(level: ServerLevel, player: ServerPlayer) {
        val center = player.position()
        val below = player.blockPosition().below()
        val ice = Blocks.FROSTED_ICE.defaultBlockState()
        for (pos in BlockPos.betweenClosed(below.offset(-ICE_RADIUS, 0, -ICE_RADIUS), below.offset(ICE_RADIUS, 0, ICE_RADIUS))) {
            if (pos.distToCenterSqr(center.x, pos.y + 0.5, center.z) >= ICE_RADIUS * ICE_RADIUS) continue
            if (!level.getBlockState(pos.above()).isAir) continue
            val state = level.getBlockState(pos)
            if (!state.`is`(Blocks.WATER) || state.getValue(LiquidBlock.LEVEL) != 0) continue
            if (!ice.canSurvive(level, pos) || !level.isUnobstructed(ice, pos, CollisionContext.empty())) continue
            val at = pos.immutable()
            level.setBlockAndUpdate(at, ice)
            level.scheduleTick(at, Blocks.FROSTED_ICE, Mth.nextInt(level.random, FROSTED_ICE_MIN_TICKS, FROSTED_ICE_MAX_TICKS))
        }
    }

    private fun calmMobs(level: ServerLevel, player: ServerPlayer) {
        level.getEntitiesOfClass(Mob::class.java, AABB(player.blockPosition()).inflate(DUSK_RANGE)).forEach { mob ->
            if (mob.target === player) mob.target = null
            val brain = mob.brain
            if (brain.checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.VALUE_PRESENT) &&
                brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) === player
            ) brain.eraseMemory(MemoryModuleType.ATTACK_TARGET)
            if (brain.checkMemory(MemoryModuleType.ANGRY_AT, MemoryStatus.VALUE_PRESENT) &&
                brain.getMemory(MemoryModuleType.ANGRY_AT).orElse(null) == player.uuid
            ) brain.eraseMemory(MemoryModuleType.ANGRY_AT)
            if (mob is Warden) mob.clearAnger(player)
        }
    }

    /**
     * An attribute bonus of a set, added while it's worn.
     */
    private class Bonus(val attribute: Holder<Attribute>, name: String, val amount: Double, val operation: AttributeModifier.Operation) {

        val id: ResourceLocation = CaracaCustoms.id(name)

        fun apply(player: ServerPlayer, wearing: Boolean) {
            val instance = player.getAttribute(attribute) ?: return
            val has = instance.hasModifier(id)
            if (wearing && !has) instance.addTransientModifier(AttributeModifier(id, amount, operation))
            if (!wearing && has) instance.removeModifier(id)
        }
    }
}
