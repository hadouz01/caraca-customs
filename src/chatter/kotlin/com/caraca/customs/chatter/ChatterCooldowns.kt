package com.caraca.customs.chatter

import com.caraca.customs.config.ChatterCategory
import com.caraca.customs.config.DynamicConfig
import com.cobblemon.mod.common.api.pokemon.Natures
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import java.util.UUID

/**
 * How long each sent out Pokémon stays quiet. After any line it says, nothing else comes out for the hard cooldown
 * ([com.caraca.customs.config.ConfigData.chatterHardCooldownSeconds]), not even reactions; only being sent out and
 * `/caraca speak` talk through it. Lines about the trainer's fights and the Pokémon's own battles have a silence of their
 * own ([com.caraca.customs.config.ConfigData.chatterFightCooldownSeconds]), and the two don't touch each other. Quiet
 * natured Pokémon stay quiet half as long again.
 *
 * Once the silence is over, the kinds of lines ([ChatterCategory]) weigh what the Pokémon talks about: the shorter their
 * waits in the config, the more they come up ([priorityOf]). Line topics ([ChatterLine.group]) fall into the kinds by
 * [TOPICS]; topics a datapack makes up count as lines about the Pokémon itself. Only kept in memory.
 *
 * @author hadouz01
 * @since 1.8.1
 */
object ChatterCooldowns {

    private const val TICKS_PER_SECOND = 20L
    private const val QUIET_NATURE_SILENCE = 1.5

    /**
     * Kind of every topic.
     */
    private val TOPICS = mapOf(
        ChatterLine.WEATHER to ChatterCategory.WORLD,
        ChatterLine.TIME to ChatterCategory.WORLD,
        ChatterLine.SURROUNDINGS to ChatterCategory.WORLD,
        ChatterLine.PLACES to ChatterCategory.WORLD,
        ChatterLine.RULES to ChatterCategory.WORLD,
        ChatterLine.MOBS to ChatterCategory.PEOPLE,
        ChatterLine.GAZE to ChatterCategory.PEOPLE,
        ChatterLine.WILD to ChatterCategory.POKEMON,
        ChatterLine.TRAINERS to ChatterCategory.POKEMON,
        ChatterLine.TEAM to ChatterCategory.POKEMON,
        ChatterLine.HOME to ChatterCategory.HOME,
        ChatterLine.GEAR to ChatterCategory.TRAINER,
        ChatterLine.ITEMS to ChatterCategory.TRAINER,
        ChatterLine.EVENT to ChatterCategory.MEMORIES,
        ChatterLine.BATTLE to ChatterCategory.MEMORIES
    )

    private val quietUntil = HashMap<UUID, Long>()
    private val fightQuietUntil = HashMap<UUID, Long>()

    /**
     * Kind of lines a topic falls into.
     *
     * @param topic Topic of a line.
     */
    fun categoryOf(topic: String): ChatterCategory = TOPICS[topic] ?: ChatterCategory.SELF

    /**
     * Whether a Pokémon is still in its silence.
     *
     * @param pokemon Id of the Pokémon.
     * @param now Game time.
     * @param fight Whether it's about the silence of fight and battle lines.
     */
    fun isQuiet(pokemon: UUID, now: Long, fight: Boolean = false): Boolean =
        now < ((if (fight) fightQuietUntil else quietUntil)[pokemon] ?: Long.MIN_VALUE)

    /**
     * Starts a Pokémon's silence over, after it talked or was sent out.
     *
     * @param pokemon Id of the Pokémon.
     * @param entity It, out of its ball.
     * @param now Game time.
     * @param fight Whether it said a fight or battle line, which only starts that silence over.
     */
    fun hush(pokemon: UUID, entity: PokemonEntity, now: Long, fight: Boolean = false) {
        val data = DynamicConfig.data
        val seconds = if (fight) data.chatterFightCooldownSeconds else data.chatterHardCooldownSeconds
        val factor = if (entity.pokemon.effectiveNature == Natures.QUIET) QUIET_NATURE_SILENCE else 1.0
        (if (fight) fightQuietUntil else quietUntil)[pokemon] = now + (seconds * TICKS_PER_SECOND * factor).toLong()
    }

    /**
     * How much a kind of line weighs when a Pokémon picks what to talk about: the shorter its waits in the config, the
     * more it comes up. Every kind on 15 to 180 weighs the same.
     *
     * @param category Kind of lines.
     */
    fun priorityOf(category: ChatterCategory): Double {
        val cooldown = DynamicConfig.chatterCooldownOf(category)
        return 2.0 / (cooldown.minSeconds + cooldown.maxSeconds).coerceAtLeast(1)
    }

    /**
     * Forgets a Pokémon's silences, when its trainer leaves.
     *
     * @param pokemon Id of the Pokémon.
     */
    fun forget(pokemon: UUID) {
        quietUntil -= pokemon
        fightQuietUntil -= pokemon
    }
}
