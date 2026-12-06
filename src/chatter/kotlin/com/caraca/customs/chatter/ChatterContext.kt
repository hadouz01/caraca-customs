package com.caraca.customs.chatter

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.api.pokedex.PokedexEntryProgress
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies
import com.cobblemon.mod.common.api.pokemon.stats.Stats
import com.cobblemon.mod.common.entity.npc.NPCEntity
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.pokemon.Gender
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.pokemon.Species
import com.cobblemon.mod.common.pokemon.requirements.LevelRequirement
import com.cobblemon.mod.common.util.party
import com.cobblemon.mod.common.util.pc
import net.minecraft.core.BlockPos
import net.minecraft.core.Holder
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.tags.BiomeTags
import net.minecraft.tags.FluidTags
import net.minecraft.tags.StructureTags
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.monster.Enemy
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.npc.AbstractVillager
import net.minecraft.world.entity.npc.Villager
import net.minecraft.world.entity.npc.VillagerDataHolder
import net.minecraft.world.entity.npc.VillagerProfession
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.level.GameRules
import net.minecraft.world.level.Level
import net.minecraft.world.level.biome.Biome
import net.minecraft.network.chat.Component
import net.minecraft.util.RandomSource
import net.minecraft.world.item.ItemStack
import java.util.EnumMap
import java.util.UUID

/**
 * A Pokémon at the moment it may talk: everything a line's conditions can ask ([ChatterCondition]), worked out once per
 * line pick.
 *
 * @property pokemon Pokémon talking.
 * @property player Its trainer.
 * @property memory What it remembers of its last battle.
 * @property usedItem Item just used on it, for `{used}` ([ChatterItems]).
 * @param entity The Pokémon out of its ball.
 * @param events Events going on ([ChatterEvents]).
 * @param extra More values for the moment, like how a foe's move hit it ([ChatterBattle]) or the item used on it.
 * @param extraNames Names for snippets of the moment, like `{target}` in a fight ([ChatterCombat]).
 *
 * @author hadouz01
 * @since 1.8.0
 */
class ChatterContext(
    val pokemon: Pokemon,
    val player: ServerPlayer,
    val memory: ChatterMemory?,
    entity: PokemonEntity,
    events: Set<String>,
    extra: Map<String, Set<String>> = emptyMap(),
    val usedItem: ItemStack? = null,
    extraNames: Map<String, Component> = emptyMap()
) {

    companion object {
        private const val HIGH_SPEED = 100
        private const val HIGH_SPEED_WITH_IVS = 85
        private const val GOOD_IVS = 26
        private const val MEDIUM_SPEED = 60
        private const val HIGH_BASE_STAT = 100
        private const val LOW_BASE_STAT = 50
        private const val MID_LEVEL = 20
        private const val HIGH_LEVEL = 50
        private const val TOP_LEVEL = 80
        private val STAT_NAMES = mapOf(
            Stats.HP to "hp",
            Stats.ATTACK to "attack",
            Stats.DEFENCE to "defense",
            Stats.SPECIAL_ATTACK to "sp_attack",
            Stats.SPECIAL_DEFENCE to "sp_defense",
            Stats.SPEED to "speed"
        )
        private const val HIGH_FRIENDSHIP = 200
        private const val NICKNAME_FRIENDSHIP = 120
        private const val LOW_FRIENDSHIP = 80
        private const val TALL = 2.0f
        private const val SMALL = 0.5f
        private const val COLD = 0.2f
        private const val HOT = 1.0f
        private const val DAY_TICKS = 24000L
        private const val NEAR_LEVELS = 2
        private val SPECIAL_LABELS = setOf("legendary", "mythical", "restricted")
        private const val UNDERGROUND_DEPTH = 8
        private const val WILD_RADIUS = 24.0
        private const val NEARBY_PLAYER_RADIUS = 16.0
        private const val STRENGTH_RATIO = 1.25
        private const val COBBLEMON = "cobblemon"
        private const val BIOME_TAG_PREFIX = "is_"
        private val SPOOKY_BIOMES = setOf("deep_dark", "soul_sand_valley")
        private val JOB_LEVELS = listOf("novice", "apprentice", "journeyman", "expert", "master")
        private const val JOB = "mob_job"
        private val WET_BIOMES = setOf("river", "ocean", "deep_ocean", "beach", "swamp", "mangrove_swamp")
        private const val QUIRKY = "quirky"
        private val FEELING_GATES = setOf("not_likes", "not_dislikes")
        private const val FAST_TICKS = 5
        private const val FASTER_TICKS = 50
        private const val FASTEST_TICKS = 100
        private const val TOO_FAST_TICKS = 250
        private val HEALTH_BANDS = listOf(
            0.01 to "fainting",
            0.05 to "exhausted",
            0.10 to "very_low",
            0.20 to "low",
            0.40 to "weak",
            0.50 to "half",
            0.60 to "bruised",
            0.9999 to "scratched"
        )

        /**
         * How hurt a Pokémon is, by the share of its HP left: `fainting` (1% or less), `exhausted` (5%), `very_low` (10%),
         * `low` (20%), `weak` (40%), `half` (50%), `bruised` (60%), `scratched` (below 100%) and `full`. Also read in
         * battle for the foe ([ChatterBattleState]).
         *
         * @param current HP left.
         * @param max Full HP.
         */
        fun healthBandOf(current: Int, max: Int): String {
            val share = current.toDouble() / max.coerceAtLeast(1)
            return HEALTH_BANDS.firstOrNull { (limit, _) -> share <= limit }?.second ?: "full"
        }

        private val RULES = listOf(
            GameRules.RULE_KEEPINVENTORY to "keep_inventory",
            GameRules.RULE_DAYLIGHT to "daylight_cycle",
            GameRules.RULE_WEATHER_CYCLE to "weather_cycle",
            GameRules.RULE_FALL_DAMAGE to "fall_damage",
            GameRules.RULE_DROWNING_DAMAGE to "drowning_damage",
            GameRules.RULE_FIRE_DAMAGE to "fire_damage",
            GameRules.RULE_FREEZE_DAMAGE to "freeze_damage",
            GameRules.RULE_WATER_SOURCE_CONVERSION to "water_sources",
            GameRules.RULE_LAVA_SOURCE_CONVERSION to "lava_sources",
            GameRules.RULE_MOBGRIEFING to "mob_griefing",
            GameRules.RULE_DOFIRETICK to "fire_spread",
            GameRules.RULE_DOINSOMNIA to "insomnia",
            GameRules.RULE_NATURAL_REGENERATION to "natural_regeneration",
            GameRules.RULE_DOMOBSPAWNING to "mob_spawning",
            GameRules.RULE_DO_PATROL_SPAWNING to "patrols",
            GameRules.RULE_DO_TRADER_SPAWNING to "traders"
        )
        private val BIOME_GROUPS = listOf(
            BiomeTags.IS_FOREST to "forest",
            BiomeTags.IS_OCEAN to "ocean",
            BiomeTags.IS_DEEP_OCEAN to "deep_ocean",
            BiomeTags.IS_BEACH to "beach",
            BiomeTags.IS_RIVER to "river",
            BiomeTags.IS_JUNGLE to "jungle",
            BiomeTags.IS_MOUNTAIN to "mountain",
            BiomeTags.IS_HILL to "hill",
            BiomeTags.IS_TAIGA to "taiga",
            BiomeTags.IS_SAVANNA to "savanna",
            BiomeTags.IS_BADLANDS to "badlands"
        )
    }

    /**
     * How the Pokémon's species talks.
     */
    val species: ChatterSpecies = ChatterLibrary.speciesOf(pokemon.species)

    /**
     * Whether the Pokémon is close enough to its trainer (friendship 120 or more) to call them by their nickname.
     */
    val isClose: Boolean = pokemon.friendship >= NICKNAME_FRIENDSHIP

    /**
     * Species the Pokémon evolves into by level soon, for `near_evolution` lines.
     */
    val nextEvolution: Species? = nextLevelEvolution()

    private val now = player.server.overworld().gameTime

    /**
     * Mobs the Pokémon sees or saw lately ([ChatterSightings]), with whether each one counts as in sight: in front of
     * it right now or seen in the last 5 seconds. The others are memories of the last few minutes.
     */
    private val mobs: List<Pair<Mob, Boolean>> = run {
        val recent = ChatterSightings.recent(entity, now)
        val visible = (ChatterSightings.inSight(entity) + recent.filter { ChatterSightings.glanced(entity, it, now) }).distinct()
        visible.map { it to true } + recent.filter { it !in visible }.map { it to false }
    }

    /**
     * Entity the Pokémon is looking at right now ([ChatterVision.gazeOf]).
     */
    private val gaze: UUID? = ChatterVision.gazeOf(entity)?.uuid

    /**
     * Other trainers who live in this trainer's home ([ChatterHome]).
     */
    private val housemates: List<ServerPlayer> = ChatterHome.housematesOf(player, entity.level() as ServerLevel)

    /**
     * Whether another trainer lives in this trainer's home.
     */
    val hasHousemate: Boolean get() = housemates.isNotEmpty()

    /**
     * Another trainer near the Pokémon, for `{player}`: one of the players within 16 blocks of it, its own trainer left out.
     */
    val nearbyPlayer: ServerPlayer? = (entity.level() as ServerLevel).players()
        .filter { it !== player && !it.isSpectator && it.distanceToSqr(entity) <= NEARBY_PLAYER_RADIUS * NEARBY_PLAYER_RADIUS }
        .let { if (it.isEmpty()) null else it[entity.random.nextInt(it.size)] }

    /**
     * Names the line's snippets can use besides the usual ones, like `{target}`, `{threat}` or `{trainer_item}`.
     */
    val names: Map<String, Component> = ChatterGear.namesOf(player) + extraNames

    /**
     * Language code of the trainer's client.
     */
    val language: String = player.clientInformation().language()

    /**
     * Trainer living in the same home the line being said talks about, as `{housemate}`, picked by [ChatterSpeaker].
     */
    var housemate: ServerPlayer? = null

    /**
     * Groups of blocks the Pokémon sees ([ChatterBlocks]), for [ChatterHome.remember].
     */
    val blocksSeen: Set<String> = run {
        val around = ChatterVision.seesAround(entity)
        ChatterSightings.blocks(entity, ChatterBlocks.near(entity.level(), entity.blockPosition()) { ChatterVision.inFront(entity, it, around) }, now)
    }

    /**
     * Stat the line being said names with `{iv_stat}` or `{ev_stat}`, picked by [ChatterSpeaker] ([ChatterStats]).
     */
    var ivStat: String? = null

    /**
     * Stat named by `{ev_stat}`.
     */
    var evStat: String? = null

    /**
     * Whether the Pokémon is inside its trainer's home ([ChatterHome]).
     */
    val atHome: Boolean =
        ChatterHome.bedOf(player, entity.level() as ServerLevel)?.let { ChatterHome.isInside(it, entity.blockPosition()) } == true

    /**
     * Center of the trainer's village, when there's one around their bed ([ChatterVillage]).
     */
    private val village: BlockPos? = ChatterVillage.of(player, entity.level() as ServerLevel, now)

    private val values: Map<String, Set<String>> = run {
        val level = entity.level() as ServerLevel
        val pos = entity.blockPosition()
        val holder = level.getBiome(pos)
        val biome = holder.value()
        val allEvents = if (nextEvolution != null) events + ChatterEvents.NEAR_EVOLUTION else events
        val world = mapOf(
            "biome" to biomesOf(holder),
            "place" to setOf(placeOf(level, pos)),
            "sky" to setOf(if (level.canSeeSky(pos.above())) "open" else "covered"),
            "block" to blocksSeen,
            "structure" to ChatterStructures.near(level, pos),
            "home" to setOf(if (atHome) "inside" else "away"),
            "home_memory" to ChatterHome.memoriesOf(pokemon),
            "housemate" to setOf(housemates.isNotEmpty().toString()),
            "home_village" to setOf(
                when {
                    village == null -> "none"
                    ChatterVillage.isInside(village, pos) -> "inside"
                    else -> "away"
                }
            ),
            "farm" to ChatterFarms.near(player, level, pos, now),
            "near" to nearOf(level, pos),
            "difficulty" to setOf(level.difficulty.key),
            "ticks" to setOf(ticksOf(level)),
            "speed" to setOf(speedOf()),
            "stat_high" to statsWhere { it >= HIGH_BASE_STAT },
            "stat_low" to statsWhere { it <= LOW_BASE_STAT },
            "foe" to memory?.traits.orEmpty(),
            "time" to setOf(timeOf(level)),
            "hour" to setOf(hourOf(level).toString()),
            "period" to setOf(periodOf(hourOf(level))),
            "moon" to setOf(moonOf(level)),
            "rules" to rulesOf(level),
            "gamemode" to setOf(player.gameMode.gameModeForPlayer.name.lowercase()),
            "weather" to setOf(weatherOf(level, biome, pos)),
            "outside" to setOf(outsideOf(level, biome, pos)),
            "climate" to setOf(climateOf(biome)),
            "dimension" to setOf(dimensionOf(level)),
            "trainer_gender" to setOf(ChatterProfiles.genderOf(player)),
            "clouds" to setOf(if (ChatterProfiles.cloudsOf(player)) "on" else "off"),
            "event" to allEvents
        )
        val own = valuesOf(pokemon) + ChatterStats.valuesOf(pokemon) + ChatterItems.heldValuesOf(pokemon) + mapOf(
            "shiny" to setOf(pokemon.shiny.toString()),
            "attacks" to pokemon.moveSet.getMoves().mapTo(HashSet()) { it.damageCategory.name.lowercase() }
        )
        val (likes, dislikes) = feelingsOf(own, world, level.isRainingAt(pos.above()))
        own + world + ChatterGear.valuesOf(player) + extra + mapOf("likes" to likes, "dislikes" to dislikes)
    }

    /**
     * Everyone a line can talk about, by subject: the other Pokémon of the party, wild Pokémon and other trainers'
     * Pokémon in sight (with how they compare to the one talking), and the mobs it sees or saw a moment ago.
     */
    private val seen: Map<ChatterSubject, List<ChatterSeen>> = run {
        val inFront = ChatterSightings.pokemonInSight(entity)
        val inSight = entity.level().getEntitiesOfClass(PokemonEntity::class.java, entity.boundingBox.inflate(WILD_RADIUS)) { other ->
            other !== entity && other.isAlive && !other.isBattling && (other in inFront || ChatterSightings.glanced(entity, other, now))
        }
        val others = inSight.filter { !it.pokemon.isWild() && it.pokemon.getOwnerUUID() != player.uuid }
        fun gazeValue(id: UUID) = "gaze" to setOf((id == gaze).toString())
        mapOf(
            ChatterSubject.MATE to player.party().filter { it.uuid != pokemon.uuid }.map { mate ->
                val values = valuesOf(mate) + ("out" to setOf((mate.entity != null).toString())) + gazeValue(mate.entity?.uuid ?: mate.uuid)
                ChatterSeen(mate.getDisplayName(), mate.gender, null, null, values, mate.entity?.uuid ?: mate.uuid)
            },
            ChatterSubject.WILD to inSight.filter { it.pokemon.isWild() }.map { wild ->
                val mine = mineOf(wild.pokemon.species)
                val values = valuesOf(wild.pokemon) + comparedTo(wild.pokemon) + gazeValue(wild.uuid) +
                    ("owned" to setOf(ownsSpecies(wild.pokemon.species).toString()))
                ChatterSeen(wild.pokemon.species.translatedName.copy(), wild.pokemon.gender, null, null, values, wild.uuid, mine?.getDisplayName())
            },
            ChatterSubject.OTHER to others.map { other ->
                val owner = other.pokemon.getOwnerEntity()
                val values = valuesOf(other.pokemon) + comparedTo(other.pokemon) + gazeValue(other.uuid) +
                    mapOf(
                        "owner" to setOf(if (owner is NPCEntity) "npc" else "player"),
                        "owned" to setOf(ownsSpecies(other.pokemon.species).toString())
                    )
                val mine = mineOf(other.pokemon.species)?.getDisplayName()
                ChatterSeen(other.pokemon.getDisplayName(), other.pokemon.gender, owner?.name, null, values, other.uuid, mine)
            },
            ChatterSubject.MOB to mobs.map { (mob, visible) ->
                val target = mob.target
                val values = mapOf(
                    "kind" to setOf(kindOf(mob)),
                    "named" to setOf(mob.hasCustomName().toString()),
                    "hostile" to setOf((mob is Enemy).toString()),
                    "target" to setOf(targetOf(target)),
                    "seen" to setOf(if (visible) "now" else "recent"),
                    "baby" to setOf(mob.isBaby.toString()),
                    "ours" to setOf((village != null && ChatterVillage.isInside(village, mob.blockPosition())).toString())
                ) + gazeValue(mob.uuid) + jobOf(mob)
                val names = (mob as? Villager)?.let { mapOf(JOB to jobName(it.villagerData.profession)) }.orEmpty()
                ChatterSeen(mob.name, null, null, target?.name, values, mob.uuid, names = names)
            }
        )
    }

    /**
     * Whether the trainer has caught a species, by their Pokédex.
     */
    private fun ownsSpecies(species: Species): Boolean = runCatching {
        Cobblemon.playerDataManager.getPokedexData(player).getHighestKnowledgeForSpecies(species.resourceIdentifier) == PokedexEntryProgress.OWNED
    }.getOrDefault(false)

    /**
     * One of the trainer's own Pokémon of a species, from the party first, then the PC, for `{wild_mine}`.
     */
    private fun mineOf(species: Species): Pokemon? =
        player.party().firstOrNull { it.species == species && it.uuid != pokemon.uuid }
            ?: runCatching { player.pc().firstOrNull { it.species == species } }.getOrNull()

    /**
     * The subject and the one the Pokémon is looking at right now, when it's someone a line can talk about.
     */
    val gazed: Pair<ChatterSubject, ChatterSeen>? = gaze?.let { id ->
        seen.entries.firstNotNullOfOrNull { (subject, list) -> list.firstOrNull { it.id == id }?.let { subject to it } }
    }

    /**
     * Picks the trainer living in the same home that `{housemate}` names.
     *
     * @param random Random source of the world.
     */
    fun pickHousemate(random: RandomSource) {
        housemate = housemates.takeIf { it.isNotEmpty() }?.let { it[random.nextInt(it.size)] }
    }

    /**
     * Who the line being said talks about, by subject, picked by [ChatterSpeaker] among [candidates].
     */
    val chosen: MutableMap<ChatterSubject, ChatterSeen> = EnumMap(ChatterSubject::class.java)

    /**
     * Teammates, Pokémon or mobs of a subject that fit a line's conditions about it; any of them fits a line without
     * them.
     *
     * @param subject Who the line talks about.
     * @param condition Conditions of the line.
     */
    fun candidates(subject: ChatterSubject, condition: ChatterCondition): List<ChatterSeen> {
        val wanted = condition.subjects[subject].orEmpty()
        return seen[subject].orEmpty().filter { candidate -> wanted.all { (key, values) -> ChatterCondition.fits(key, values, candidate.values) } }
    }

    /**
     * What a kind of moment looks like right now, to tell when it changes ([ChatterTriggers]): the values of its keys,
     * or the ids of who's around for the ones about others (mobs in sight right now, teammates out of their ball).
     *
     * @param trigger Kind of moment.
     */
    fun signatureOf(trigger: ChatterTrigger): Set<String> {
        if (trigger == ChatterTrigger.GAZE) return setOfNotNull(gazed?.second?.id?.toString())
        val subject = trigger.subject ?: return trigger.keys.flatMapTo(HashSet()) { key -> values[key].orEmpty().map { "$key:$it" } }
        val present = when (subject) {
            ChatterSubject.MATE -> "out" to "true"
            ChatterSubject.MOB -> "seen" to "now"
            else -> null
        }
        return seen[subject].orEmpty()
            .filter { present == null || present.second in it.values[present.first].orEmpty() }
            .mapTo(HashSet()) { it.id.toString() }
    }

    /**
     * Events going on, `near_evolution` included.
     */
    val events: Set<String> get() = values.getValue("event")

    /**
     * Block groups and mob kinds the Pokémon sees, what it can remember from home ([ChatterHome.remember]).
     */
    val homeThings: Set<String> get() = blocksSeen + values["near"].orEmpty()

    /**
     * Checks one condition of a line.
     *
     * @param key Condition name.
     * @param wanted Values that fit.
     * @return Whether the Pokémon fits; unknown conditions never fit, so a typo shows up as a line never said. A Quirky
     * Pokémon passes `not_likes` and `not_dislikes`, the only nature that can go against what its type feels.
     */
    fun fits(key: String, wanted: Set<String>): Boolean =
        (key in FEELING_GATES && pokemon.nature.name.path == QUIRKY) || ChatterCondition.fits(key, wanted, values)

    /**
     * Whether the Pokémon has no gender, so lines needing one are skipped.
     */
    val genderless: Boolean get() = pokemon.gender == Gender.GENDERLESS

    /**
     * What conditions can ask about a Pokémon itself, the same for the one talking, its teammates and the Pokémon in
     * sight.
     */
    private fun valuesOf(target: Pokemon): Map<String, Set<String>> {
        val nature = target.nature.name.path
        val chatter = ChatterLibrary.speciesOf(target.species)
        return mapOf(
            "age" to setOf(chatter.age),
            "type" to target.types.mapTo(HashSet()) { it.showdownId.lowercase() },
            "temperament" to chatter.temperaments,
            "nature" to setOf(nature, ChatterLibrary.natureGroupOf(nature)),
            "species" to setOf(target.species.resourceIdentifier.path),
            "legendary" to setOf(target.species.labels.any { it in SPECIAL_LABELS }.toString()),
            "moves" to movesOf(target),
            "egg_group" to target.form.eggGroups.mapTo(HashSet()) { it.name.lowercase() },
            "body" to chatter.bodies,
            "species_group" to chatter.groups,
            "friendship" to setOf(friendshipOf(target)),
            "health" to setOf(healthOf(target)),
            "level" to setOf(levelOf(target)),
            "size" to setOf(sizeOf(target)),
            "gender" to setOf(target.gender.name.lowercase())
        )
    }

    /**
     * What `wild_` and `other_` conditions ask about how a Pokémon in sight compares to the one talking: `vs`
     * ([compareTo]) and `line` ([relationTo]).
     */
    private fun comparedTo(other: Pokemon): Map<String, Set<String>> = mapOf("vs" to compareTo(other), "line" to relationTo(other))

    /**
     * How a Pokémon in sight compares to the one talking, in [ChatterTraits]' words (`more_speed` is a faster one), plus
     * `stronger` / `weaker` by all its stats together and `higher_stage` / `lower_stage` in their evolution lines.
     */
    private fun compareTo(other: Pokemon): Set<String> {
        val traits = ChatterTraits.compare(pokemon, other).toMutableSet()
        val mine = Stats.PERMANENT.sumOf { pokemon.getStat(it) }.coerceAtLeast(1).toDouble()
        val theirs = Stats.PERMANENT.sumOf { other.getStat(it) }.coerceAtLeast(1).toDouble()
        if (theirs >= mine * STRENGTH_RATIO) traits += "stronger"
        if (mine >= theirs * STRENGTH_RATIO) traits += "weaker"
        val myStage = ancestorsOf(pokemon.species).size
        val theirStage = ancestorsOf(other.species).size
        if (theirStage > myStage) traits += "higher_stage"
        if (theirStage < myStage) traits += "lower_stage"
        return traits
    }

    /**
     * Whether a wild Pokémon is family: `same_species`, `same_line` (any species of the same evolution line, its own
     * included), `my_evolution` (what the one talking evolves into, sooner or later) or `my_pre_evolution`.
     */
    private fun relationTo(other: Pokemon): Set<String> {
        val mine = ancestorsOf(pokemon.species)
        val theirs = ancestorsOf(other.species)
        val relation = HashSet<String>()
        if (other.species == pokemon.species) relation += "same_species"
        if ((mine.lastOrNull() ?: pokemon.species) == (theirs.lastOrNull() ?: other.species)) relation += "same_line"
        if (pokemon.species in theirs) relation += "my_evolution"
        if (other.species in mine) relation += "my_pre_evolution"
        return relation
    }

    /**
     * Species a species evolves from, closest first, babies included.
     */
    private fun ancestorsOf(species: Species): List<Species> {
        val ancestors = mutableListOf<Species>()
        var current = species.preEvolution?.species
        while (current != null && ancestors.size < 5 && current != species) {
            ancestors += current
            current = current.preEvolution?.species
        }
        return ancestors
    }

    /**
     * What the Pokémon likes and dislikes of where it is right now, by its types (and age, for spooky places). Only
     * what's around counts, so `dislikes: rain` means rain is falling on it. A Pokémon never dislikes what it likes.
     */
    private fun feelingsOf(own: Map<String, Set<String>>, world: Map<String, Set<String>>, rainOn: Boolean): Pair<Set<String>, Set<String>> {
        val types = own.getValue("type")
        fun has(vararg wanted: String) = wanted.any { it in types }
        val likes = HashSet<String>()
        val dislikes = HashSet<String>()
        fun feel(aspect: String, love: Boolean, hate: Boolean) {
            if (love) likes += aspect else if (hate) dislikes += aspect
        }
        val weather = world.getValue("weather")
        val biomes = world.getValue("biome")
        val sunny = "clear" in weather && "day" in world.getValue("time") && "open" in world.getValue("sky") && "overworld" in world.getValue("dimension")
        if (rainOn) {
            val stormLover = has("electric") && "thunder" in weather
            feel("rain", !has("fire") && (has("water", "grass") || stormLover), has("fire") || has("rock", "ground"))
        }
        if (sunny) feel("sun", has("fire", "grass"), has("ghost", "dark"))
        val blocks = world.getValue("block")
        val cold = "cold" in world.getValue("climate") || "snow" in weather || "snow" in blocks || "ice" in blocks
        if (cold) feel("cold", has("ice"), has("grass", "ground", "flying", "dragon", "fire", "bug"))
        if ("hot" in world.getValue("climate")) feel("heat", has("fire") || (has("rock", "ground") && !has("ice", "water")), has("ice", "water"))
        if ("spooky" in biomes || biomes.any { it in SPOOKY_BIOMES }) {
            val young = own.getValue("age").any { it == "baby" || it == "child" }
            feel("spooky", has("ghost", "dark"), young || has("fairy"))
        }
        if ("underground" in world.getValue("place")) feel("underground", has("rock", "ground", "steel"), has("flying", "grass"))
        if ("night" in world.getValue("time") || "underground" in world.getValue("place")) feel("dark", has("ghost", "dark"), false)
        if ("water" in world.getValue("place")) feel("water", has("water"), has("fire", "rock", "ground"))
        if (biomes.any { it in WET_BIOMES } || "water" in blocks) {
            feel("wet", has("water") || (has("grass") && !has("fire")), has("fire") || has("rock", "ground"))
        }
        if ("lava" in blocks || "magma" in blocks) feel("lava", has("fire"), has("water", "ice", "grass", "bug"))
        if ("nether" in world.getValue("dimension")) feel("nether", has("fire"), has("water", "grass", "ice", "bug"))
        return likes to dislikes
    }

    private fun speedOf(): String {
        val base = pokemon.species.baseStats[Stats.SPEED] ?: 0
        val ivs = pokemon.ivs[Stats.SPEED] ?: 0
        return when {
            base >= HIGH_SPEED || (base >= HIGH_SPEED_WITH_IVS && ivs >= GOOD_IVS) -> "high"
            base >= MEDIUM_SPEED -> "medium"
            else -> "low"
        }
    }

    /**
     * Names of the stats whose base value passes a test, like `attack` for a Machamp.
     */
    private fun statsWhere(test: (Int) -> Boolean): Set<String> =
        STAT_NAMES.filter { (stat, _) -> test(pokemon.species.baseStats[stat] ?: 0) }.values.toSet()

    private fun levelOf(target: Pokemon): String = when {
        target.level >= TOP_LEVEL -> "top"
        target.level >= HIGH_LEVEL -> "high"
        target.level >= MID_LEVEL -> "mid"
        else -> "low"
    }

    private fun friendshipOf(target: Pokemon): String = when {
        target.friendship >= HIGH_FRIENDSHIP -> "high"
        target.friendship <= LOW_FRIENDSHIP -> "low"
        else -> "mid"
    }

    /**
     * Height in meters, its species' times its own size.
     */
    private fun sizeOf(target: Pokemon): String {
        val meters = target.form.height / 10.0f * target.scaleModifier
        return when {
            meters >= TALL -> "tall"
            meters <= SMALL -> "small"
            else -> "medium"
        }
    }

    /**
     * Time of day by the clock players see: 5 to 7 dawn, 7 to 18 day, 18 to 22 dusk, 22 to 5 night.
     */
    private fun timeOf(level: Level): String {
        return when (hourOf(level)) {
            in 5 until 7 -> "dawn"
            in 7 until 18 -> "day"
            in 18 until 22 -> "dusk"
            else -> "night"
        }
    }

    /**
     * Hour of the day by the clock players see, 0 to 23; the day starts at 6 in the morning.
     */
    private fun hourOf(level: Level): Int = (((level.dayTime % DAY_TICKS) / 1000 + 6) % 24).toInt()

    /**
     * Part of the day an hour falls in, finer than [timeOf]: midnight (0), late_night (1 to 3), predawn (4), sunrise (5
     * and 6), morning (7 to 10), noon (11 to 13), afternoon (14 to 16), evening (17), sunset (18 and 19), night (20 to
     * 23).
     */
    private fun periodOf(hour: Int): String = when (hour) {
        0 -> "midnight"
        in 1..3 -> "late_night"
        4 -> "predawn"
        in 5..6 -> "sunrise"
        in 7..10 -> "morning"
        in 11..13 -> "noon"
        in 14..16 -> "afternoon"
        17 -> "evening"
        in 18..19 -> "sunset"
        else -> "night"
    }

    /**
     * Moon tonight: full, waning, new or waxing.
     */
    private fun moonOf(level: Level): String = when (level.moonPhase) {
        0 -> "full"
        in 1..3 -> "waning"
        4 -> "new"
        else -> "waxing"
    }

    private fun healthOf(target: Pokemon): String = healthBandOf(target.currentHealth, target.maxHealth)

    /**
     * World rules that are on, by their names in [RULES], like `keep_inventory` or `fall_damage`; lines ask for one that
     * is off with `not_rules`.
     */
    private fun rulesOf(level: ServerLevel): Set<String> =
        RULES.filter { (rule, _) -> level.gameRules.getBoolean(rule) }.mapTo(HashSet()) { it.second }

    /**
     * What falls from the sky at the Pokémon's spot. Under a roof, in a cave or in a house it's `sheltered`, so no line
     * about rain, snow or sun is said there.
     */
    private fun weatherOf(level: Level, biome: Biome, pos: BlockPos): String =
        if (level.canSeeSky(pos.above())) outsideOf(level, biome, pos) else "sheltered"

    /**
     * The weather out in the open at the Pokémon's spot, covered or not, so a Pokémon under a roof can talk about what it
     * is missing. Only the overworld has any.
     */
    private fun outsideOf(level: Level, biome: Biome, pos: BlockPos): String = when {
        dimensionOf(level) != "overworld" -> "none"
        !level.isRaining -> "clear"
        biome.getPrecipitationAt(pos) == Biome.Precipitation.SNOW -> "snow"
        level.isThundering -> "thunder"
        biome.getPrecipitationAt(pos) == Biome.Precipitation.NONE -> "clear"
        else -> "rain"
    }

    private fun climateOf(biome: Biome): String = when {
        biome.baseTemperature < COLD -> "cold"
        biome.baseTemperature > HOT -> "hot"
        else -> "mild"
    }

    /**
     * The biome's own name, like `desert` or `cherry_grove`, plus its groups by vanilla tags, like `forest` or `ocean`,
     * and by Cobblemon's `is_` tags without the prefix, like `spooky`, `arid` or `freezing`.
     */
    private fun biomesOf(biome: Holder<Biome>): Set<String> {
        val names = BIOME_GROUPS.filter { (tag, _) -> biome.`is`(tag) }.mapTo(HashSet()) { it.second }
        biome.tags().forEach { tag ->
            val id = tag.location()
            if (tag.registry() == Registries.BIOME && id.namespace == COBBLEMON && id.path.startsWith(BIOME_TAG_PREFIX) && '/' !in id.path) {
                names += id.path.removePrefix(BIOME_TAG_PREFIX)
            }
        }
        biome.unwrapKey().ifPresent { names += it.location().path }
        return names
    }

    /**
     * Underground when the sky can't be seen from a few blocks under sea level, in water when standing in it, on the
     * surface otherwise.
     */
    private fun placeOf(level: Level, pos: BlockPos): String = when {
        level.getFluidState(pos).`is`(FluidTags.WATER) -> "water"
        !level.canSeeSky(pos) && pos.y < level.seaLevel - UNDERGROUND_DEPTH -> "underground"
        else -> "surface"
    }

    /**
     * Mobs the Pokémon sees or saw a moment ago by their id, like `creeper` or `villager`, plus `village` inside one.
     */
    private fun nearOf(level: ServerLevel, pos: BlockPos): Set<String> {
        val near = mobs.mapTo(HashSet()) { (mob, _) -> kindOf(mob) }
        if (level.structureManager().getStructureWithPieceAt(pos, StructureTags.VILLAGE).isValid) near += "village"
        return near
    }

    /**
     * How a Pokémon gets around, from its species' behaviour: `walk` unless it keeps off land, `swim` when it breathes
     * underwater or keeps off land, `fly`. A Basculin only swims, so lines about running or stepping skip it.
     */
    private fun movesOf(target: Pokemon): Set<String> {
        val moving = target.form.behaviour.moving
        val moves = HashSet<String>()
        if (moving.walk.canWalk && !moving.walk.avoidsLand) moves += "walk"
        if (moving.swim.canBreatheUnderwater || moving.walk.avoidsLand) moves += "swim"
        if (moving.fly.canFly) moves += "fly"
        return moves
    }

    /**
     * A villager's job, for `mob_profession` (`farmer`, `librarian`, `none`, `nitwit`, or a modded job's id path) and
     * `mob_job_level` (novice, apprentice, journeyman, expert, master). Zombie Villagers keep the job they had. Nothing
     * for other mobs.
     */
    private fun jobOf(mob: Mob): Map<String, Set<String>> {
        val data = (mob as? VillagerDataHolder)?.villagerData ?: return emptyMap()
        val profession = BuiltInRegistries.VILLAGER_PROFESSION.getKey(data.profession).path
        return mapOf("profession" to setOf(profession), "job_level" to setOf(JOB_LEVELS.getOrElse(data.level - 1) { JOB_LEVELS.last() }))
    }

    /**
     * Name of a villager job in the player's language, like "Farmer", the same name an unnamed villager shows.
     */
    private fun jobName(profession: VillagerProfession): Component {
        val id = BuiltInRegistries.VILLAGER_PROFESSION.getKey(profession)
        val modded = if (id.namespace == ResourceLocation.DEFAULT_NAMESPACE) "" else "${id.namespace}."
        return Component.translatable("${EntityType.VILLAGER.descriptionId}.$modded${id.path}")
    }

    /**
     * Id of a mob's type without the namespace, like `zombie`, or `npc` for Cobblemon's NPCs.
     */
    private fun kindOf(mob: Mob): String = BuiltInRegistries.ENTITY_TYPE.getKey(mob.type).path

    /**
     * Who a mob is after: `us` for the Pokémon, its trainer or a teammate, `npc` for an NPC or a Villager, `other` for
     * anyone else, `none` when it isn't after anyone.
     */
    private fun targetOf(target: Entity?): String = when {
        target == null -> "none"
        target == player || target.uuid == pokemon.entity?.uuid -> "us"
        target is PokemonEntity && target.pokemon.getOwnerUUID() == player.uuid -> "us"
        target is NPCEntity || target is AbstractVillager -> "npc"
        else -> "other"
    }

    /**
     * How fast the world's random ticks go (`randomTickSpeed`, 3 by default), which is how fast crops, saplings and
     * berries grow, grass spreads and leaves fall: `normal` up to [FAST_TICKS], then `fast`, `faster`, `fastest` and
     * `too_fast`.
     */
    private fun ticksOf(level: ServerLevel): String {
        val speed = level.gameRules.getInt(GameRules.RULE_RANDOMTICKING)
        return when {
            speed > TOO_FAST_TICKS -> "too_fast"
            speed > FASTEST_TICKS -> "fastest"
            speed > FASTER_TICKS -> "faster"
            speed > FAST_TICKS -> "fast"
            else -> "normal"
        }
    }

    private fun dimensionOf(level: Level): String = when (level.dimension()) {
        Level.NETHER -> "nether"
        Level.END -> "end"
        else -> "overworld"
    }

    /**
     * Species of a level evolution the Pokémon is at most [NEAR_LEVELS] levels from.
     */
    private fun nextLevelEvolution(): Species? {
        return pokemon.evolutions.firstNotNullOfOrNull { evolution ->
            val level = evolution.requirements.filterIsInstance<LevelRequirement>().firstOrNull()?.minLevel ?: return@firstNotNullOfOrNull null
            if (pokemon.level !in (level - NEAR_LEVELS) until level) return@firstNotNullOfOrNull null
            evolution.result.species?.let { PokemonSpecies.getByName(it.substringAfter(':')) }
        }
    }
}
