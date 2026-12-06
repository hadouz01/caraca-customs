package com.caraca.customs.chatter

import com.google.gson.JsonElement
import com.google.gson.JsonObject

/**
 * One thing a Pokémon can say, with the conditions that let it say it.
 *
 * @property id Name of the line, unique in its file, used so a Pokémon doesn't repeat itself too soon.
 * @property texts Text by language code, with snippets like `{trainer}` ([ChatterText]).
 * @property condition What the Pokémon and the moment must be like.
 * @property weight How likely it is next to the other lines that fit, 1 by default.
 * @property tones How the line sounds, like `scared`, `calm` or `playful`, so natures can go for it or avoid it
 * ([ChatterNature]).
 * @property group Topic of the line, like `weather` or `mobs`: lines of a topic compete with each other, and topics with
 * each other ([ChatterHistory]). Read from the line or its file's `group`, worked out from its conditions otherwise
 * ([topicOf]).
 * @property chance Chance of being said on any line roll, on its own and with no wait, like 0.02 for 2%. Lines with a
 * chance are left out of the usual picks; 0 for the usual lines.
 * @property voices Voices that can say it ([ChatterSpecies.voice]), read from the line or its file's `voice`; `pokemon` when
 * neither says.
 *
 * @author hadouz01
 * @since 1.8.0
 */
data class ChatterLine(
    val id: String,
    val texts: Map<String, String>,
    val condition: ChatterCondition,
    val weight: Int,
    val tones: Set<String>,
    val group: String,
    val chance: Double = 0.0,
    val voices: Set<String> = DEFAULT_VOICES
) {

    companion object {
        const val EVENT = "event"
        const val HEALTH = "health"
        const val MOBS = "mobs"
        const val WILD = "wild"
        const val TRAINERS = "trainers"
        const val TEAM = "team"
        const val RULES = "rules"
        const val WEATHER = "weather"
        const val TIME = "time"
        const val SURROUNDINGS = "surroundings"
        const val PLACES = "places"
        const val BATTLE = "battle"
        const val BODY = "body"
        const val SELF = "self"
        const val GAZE = "gaze"
        const val HOME = "home"
        const val ITEMS = "items"
        const val STATS = "stats"
        const val GEAR = "gear"
        const val SHINY = "shiny"
        private val WEATHER_FEELINGS = setOf("rain", "sun", "cold", "heat")
        private val DEFAULT_VOICES = setOf(ChatterSpecies.POKEMON_VOICE)

        /**
         * Reads a line from a lines file.
         *
         * @param file Name of the file, put in front of the line's id.
         * @param json The line as written.
         * @param fileGroup The file's `group`, for lines without their own.
         * @param fileVoices The file's `voice`, for lines without their own.
         * @return The line, or `null` when it has no text.
         */
        fun of(file: String, json: JsonObject, fileGroup: String?, fileVoices: Set<String> = emptySet()): ChatterLine? {
            val text = json.get("text") ?: return null
            val texts = when {
                text.isJsonPrimitive -> mapOf("en_us" to text.asString)
                text.isJsonObject -> text.asJsonObject.entrySet().associate { (language, value) -> language.lowercase() to value.asString }
                else -> return null
            }
            val id = json.get("id")?.asString ?: texts.values.first().hashCode().toString()
            val condition = ChatterCondition.of(json.get("when")?.takeIf { it.isJsonObject }?.asJsonObject)
            return ChatterLine(
                "$file/$id",
                texts,
                condition,
                json.get("weight")?.asInt ?: 1,
                json.get("tone")?.let(ChatterCondition::valuesOf).orEmpty(),
                json.get("group")?.asString?.lowercase() ?: fileGroup ?: topicOf(condition, texts.values),
                json.get("chance")?.asDouble?.coerceIn(0.0, 1.0) ?: 0.0,
                json.get("voice")?.let(ChatterCondition::valuesOf)?.takeIf { it.isNotEmpty() } ?: fileVoices.ifEmpty { DEFAULT_VOICES }
            )
        }

        /**
         * Topic of a line by what it asks and names, the first that fits: an event, the Pokémon's health, mobs, wild
         * Pokémon, other trainers' Pokémon, teammates, home, the item it holds, its IVs and EVs, the world's rules, the weather, the time, the blocks around, the
         * place, a remembered foe, its body, or else the Pokémon itself (`self`). Keys with `not_` don't count.
         *
         * @param condition Conditions of the line.
         * @param texts Its texts, for the snippets naming someone.
         */
        fun topicOf(condition: ChatterCondition, texts: Collection<String>): String {
            val keys = condition.values.keys.filterNot { it.startsWith("not_") || it.contains("_not_") }.toSet()
            fun named(snippet: String) = texts.any { it.contains("{$snippet") }
            fun has(vararg wanted: String) = wanted.any { it in keys }
            fun subject(subject: ChatterSubject) = keys.any { it.startsWith(subject.prefix) } || named(subject.snippet)
            val feelings = (condition.values["likes"].orEmpty() + condition.values["dislikes"].orEmpty())
            return when {
                has("event") -> EVENT
                has("health") -> HEALTH
                subject(ChatterSubject.MOB) || has("near") -> MOBS
                subject(ChatterSubject.WILD) -> WILD
                subject(ChatterSubject.OTHER) -> TRAINERS
                subject(ChatterSubject.MATE) -> TEAM
                has("home", "home_memory", "housemate", "home_village") -> HOME
                has("held", "held_group") -> ITEMS
                keys.any { it.startsWith("trainer_") && it != "trainer_gender" } -> GEAR
                has("shiny") && condition.values["shiny"]?.contains("true") == true -> SHINY
                has("iv", "iv_any", "iv_all", "ev", "ev_any", "ev_total") -> STATS
                has("rules", "gamemode", "difficulty", "ticks") -> RULES
                has("weather", "outside", "climate", "clouds") || feelings.any { it in WEATHER_FEELINGS } -> WEATHER
                has("time", "hour", "period", "moon") -> TIME
                has("block", "farm") -> SURROUNDINGS
                has("biome", "structure", "place", "sky", "dimension", "likes", "dislikes") -> PLACES
                has("foe") -> BATTLE
                has("body") -> BODY
                else -> SELF
            }
        }
    }
}

/**
 * Conditions of a line: every one of them must fit for the line to be said. Each key takes one value or a list, any of
 * which fits:
 *
 * - `age`: baby, child, teen, adult, elder.
 * - `type`: any of the Pokémon's types; `types_all`: all of them, like `["fire", "flying"]`.
 * - `temperament`: a group of its species ([ChatterSpecies.temperaments]), like `sleepy` or `grumpy`.
 * - `nature`: a nature group (affectionate, needy, gentle, energetic, trickster, grumpy, stoic, existential) or a nature.
 * - `species`: species names, like `chikorita`; `legendary`: true or false.
 * - `moves`: how it gets around: walk, swim, fly; `egg_group`: its egg groups, like `field`, `water_2` or `human_like`;
 *   `body`: body groups of its species ([ChatterSpecies.bodies]), like `canine`, `feline`, `serpent`, `frog`, `bovine`,
 *   `equine` or `cicada`; `species_group`: its species groups ([ChatterSpecies.groups]): `starter` (every stage of a
 *   starter's line), `pseudo_legendary`, `common_bird`, `common_rodent`, `common_bug`, `legendary`, `mythical`,
 *   `ultra_beast`, `paradox`, `fossil`, `baby`.
 * - `speed`: high, medium, low; `friendship`: high, mid, low; `size`: tall, medium, small.
 * - `stat_high` / `stat_low`: stats with a base of 100 or more / 50 or less (`hp`, `attack`, `defense`, `sp_attack`,
 *   `sp_defense`, `speed`); `level`: low (below 20), mid, high (50), top (80).
 * - `foe`: how the remembered foe compared ([ChatterTraits]), like `more_attack`, `bigger` or `lower_level`.
 * - `time`: dawn, day, dusk, night; `period`: midnight, late_night, predawn, sunrise, morning, noon, afternoon, evening,
 *   sunset, night; `hour`: 0 to 23; `moon`: full, waning, new, waxing.
 * - `weather`: clear, rain, thunder, snow, sheltered (no open sky above); `climate`: cold, mild, hot; `dimension`: overworld, nether, end.
 *   `outside`: the same out in the open, also under a roof (`none` outside the overworld).
 * - `clouds`: on or off, whether the trainer's game shows clouds; lines about a cloudless sky ask for `off`, lines about
 *   a cloud in the sky for `on`.
 * - `health`: how much HP is left: fainting (1% or less), exhausted (5%), very_low (10%), low (20%), weak (40%), half
 *   (50%), bruised (60%), scratched (below 100%), full.
 * - `biome`: the biome's name, like `desert` or `cherry_grove`, or its group: forest, ocean, deep_ocean, beach, river,
 *   jungle, mountain, hill, taiga, savanna, badlands, or Cobblemon's groups, like spooky, arid, freezing or volcanic;
 *   `place`: surface, underground, water; `sky`: open, covered.
 * - `likes` / `dislikes`: what of the place it likes or hates by its types, only while it's around: rain, sun, cold
 *   (cold climate, snow, or snow and ice blocks around), heat, spooky, underground, dark (night, or underground), water
 *   (standing in it), wet (a river, ocean, beach or swamp biome, or water blocks around), lava (lava or magma around), nether
 *   ([ChatterContext]); Ghost and Dark types like the dark, so `not_likes: dark` keeps them out of lines afraid of it. Only a
 *   Quirky Pokémon passes `not_likes` and `not_dislikes`.
 * - `block`: groups of blocks within 4 blocks ([ChatterBlocks]): water (within 3, not while standing in it), lava,
 *   fire, soul, campfire, crops, berries, apricorns, flowers, mushroom, beehive, snow, ice, magma, cactus, ore, gems,
 *   gold, copper, metal, amethyst, dripstone, obsidian, portal, sculk, redstone, lightning_rod, tnt, bed, chest, hay,
 *   cake, coral, healer, pc, pasture; and what players build: stairs, glass, window, aquarium, fence, door,
 *   potted_plant, farmland, furnace, crafting_table, bookshelf, enchanting_table, brewing_stand, cauldron, lantern, bell,
 *   composter, barrel, ladder, carpet, wool, sign, rail, candle, music, painting, item_frame, armor_stand.
 * - `near`: mobs in sight within 8 blocks or seen a moment ago ([ChatterSightings]) by id, like `creeper`, `villager`,
 *   `npc` or `iron_golem`, and `village` while inside one.
 * - `difficulty`: peaceful, easy, normal, hard; `ticks`: how fast the world's random ticks go, `normal` (up to 5),
 *   `fast` (above 5), `faster` (above 50), `fastest` (above 100), `too_fast` (above 250).
 * - `rules`: world rules that are on (keep_inventory, daylight_cycle, weather_cycle, fall_damage, drowning_damage,
 *   fire_damage, freeze_damage, water_sources, lava_sources, mob_griefing, fire_spread, insomnia, natural_regeneration,
 *   mob_spawning, patrols, traders), `not_rules` for one that's off; `gamemode`: the trainer's, survival, creative,
 *   adventure or spectator.
 * - `structure`: structures within 20 blocks around and 10 up and down ([ChatterStructures]), by id path, namespace or
 *   keyword group, like `village`, `tower`, `ruins`, `dungeon`, `ship` or `tavern`.
 * - `home`: inside or away from the trainer's home ([ChatterHome]); `housemate`: true when another trainer lives there
 *   too; `home_memory`: things the Pokémon remembers from home, like `bed`, `furnace` or `cat`.
 * - `home_village`: `inside` the trainer's village, `away` from it, or `none` when they have none ([ChatterVillage]: a
 *   village structure or a bell within 80 blocks around and 15 up and down of their respawn bed).
 * - `farm`: what's planted within 80 blocks around and 15 up and down ([ChatterFarms]): wheat, beetroot, carrot, potato,
 *   pumpkin, melon, sugar_cane, nether_wart, berries, `crops` for any, `farmland` for empty soil, `big` for a big field.
 * - `iv`, `iv_any`, `iv_all`, `ev`, `ev_any`, `ev_total`: how it was born and trained ([ChatterStats]).
 * - `trainer_hand`, `trainer_offhand`, `trainer_hand_material`, `trainer_armor`, `trainer_armor_full`, `trainer_armor_worn`,
 *   `trainer_armor_state`, `trainer_ball`, `trainer_accessory`: what the trainer holds and wears ([ChatterGear]).
 * - `shiny`: true for a shiny Pokémon; `attacks`: `physical`, `special` and `status` for the kinds of moves it knows.
 * - `fight`, `kill`, `threat` events: the trainer's fight with a mob ([ChatterCombat]), with `weapon`, `foe_kind`,
 *   `foe_group`, `foe_rank`, `threat`, `threat_kind` and `threat_group`.
 * - `held`, `held_group`: the item it holds; `used`, `used_group`: an item just used on it, with the `item_used` event
 *   ([ChatterItems]); `hit`, `foe_effect`, `foe_move`, `move_hit`: a foe's move that just hit it and how it worked
 *   against it, with the `hit` event ([ChatterBattle]).
 * - `foe_health`, `battle`, `my_hit`, `foe_hit`, `stage`, `foe_stage`, `turn`: how a battle stands right now
 *   ([ChatterBattleState]), on `sent_into_battle`, `hit` and `in_battle` lines.
 * - `gender`: male, female, genderless; `trainer_gender`: masculine, feminine, neutral.
 * - `event`: something that just happened or is remembered ([ChatterEvents]).
 * - `mate_` + `age`, `type`, `temperament`, `nature`, `species`, `legendary`, `moves`, `egg_group`, `body`, `size`,
 *   `gender`, `level`, `friendship` or `health`: another Pokémon of the trainer's party, the `{mate}` of the text
 *   ([ChatterSubject]), like `mate_type: water`. `mate_out` is true while it's out of its ball too.
 * - Things in sight are the ones in front of the Pokémon ([ChatterVision]) or seen in the last 5 seconds. `mate_gaze`,
 *   `wild_gaze`, `other_gaze` and `mob_gaze` are true for the one it's looking at right now.
 * - `wild_` + the same keys: a wild Pokémon in sight, the `{wild}` of the text, plus `wild_vs` (how it compares:
 *   `bigger`, `stronger`, `weaker`, `more_speed`, `higher_level`, `higher_stage`...) and `wild_line` (`same_species`,
 *   `same_line`, `my_evolution`, `my_pre_evolution`).
 * - `wild_owned` / `other_owned`: whether the trainer caught that species already; `{wild_mine}` / `{other_mine}` name
 *   the trainer's own one.
 * - `other_` + the same keys as `wild_`: a Pokémon of another trainer in sight, the `{other}` of the text, plus
 *   `other_owner` (`player` or `npc`).
 * - `mob_` + `kind` (its id, like `zombie`), `named` (true when it has a name, every NPC does), `hostile` (true for
 *   monsters), `target` (who it's after: `none`, `us` for the Pokémon, its trainer or a teammate, `npc` for an NPC or a
 *   Villager, `other`), `seen` (`now` or `recent`), `baby` (true for a young one) and `ours` (true when it stands in the
 *   trainer's village): a mob the Pokémon sees or saw a moment ago, the `{mob}` of the text. Villagers also have
 *   `mob_profession` (`farmer`, `librarian`, `armorer`... `none` for no job, `nitwit`, or a modded job's id) and
 *   `mob_job_level` (novice, apprentice, journeyman, expert, master); `{mob_job}` names the job.
 * - `not_` in front of any key, after `mate_`, `wild_`, `other_` or `mob_`, turns it around: `type: grass` with
 *   `not_type: ice` is a Grass type that isn't also Ice.
 *
 * Lines with a condition about the world around, a wild Pokémon, another trainer's Pokémon or a mob are world lines,
 * which Pokémon say more often ([ChatterConfig.worldChance]); so are lines naming one of them ([ChatterSpeaker]).
 *
 * @property values Wanted values by key, lowercase.
 *
 * @author hadouz01
 * @since 1.8.0
 */
class ChatterCondition(val values: Map<String, Set<String>>) {

    /**
     * Events the line is about, `null` for an everyday line.
     */
    val events: Set<String>? get() = values["event"]

    /**
     * Conditions about each subject, by key without its prefix; subjects the line asks nothing about are left out.
     */
    val subjects: Map<ChatterSubject, Map<String, Set<String>>> = ChatterSubject.entries.associateWith { subject ->
        values.filterKeys { it.startsWith(subject.prefix) }.mapKeys { it.key.removePrefix(subject.prefix) }
    }.filterValues { it.isNotEmpty() }

    private val own = values.filterKeys { key -> ChatterSubject.entries.none { key.startsWith(it.prefix) } }

    /**
     * Whether the line is about the world around the Pokémon: the place, the weather, the time, the world's rules, mobs
     * or other Pokémon in sight.
     */
    val isWorld: Boolean = subjects.keys.any { it.isWorld } || own.keys.any { it.removePrefix(NOT_PREFIX) in WORLD_KEYS }

    /**
     * Whether the line was written for a type of the speaking Pokémon (`type` or `types_all`), so the type's tones
     * don't weigh it ([ChatterNature.toneWeight]).
     */
    val asksType: Boolean = "type" in own || ALL_TYPES in own

    /**
     * Checks the conditions about the speaking Pokémon and the moment; the ones about subjects are checked by
     * [ChatterContext.candidates].
     *
     * @param context The Pokémon and the moment.
     */
    fun matches(context: ChatterContext): Boolean = own.all { (key, wanted) -> context.fits(key, wanted) }

    companion object {
        private const val NOT_PREFIX = "not_"
        private const val ALL_TYPES = "types_all"
        private val WORLD_KEYS = setOf(
            "biome", "place", "sky", "block", "near", "weather", "outside", "climate", "time", "period", "hour", "moon", "dimension", "likes", "dislikes",
            "difficulty", "ticks", "rules", "gamemode", "clouds", "structure", "home", "home_memory", "housemate", "home_village", "farm",
            "trainer_hand", "trainer_offhand", "trainer_hand_material", "trainer_armor", "trainer_armor_full", "trainer_armor_worn",
            "trainer_armor_state", "trainer_ball", "trainer_accessory"
        )

        /**
         * Checks one condition against what's known of a Pokémon and the moment.
         *
         * @param key Condition name, maybe with `not_`.
         * @param wanted Values that fit.
         * @param values Known values by condition name.
         * @return Whether it fits; unknown conditions never fit, even with `not_`, so a typo shows up as a line never said.
         */
        fun fits(key: String, wanted: Set<String>, values: Map<String, Set<String>>): Boolean {
            val negated = key.startsWith(NOT_PREFIX)
            val name = key.removePrefix(NOT_PREFIX)
            val known = values[if (name == ALL_TYPES) "type" else name] ?: return false
            val fit = if (name == ALL_TYPES) wanted.all { it in known } else known.any { it in wanted }
            return fit != negated
        }

        /**
         * Reads conditions as written in a line.
         *
         * @param json The `when` object, `null` for none.
         */
        fun of(json: JsonObject?): ChatterCondition {
            if (json == null) return ChatterCondition(emptyMap())
            return ChatterCondition(json.entrySet().associate { (key, value) -> key.lowercase() to valuesOf(value) })
        }

        /**
         * Reads one value or a list of them, lowercase.
         *
         * @param json The value as written.
         */
        fun valuesOf(json: JsonElement): Set<String> = when {
            json.isJsonArray -> json.asJsonArray.mapTo(HashSet()) { it.asString.lowercase() }
            else -> setOf(json.asString.lowercase())
        }
    }
}
