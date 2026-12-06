package com.caraca.customs.caracatron

import com.caraca.customs.network.CaracatronMobDrop
import com.caraca.customs.progression.MobmonSpecies
import net.fabricmc.fabric.api.entity.FakePlayer
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.util.RandomSource
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.monster.MagmaCube
import net.minecraft.world.item.Item
import net.minecraft.world.level.storage.loot.LootParams
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets
import net.minecraft.world.level.storage.loot.parameters.LootContextParams
import net.minecraft.world.phys.Vec3

/**
 * Native drops of Mobmon's mobs for the Caracatron's drops page: the loot table of the mob each species stands for,
 * rolled [ROLLS] times as if a player with empty hands killed it, since Mobmon's species have no drops of their own,
 * plus the few drops the game gives in code (the Wither's Nether Star). Built when the server starts and again after a
 * datapack reload.
 *
 * @author hadouz01
 * @since 1.10.3
 */
object CaracatronMobDrops {

    private const val ROLLS = 1000

    /**
     * Mobmon species whose name isn't the mob's, with the mob they stand for.
     */
    private val RENAMED = mapOf("alpaca" to "llama", "zombie_piglin" to "zombified_piglin")

    private var cached: Map<ResourceLocation, List<CaracatronMobDrop>>? = null

    /**
     * Size Magma Cubes are rolled at, since a new one is the smallest, which drops nothing.
     */
    private const val ROLLED_SIZE = 2

    /**
     * Drops the game gives in code instead of the loot table, by species, always one at a time.
     */
    private val CODED = mapOf("wither" to ResourceLocation.withDefaultNamespace("nether_star"))

    /**
     * Builds the drops when the server starts and drops them whenever loot tables can change.
     */
    fun register() {
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register { _, _, _ -> cached = null }
        ServerLifecycleEvents.SERVER_STOPPED.register { cached = null }
        ServerLifecycleEvents.SERVER_STARTED.register { server -> dropsOf(server) }
    }

    /**
     * Drops of every Mobmon species, empty for species with no matching mob (like Herobrine). Empty without Mobmon.
     *
     * @param server Running server.
     */
    fun dropsOf(server: MinecraftServer): Map<ResourceLocation, List<CaracatronMobDrop>> {
        return cached ?: build(server.overworld()).also { cached = it }
    }

    private fun build(level: ServerLevel): Map<ResourceLocation, List<CaracatronMobDrop>> {
        val species = MobmonSpecies.all()
        if (species.isEmpty()) return emptyMap()
        val killer = FakePlayer.get(level)
        return species.associateWith { id ->
            val coded = CODED[id.path]?.let { listOf(CaracatronMobDrop(it, 100.0f, 1, 1)) }.orEmpty()
            mobOf(id)?.let { rolled(level, it, killer) }.orEmpty() + coded
        }
    }

    /**
     * Finds the mob a species stands for: the vanilla mob with its name, with or without underscores (`irongolem` is the
     * Iron Golem), or else with the first words cut off (`charged_creeper` is the Creeper). Names Mobmon changed are in
     * [RENAMED].
     */
    private fun mobOf(species: ResourceLocation): EntityType<*>? {
        val vanilla = BuiltInRegistries.ENTITY_TYPE.keySet().filter { it.namespace == ResourceLocation.DEFAULT_NAMESPACE }
        val names = generateSequence(RENAMED[species.path] ?: species.path) { name -> name.substringAfter('_', "").ifEmpty { null } }
        val found = names.firstNotNullOfOrNull { name ->
            val plain = name.replace("_", "")
            vanilla.firstOrNull { it.path == name } ?: vanilla.firstOrNull { it.path.replace("_", "") == plain }
        }
        return found?.let(BuiltInRegistries.ENTITY_TYPE::get)
    }

    private fun rolled(level: ServerLevel, type: EntityType<*>, killer: ServerPlayer): List<CaracatronMobDrop> {
        val mob = type.create(level) as? LivingEntity ?: return emptyList()
        if (mob is MagmaCube) mob.setSize(ROLLED_SIZE, false)
        val table = level.server.reloadableRegistries().getLootTable(mob.lootTable)
        val params = LootParams.Builder(level)
            .withParameter(LootContextParams.THIS_ENTITY, mob)
            .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
            .withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().playerAttack(killer))
            .withParameter(LootContextParams.ATTACKING_ENTITY, killer)
            .withParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, killer)
            .withParameter(LootContextParams.LAST_DAMAGE_PLAYER, killer)
            .create(LootContextParamSets.ENTITY)
        val random = RandomSource.create()
        val counts = linkedMapOf<Item, MutableList<Int>>()
        repeat(ROLLS) {
            table.getRandomItems(params, random.nextLong())
                .groupingBy { it.item }
                .fold(0) { total, stack -> total + stack.count }
                .forEach { (item, count) -> if (count > 0) counts.getOrPut(item) { mutableListOf() } += count }
        }
        mob.discard()
        return counts.map { (item, given) ->
            CaracatronMobDrop(BuiltInRegistries.ITEM.getKey(item), given.size * 100.0f / ROLLS, given.min(), given.max())
        }
    }
}
