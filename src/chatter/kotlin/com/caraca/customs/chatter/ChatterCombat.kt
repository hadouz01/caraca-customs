package com.caraca.customs.chatter

import com.cobblemon.mod.common.entity.npc.NPCEntity
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.util.party
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.tags.EntityTypeTags
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.animal.Animal
import net.minecraft.world.entity.animal.AbstractGolem
import net.minecraft.world.entity.monster.Enemy
import net.minecraft.world.entity.npc.AbstractVillager
import java.util.UUID

/**
 * Lines about a trainer's own fights with mobs, said by their sent out Pokémon, each one staying quiet for the fight
 * silence ([com.caraca.customs.config.ConfigData.chatterFightCooldownSeconds]) after its last one, apart from the
 * everyday silence:
 *
 * - `fight`: the trainer hit a mob or NPC in the last [FIGHT_TICKS] (2 seconds). `weapon` is what they hit with
 *   ([ChatterGear.handOf], or `bow`/`crossbow`/`trident` for shots), `foe_kind` the mob's id and `foe_group` its groups
 *   ([groupsOf]), `foe_rank` `boss`, `elite` or `normal`; `{target}` names it.
 * - `kill`: the trainer just defeated one, with the same values.
 * - `threat`: monsters within [THREAT_RADIUS] blocks are after the trainer: `threat` is `one`, `few` (up to 4) or
 *   `horde` (more than 4), `threat_kind` and `threat_group` what they are; `{threat}` names one.
 *
 * Only said while the trainer is fighting or being hunted.
 *
 * @author hadouz01
 * @since 1.8.0
 */
object ChatterCombat {

    const val FIGHT = "fight"
    const val KILL = "kill"
    const val THREAT = "threat"

    private const val CHECK_TICKS = 10
    private const val FIGHT_TICKS = 40L
    private const val KILL_TICKS = 60L
    private const val THREAT_RADIUS = 16.0
    private const val HORDE = 4
    private val BOSSES = setOf("ender_dragon", "wither", "warden", "elder_guardian")
    private val ELITES = setOf("ravager", "evoker", "piglin_brute", "breeze", "illusioner", "vindicator")
    private val NETHER = setOf(
        "blaze", "ghast", "magma_cube", "piglin", "piglin_brute", "zombified_piglin", "hoglin", "zoglin", "wither_skeleton", "strider", "wither"
    )
    private val END = setOf("enderman", "endermite", "shulker", "ender_dragon")

    private class Fight(val target: LivingEntity, val weapon: String, val time: Long, val killed: Boolean)

    private val fights = HashMap<UUID, Fight>()
    private var ticks = 0

    /**
     * Starts watching the hits and kills of every trainer.
     */
    fun register() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register { entity, source, _, _, _ -> onHit(entity, source, false) }
        ServerLivingEntityEvents.AFTER_DEATH.register { entity, source -> onHit(entity, source, true) }
    }

    private fun onHit(entity: LivingEntity, source: DamageSource, killed: Boolean) {
        val player = source.entity as? ServerPlayer ?: return
        if (entity !is Mob || entity is PokemonEntity) return
        val direct = source.directEntity
        val weapon = when {
            direct == null || direct == player -> ChatterGear.handOf(player.mainHandItem)
            else -> shotOf(BuiltInRegistries.ENTITY_TYPE.getKey(direct.type).path)
        }
        fights[player.uuid] = Fight(entity, weapon, player.server.overworld().gameTime, killed)
    }

    /**
     * Lets one sent out Pokémon of each fighting or hunted trainer say a line about it.
     *
     * @param server Running server.
     */
    fun tick(server: MinecraftServer) {
        if (++ticks % CHECK_TICKS != 0) return
        val now = server.overworld().gameTime
        server.playerList.players.forEach { player ->
            val fight = fights[player.uuid]?.takeIf { now - it.time <= if (it.killed) KILL_TICKS else FIGHT_TICKS }
            val hunters = player.serverLevel().getEntitiesOfClass(Mob::class.java, player.boundingBox.inflate(THREAT_RADIUS)) {
                it is Enemy && it.isAlive && it.target == player
            }
            if (fight == null && hunters.isEmpty()) return@forEach
            val speakers = player.party()
                .mapNotNull { pokemon -> pokemon.entity?.takeIf { it.isAlive && !it.isBattling }?.let { pokemon to it } }
                .filter { (pokemon, _) -> !ChatterCooldowns.isQuiet(pokemon.uuid, now, fight = true) }
            if (speakers.isEmpty()) return@forEach
            val (pokemon, entity) = speakers[player.random.nextInt(speakers.size)]
            val values = HashMap<String, Set<String>>()
            val names = HashMap<String, Component>()
            val event = when {
                fight != null -> {
                    values["weapon"] = setOf(fight.weapon)
                    values["foe_kind"] = setOf(kindOf(fight.target))
                    values["foe_group"] = groupsOf(fight.target)
                    values["foe_rank"] = setOf(rankOf(fight.target))
                    names["target"] = fight.target.name
                    if (fight.killed) KILL else FIGHT
                }
                else -> THREAT
            }
            if (hunters.isNotEmpty()) {
                values["threat"] = setOf(
                    when {
                        hunters.size > HORDE -> "horde"
                        hunters.size > 1 -> "few"
                        else -> "one"
                    }
                )
                values["threat_kind"] = hunters.mapTo(HashSet(), ::kindOf)
                values["threat_group"] = hunters.flatMapTo(HashSet(), ::groupsOf)
                names["threat"] = hunters.first().name
            }
            if (ChatterSpeaker.reactToFight(pokemon, entity, player, event, values, names, now) && fight?.killed == true) fights -= player.uuid
        }
    }

    /**
     * Forgets a trainer's fights, when they leave.
     *
     * @param player Trainer.
     */
    fun forget(player: ServerPlayer) {
        fights -= player.uuid
    }

    private fun shotOf(projectile: String): String = when {
        projectile == "trident" -> "trident"
        "arrow" in projectile -> "bow"
        else -> "other"
    }

    private fun kindOf(entity: LivingEntity): String = BuiltInRegistries.ENTITY_TYPE.getKey(entity.type).path

    private fun rankOf(entity: LivingEntity): String {
        val kind = kindOf(entity)
        return when {
            kind in BOSSES || entity.type.`is`(ConventionalEntityTypeTags.BOSSES) -> "boss"
            kind in ELITES -> "elite"
            else -> "normal"
        }
    }

    /**
     * Groups of a mob: undead, arthropod, illager, aquatic, nether, end, golem, animal, npc, creeper, slime, monster.
     */
    private fun groupsOf(entity: LivingEntity): Set<String> {
        val kind = kindOf(entity)
        val groups = HashSet<String>()
        if (entity.type.`is`(EntityTypeTags.UNDEAD)) groups += "undead"
        if (entity.type.`is`(EntityTypeTags.ARTHROPOD)) groups += "arthropod"
        if (entity.type.`is`(EntityTypeTags.ILLAGER)) groups += "illager"
        if (entity.type.`is`(EntityTypeTags.AQUATIC)) groups += "aquatic"
        if (kind in NETHER) groups += "nether"
        if (kind in END) groups += "end"
        if (entity is AbstractGolem) groups += "golem"
        if (entity is Animal) groups += "animal"
        if (entity is NPCEntity || entity is AbstractVillager) groups += "npc"
        if (kind == "creeper") groups += "creeper"
        if (kind == "slime" || kind == "magma_cube") groups += "slime"
        if (entity is Enemy) groups += "monster"
        return groups
    }
}
