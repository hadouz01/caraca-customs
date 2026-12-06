package com.caraca.customs.chatter

import com.cobblemon.mod.common.pokemon.Pokemon
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.StringTag
import net.minecraft.nbt.Tag

/**
 * What a Pokémon has said, kept in its own data so it lasts between sessions, to favor what it hasn't said yet:
 *
 * - Lines: one never said is up to 6 times as likely as one said many times ([lineWeight]).
 * - Topics ([ChatterLine.group]): saying a line of a topic makes that topic less likely next time and the other ones a
 *   bit more likely again, never further than 3 times apart ([topicWeight]). Two weather comments in a row make a third
 *   one less likely; talking about something else brings the weather back up little by little.
 *
 * @author hadouz01
 * @since 1.8.0
 */
object ChatterHistory {

    private const val KEY = "caraca_chatter_said"
    private const val LINES = "lines"
    private const val TOPICS = "topics"
    private const val REMEMBERED_LINES = 400
    private const val NOVELTY_BONUS = 5.0
    private const val TOPIC_DROP = 0.6
    private const val TOPIC_RECOVERY = 0.1
    private const val MIN_TOPIC_WEIGHT = 1.0 / 3.0
    private const val MAX_TOPIC_WEIGHT = 1.0

    /**
     * What one Pokémon said, read once per line pick.
     *
     * @property said How many times it said each line it remembers.
     * @property topics Weight of each topic, 1 when it's not written.
     */
    class Record(val said: Map<String, Int>, val topics: Map<String, Double>) {

        /**
         * How much more likely a line is for being new: 6 never said, 3.5 said once, closer to 1 the more it was said.
         *
         * @param line Line to weigh.
         */
        fun lineWeight(line: ChatterLine): Double = 1.0 + NOVELTY_BONUS / (1 + (said[line.id] ?: 0))

        /**
         * How likely a topic is now, from 1/3 right after it was talked about a lot to 1.
         *
         * @param topic Topic to weigh.
         */
        fun topicWeight(topic: String): Double = topics[topic] ?: MAX_TOPIC_WEIGHT
    }

    /**
     * Reads what a Pokémon said.
     *
     * @param pokemon Pokémon to read.
     */
    fun of(pokemon: Pokemon): Record {
        val tag = pokemon.persistentData.getCompound(KEY)
        val said = HashMap<String, Int>()
        tag.getList(LINES, Tag.TAG_STRING.toInt()).forEach { said.merge(it.asString, 1, Int::plus) }
        val topicsTag = tag.getCompound(TOPICS)
        return Record(said, topicsTag.allKeys.associateWith { topicsTag.getDouble(it) })
    }

    /**
     * Notes that a Pokémon said a line: the line joins its list (the oldest ones are forgotten past
     * [REMEMBERED_LINES]), its topic goes down and every other topic it talked about before goes back up a little.
     *
     * @param pokemon Pokémon that talked.
     * @param line What it said.
     */
    fun note(pokemon: Pokemon, line: ChatterLine) {
        val tag = pokemon.persistentData.getCompound(KEY)
        val lines = tag.getList(LINES, Tag.TAG_STRING.toInt())
        lines.add(StringTag.valueOf(line.id))
        while (lines.size > REMEMBERED_LINES) lines.removeAt(0)
        val topics = tag.getCompound(TOPICS)
        topics.allKeys.filter { it != line.group }.forEach { topic ->
            topics.putDouble(topic, (topics.getDouble(topic) + TOPIC_RECOVERY).coerceAtMost(MAX_TOPIC_WEIGHT))
        }
        val current = if (topics.contains(line.group)) topics.getDouble(line.group) else MAX_TOPIC_WEIGHT
        topics.putDouble(line.group, (current * TOPIC_DROP).coerceAtLeast(MIN_TOPIC_WEIGHT))
        val saved = CompoundTag()
        saved.put(LINES, lines)
        saved.put(TOPICS, topics)
        pokemon.persistentData.put(KEY, saved)
    }
}
