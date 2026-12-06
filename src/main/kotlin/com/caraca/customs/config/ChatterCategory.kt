package com.caraca.customs.config

/**
 * Kinds of lines of the Pokémon chatter, each with a shortest and longest wait ([ChatterCooldownEntry]). They're no
 * timers: once a Pokémon's silence is over, kinds with shorter waits come up more often, so one kind can be made rarer
 * than the others. All of them are 15 to 180 seconds by default. The chatter jar sorts each line topic into one of them.
 * [FIGHTS] is kept for old config files; fights and battles use their own silence.
 *
 * @property id Key in the config and in the lang files.
 * @property defaultMinSeconds Shortest wait by default.
 * @property defaultMaxSeconds Longest wait by default.
 *
 * @author hadouz01
 * @since 1.8.1
 */
enum class ChatterCategory(val id: String, val defaultMinSeconds: Int, val defaultMaxSeconds: Int) {
    WORLD("world", 15, 180),
    PEOPLE("people", 15, 180),
    POKEMON("pokemon", 15, 180),
    HOME("home", 15, 180),
    TRAINER("trainer", 15, 180),
    SELF("self", 15, 180),
    MEMORIES("memories", 15, 180),
    FIGHTS("fights", 15, 180);

    /**
     * A new entry with the defaults.
     */
    fun defaultEntry(): ChatterCooldownEntry = ChatterCooldownEntry(defaultMinSeconds, defaultMaxSeconds)

    companion object {

        /**
         * The category with an id, `null` for an unknown one.
         *
         * @param id Key in the config.
         */
        fun byId(id: String): ChatterCategory? = entries.firstOrNull { it.id == id }
    }
}
