package com.caraca.customs.chatter

/**
 * A kind of moment a Pokémon reacts to right when it happens, instead of waiting for its next everyday line: rain
 * starting, a new biome or structure, a monster coming into sight, getting hurt and so on ([ChatterTriggers]). Each one
 * makes the Pokémon say a line of its topic ([ChatterLine.group]). [GAZE] is turning to look at someone, which makes it
 * talk about that one or to it ([ChatterContext.gazed]).
 *
 * @property group Topic of the lines it picks.
 * @property keys Condition keys whose values it watches, for the ones about the world.
 * @property subject Who it watches arriving, for the ones about others in sight.
 *
 * @author hadouz01
 * @since 1.8.0
 */
enum class ChatterTrigger(val group: String, val keys: List<String>, val subject: ChatterSubject?) {
    WEATHER(ChatterLine.WEATHER, listOf("weather"), null),
    PLACE(ChatterLine.PLACES, listOf("biome", "place", "dimension"), null),
    TIME(ChatterLine.TIME, listOf("period"), null),
    HEALTH(ChatterLine.HEALTH, listOf("health"), null),
    RULES(ChatterLine.RULES, listOf("rules", "gamemode", "difficulty"), null),
    SURROUNDINGS(ChatterLine.SURROUNDINGS, listOf("block"), null),
    MOBS(ChatterLine.MOBS, emptyList(), ChatterSubject.MOB),
    WILD(ChatterLine.WILD, emptyList(), ChatterSubject.WILD),
    TRAINERS(ChatterLine.TRAINERS, emptyList(), ChatterSubject.OTHER),
    TEAM(ChatterLine.TEAM, emptyList(), ChatterSubject.MATE),
    STRUCTURE(ChatterLine.PLACES, listOf("structure"), null),
    VILLAGE(ChatterLine.HOME, listOf("home_village"), null),
    GAZE(ChatterLine.GAZE, emptyList(), null),
    GEAR(ChatterLine.GEAR, listOf("trainer_hand", "trainer_armor_full", "trainer_ball", "trainer_accessory"), null)
}
