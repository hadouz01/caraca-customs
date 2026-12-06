package com.caraca.customs.chatter

import com.google.gson.JsonObject

/**
 * How a nature changes the way a Pokémon talks, from `nature_tones.json`: how often it talks, whether it goes for short
 * lines and how much it likes each tone of line ([ChatterLine.tones]). A Brave baby still finds a spooky forest spooky,
 * but never says the scared lines, and an Impish Pokémon never says the calm ones. Its types then keep the nature inside
 * their limits ([ChatterLibrary.voiceOf]): an Affectionate Umbreon is still a Dark type, so it never says the sweet lines.
 *
 * @property talk How often it talks, 1 as usual, 0.5 half as often.
 * @property short How much it goes for short lines; above 1 they come up more and long ones less.
 * @property tones How likely each tone is, 1 as usual, 0 never.
 * @property typeTones How likely each tone is by the Pokémon's types, from `type_tones.json`; empty for the nature alone.
 *
 * @author hadouz01
 * @since 1.8.0
 */
data class ChatterNature(val talk: Double, val short: Double, val tones: Map<String, Double>, val typeTones: Map<String, Double> = emptyMap()) {

    /**
     * How likely a line of these tones is, the product of each tone's weight.
     *
     * @param lineTones Tones of the line.
     */
    fun toneWeight(lineTones: Set<String>): Double = lineTones.fold(1.0) { weight, tone -> weight * (tones[tone] ?: 1.0) }

    /**
     * How likely a line is by its tones, its types' liking included. Lines written for a type (`type` or `types_all`)
     * skip [typeTones], since they already talk the way that type does.
     *
     * @param line Line to weigh.
     */
    fun toneWeight(line: ChatterLine): Double {
        val byNature = toneWeight(line.tones)
        if (line.condition.asksType) return byNature
        return line.tones.fold(byNature) { weight, tone -> weight * (typeTones[tone] ?: 1.0) }
    }

    /**
     * How likely a line of this length is: short lines times [short], long lines divided by it.
     *
     * @param length Length of the line's text, snippets left out.
     */
    fun lengthWeight(length: Int): Double = when {
        length <= SHORT_LENGTH -> short
        length >= LONG_LENGTH -> 1.0 / short
        else -> 1.0
    }

    companion object {
        private const val SHORT_LENGTH = 70
        private const val LONG_LENGTH = 120
        private const val MIN_TALK = 0.1
        private const val MAX_TALK = 5.0
        private const val MIN_SHORT = 0.2
        private const val MAX_SHORT = 5.0

        /**
         * A nature that changes nothing.
         */
        val PLAIN = ChatterNature(1.0, 1.0, emptyMap())

        /**
         * Reads a nature as written in `nature_tones.json`, like `{"talk": 0.55, "short": 2.5, "tones": {"excited": 0.4}}`.
         *
         * @param json The nature's object.
         */
        fun of(json: JsonObject): ChatterNature = ChatterNature(
            json.get("talk")?.asDouble?.coerceIn(MIN_TALK, MAX_TALK) ?: 1.0,
            json.get("short")?.asDouble?.coerceIn(MIN_SHORT, MAX_SHORT) ?: 1.0,
            json.getAsJsonObject("tones")?.entrySet()?.associate { (tone, weight) -> tone.lowercase() to weight.asDouble.coerceAtLeast(0.0) }.orEmpty()
        )
    }
}
