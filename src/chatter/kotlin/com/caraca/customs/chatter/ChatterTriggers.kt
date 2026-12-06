package com.caraca.customs.chatter

import com.caraca.customs.config.DynamicConfig
import net.minecraft.util.RandomSource
import java.util.EnumMap
import java.util.UUID

/**
 * Moments a sent out Pokémon reacts to as they happen ([ChatterTrigger]), outside the wait between everyday lines:
 * every few seconds [ChatterSpeaker] shows it the moment ([observe]), and when something new shows up (rain where it was
 * clear, a biome it wasn't in, a monster that wasn't in sight) it talks about it a second or two later.
 *
 * Reacting to a kind of moment makes the next reaction to it less likely for a while: 75% for 1/8 of
 * [com.caraca.customs.config.ConfigData.chatterTriggerSeconds], then 50% for 1/4, 25% for 1/2 and 10% for all of it.
 * When that time runs out with no new reaction, it's back to always reacting.
 *
 * Only kept in memory; a Pokémon sent out again doesn't react to what was already around ([restart]).
 *
 * @author hadouz01
 * @since 1.8.0
 */
object ChatterTriggers {

    private const val MIN_DELAY_TICKS = 20
    private const val MAX_DELAY_TICKS = 60
    private const val TICKS_PER_SECOND = 20.0
    private val CHANCES = doubleArrayOf(1.0, 0.75, 0.5, 0.25, 0.1)
    private val DURATIONS = doubleArrayOf(0.0, 0.125, 0.25, 0.5, 1.0)

    private class Hold(val level: Int, val until: Long)

    private class State {
        val seen = EnumMap<ChatterTrigger, Set<String>>(ChatterTrigger::class.java)
        val holds = EnumMap<ChatterTrigger, Hold>(ChatterTrigger::class.java)
        var pending: ChatterTrigger? = null
        var dueAt = 0L
    }

    private val states = HashMap<UUID, State>()

    /**
     * Compares the moment with the last one a Pokémon saw. When something new showed up and no reaction is waiting
     * yet, one of the kinds of moment that changed gets a reaction in a second or two.
     *
     * @param pokemon Id of the Pokémon.
     * @param context The Pokémon and the moment.
     * @param now Game time.
     * @param random Random source of the world.
     */
    fun observe(pokemon: UUID, context: ChatterContext, now: Long, random: RandomSource) {
        val state = states.getOrPut(pokemon) { State() }
        val changed = ChatterTrigger.entries.filter { trigger ->
            val signature = context.signatureOf(trigger)
            val before = state.seen.put(trigger, signature)
            before != null && signature.any { it !in before }
        }
        if (changed.isEmpty() || state.pending != null) return
        state.pending = changed[random.nextInt(changed.size)]
        state.dueAt = now + MIN_DELAY_TICKS + random.nextInt(MAX_DELAY_TICKS - MIN_DELAY_TICKS + 1)
    }

    /**
     * Takes the reaction a Pokémon has waiting, when its time came and the chance roll passes.
     *
     * @param pokemon Id of the Pokémon.
     * @param now Game time.
     * @param random Random source of the world.
     * @return What it reacts to, or `null` for nothing.
     */
    fun take(pokemon: UUID, now: Long, random: RandomSource): ChatterTrigger? {
        val state = states[pokemon] ?: return null
        val trigger = state.pending ?: return null
        if (now < state.dueAt) return null
        state.pending = null
        return trigger.takeIf { random.nextDouble() < chanceOf(state, trigger, now) }
    }

    /**
     * Notes that a Pokémon reacted, so the next reaction of the same kind is less likely for a while.
     *
     * @param pokemon Id of the Pokémon.
     * @param trigger What it reacted to.
     * @param now Game time.
     */
    fun reacted(pokemon: UUID, trigger: ChatterTrigger, now: Long) {
        val state = states[pokemon] ?: return
        val level = (currentLevel(state, trigger, now) + 1).coerceAtMost(CHANCES.lastIndex)
        val seconds = DynamicConfig.data.chatterTriggerSeconds * DURATIONS[level]
        state.holds[trigger] = Hold(level, now + (seconds * TICKS_PER_SECOND).toLong())
    }

    /**
     * Starts a Pokémon over when it's sent out: what's around becomes the new normal and a waiting reaction is dropped.
     * Lower chances it still has stay.
     *
     * @param pokemon Id of the Pokémon.
     */
    fun restart(pokemon: UUID) {
        states[pokemon]?.let { state ->
            state.seen.clear()
            state.pending = null
        }
    }

    /**
     * Forgets everything about a Pokémon, when its trainer leaves.
     *
     * @param pokemon Id of the Pokémon.
     */
    fun forget(pokemon: UUID) {
        states -= pokemon
    }

    private fun chanceOf(state: State, trigger: ChatterTrigger, now: Long): Double = CHANCES[currentLevel(state, trigger, now)]

    private fun currentLevel(state: State, trigger: ChatterTrigger, now: Long): Int {
        val hold = state.holds[trigger] ?: return 0
        return if (now < hold.until) hold.level else 0
    }
}
