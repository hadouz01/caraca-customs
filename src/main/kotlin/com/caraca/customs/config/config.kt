package com.caraca.customs.config

import com.caraca.customs.balls.BallMaterials
import com.caraca.customs.balls.CustomBallRegistry
import com.caraca.customs.balls.modules.BallTier
import com.caraca.customs.constants.CaracatronMemory
import com.caraca.customs.constants.ExpDivisionMethod
import com.caraca.customs.constants.ExpShareMethod
import com.caraca.customs.constants.TramplingProtection
import com.caraca.customs.progression.SpawnGroup
import com.caraca.customs.progression.SpawnTierTable
import com.cobblemon.mod.common.api.berry.Berries
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.resources.ResourceLocation
import java.io.File
import java.io.FileReader
import java.io.FileWriter
import kotlin.math.roundToInt

/**
 * Level cap each tier has by default, one value for each of the ten tiers (the last four repeat the sixth).
 */
val DEFAULT_TIER_LEVEL_CAPS: List<Int> = listOf(15, 30, 45, 60, 75, 100, 100, 100, 100, 100)

/**
 * Settings of a berry.
 *
 * @property minYield Lowest base yield on harvest.
 * @property maxYield Highest base yield on harvest.
 * @property minGrowthTime Shortest time of a growth stage, in minutes, with two decimals (0.05 is 3 seconds).
 * @property maxGrowthTime Longest time of a growth stage, in minutes, with two decimals.
 * @property fortuneBonus Berries each successful Hoe Fortune roll adds, from 1 to 6.
 *
 * @author hadouz01
 * @since 1.0.0
 */
data class BerryConfigEntry(
    var minYield: Int = 0,
    var maxYield: Int = 0,
    var minGrowthTime: Float = 0.0f,
    var maxGrowthTime: Float = 0.0f,
    var fortuneBonus: Int = 0
)

/**
 * Catch rates of a custom Poké Ball.
 *
 * @property defaultCaptureRate Catch rate multiplier in normal conditions.
 * @property boostedCaptureRate Catch rate multiplier when the ball's type or status condition is met.
 *
 * @author hadouz01
 * @since 1.0.0
 */
data class PokeBallConfigEntry(
    var defaultCaptureRate: Float = 0.0f,
    var boostedCaptureRate: Float = 0.0f
)

/**
 * Spawn rules of a spawn group in the tier spawn cap. Rates multiply the species' original spawn rate (`1.0` keeps it).
 *
 * @property startTier Tier where the group starts spawning at [maxSpawnRateMultiplier].
 * @property maxSpawnRateMultiplier Spawn rate multiplier reached at [startTier], from 0.01 to 100.
 * @property reducedRateInterval How many tiers before [startTier] the group already spawns, from 0 to 3. The tier right
 * before gets [earlyTierSpawnRate] of [maxSpawnRateMultiplier], and each earlier one gets half of the next.
 * @property earlyTierSpawnRate Fraction of [maxSpawnRateMultiplier] for the tier right before [startTier], from 0.01 to 1
 * (25% by default). Also used when the group gets unlocked early to fill a tier.
 * @property reduceSpawnRateTier Tier where the group reaches [maxReducedSpawnRate], always above [startTier]. `0` turns
 * the reduction off.
 * @property maxReducedSpawnRate Spawn rate multiplier reached at [reduceSpawnRateTier], from 0.01 to 99.99 and at least
 * 0.01 below [maxSpawnRateMultiplier]. `0` turns the reduction off. The rate goes down in equal steps until then.
 *
 * @author hadouz01
 * @since 1.2.0
 */
data class SpawnGroupConfigEntry(
    var startTier: Int = 1,
    var maxSpawnRateMultiplier: Float = 1.0f,
    var reducedRateInterval: Int = 0,
    var earlyTierSpawnRate: Float = DEFAULT_EARLY_TIER_SPAWN_RATE,
    var reduceSpawnRateTier: Int = 0,
    var maxReducedSpawnRate: Float = 0.0f
) {
    companion object {
        /**
         * Default [earlyTierSpawnRate]: 25% of the max multiplier.
         */
        const val DEFAULT_EARLY_TIER_SPAWN_RATE = 0.25f
    }
}

/**
 * Experience distribution rules used by Exp. Share All.
 *
 * @property expDivisionMethod Whether the active Pokémon's experience is split between the party or copied to it.
 * @property expShareMethod How [ExpDivisionMethod.SHARED] splits the experience: the same slice for everyone, or half
 * for the active Pokémon and half for the rest of the party.
 * @property expShareMultiplier Fraction of the active Pokémon's experience every other member gets with
 * [ExpDivisionMethod.MULTIPLIED], from 0 to 1.
 * @property expShareItemBonus Extra experience multiplier every party member holding a Lucky Egg adds to held Exp. Shares,
 * split between every Exp. Share holder, from 0 to 100. Ex: 0.5 with 4 Lucky Eggs and 2 Exp. Shares = 2× for each holder.
 * @property trainerExpRate Minecraft experience the trainer earns for each experience point a Pokémon that fought earns,
 * from 0.01 to 1. Ex: 0.5 and a Pokémon earning 1000 = 500 points for the trainer.
 * @property captureExpRate Share of the experience a captured Pokémon would give if it had been defeated that every healthy party
 * member earns when it is captured, in or out of battle, from 0 to 1 (0 gives nothing). Ex: 0.5 and a defeat worth 200 = 100.
 *
 * @author hadouz01
 * @since 1.5.0
 */
data class ExpShareConfigEntry(
    var expDivisionMethod: ExpDivisionMethod = ExpDivisionMethod.MULTIPLIED,
    var expShareMethod: ExpShareMethod = ExpShareMethod.EQUALLY,
    var expShareMultiplier: Float = 0.5f,
    var expShareItemBonus: Float = 0.5f,
    var trainerExpRate: Float = 0.1f,
    var captureExpRate: Float = 0.7f
)

/**
 * Wait between two lines of a kind of chatter ([ChatterCategory]), picked at random between both bounds every time.
 *
 * @property minSeconds Shortest wait, in seconds.
 * @property maxSeconds Longest wait, in seconds, never below [minSeconds].
 *
 * @author hadouz01
 * @since 1.8.1
 */
data class ChatterCooldownEntry(
    var minSeconds: Int = 15,
    var maxSeconds: Int = 180
)

/**
 * The whole mod config. Maps keep their insertion order, so the file and Mod Menu keep the same layout.
 *
 * @property debugGrowthTick Shows a debug message every time a berry growth tick is calculated.
 * @property globalHoeFortuneChance Chance per Fortune level of an extra berry when harvesting with a hoe.
 * @property defaultBerryConfig Berry settings used when a berry has none, or a value isn't positive.
 * @property defaultRegularPokeBallConfig Default catch rates of regular custom Poké Balls.
 * @property defaultUltraPokeBallConfig Default catch rates of ultra custom Poké Balls.
 * @property defaultCaracaBallConfig Default catch rates of Caraca Poké Balls.
 * @property defaultExpShareConfig How Exp. Share All splits the experience between the party.
 * @property customBallsEnabled Turns the custom Poké Balls on or off: recipes, loot, the native recipes that craft them,
 * the creative tab and the `pokeball=` aliases. Recipes follow on the next datapack reload.
 * @property regularBallMaterial Item regular Poké Ball recipes ask for, one of [BallMaterials.REGULAR_OPTIONS].
 * @property ultraBallMaterial Item Ultra Poké Ball recipes ask for, one of [BallMaterials.ULTRA_OPTIONS].
 * @property ultraBallCornerFill Item filling the empty corners of the Ultra Poké Ball recipes, one of
 * [BallMaterials.CORNER_OPTIONS], or [BallMaterials.NO_CORNER_FILL] to leave them empty.
 * @property berryMechanicsEnabled Turns the berry growth times, yields, Hoe Fortune bonus and mulch uses on or off.
 * @property dynamicFollowSpeedEnabled Turns the size-based follow distance and catch-up speed of party Pokémon on or off.
 * @property expShareAllEnabled Turns Exp. Share All on or off.
 * @property levelCapEnabled Turns the tier level caps on or off.
 * @property tierCount How many tiers there are, from 1 to 10.
 * @property tierLevelCaps Level cap of each tier, ten values (the ones past [tierCount] wait unused), never lower than the one
 * before, from 1 to 1000. Pokémon of earlier tiers spawn around the cap of the tier before the player's.
 * @property maxTierCaptureCount Caught species needed for the last tier, from 50 to 1025.
 * @property spawnCapEnabled Turns the tier spawn cap on or off.
 * @property tierSpeciesSurplus Extra spawnable species each tier must have beyond what the next tier needs, as a
 * fraction, from 0 to 2 (0.4 by default). With 0.4, a tier leading to one that needs 100 species must have 140.
 * @property tierSpawnLevelsEnabled Turns spawn levels following the strongest party Pokémon and the tier on or off.
 * @property averageSpawnLevelRange Levels below and above the strongest party Pokémon that spawn the most, from 1 to 20.
 * With 6 and a level 12 Pokémon, levels 6 to 18 are the most common.
 * @property averageSpawnLevelChance Minimum share of spawns rolling a level from the most common range, from 0 to 1.
 * @property spawnGroups Spawn rules of every [SpawnGroup], by id.
 * @property playerSharedTieringEnabled Turns player-shared tiering on or off.
 * @property pokemonEnduranceEnabled Whether Pokémon stop at 1 HP instead of fainting from mobs and the world (lava, drowning,
 * explosions), wild ones included. Players, battles, /kill and the void still count.
 * @property pokemonRetreatEnabled Whether a player's Pokémon down to 1 HP in a fight with a mob goes back in its ball,
 * unless its nature is Bold or Brave.
 * @property pokemonToInventoryEnabled Whether the PC shows the "Send to Inventory" button, which puts a Pokémon in its ball
 * item. Balls already holding one can always be opened.
 * @property easyHealingMachineRecipe Whether the Healing Machine takes eight Copper Ingots around a Revival Herb instead of
 * Cobblemon's recipe.
 * @property easyPcRecipe Whether the PC takes Copper Ingots, a Glass and two Stones instead of Cobblemon's recipe.
 * @property apricornDropBoostEnabled Whether picking a grown Apricorn gives between [apricornMinDrop] and [apricornMaxDrop]
 * of it, plus the Hoe Fortune bonus of berries.
 * @property apricornMinDrop Fewest Apricorns a harvest gives with the boost on, from 1 to 6.
 * @property apricornMaxDrop Most Apricorns a harvest gives with the boost on, from 1 to 6.
 * @property apricornSeedChance Chance of an Apricorn Seed for each Apricorn a harvest gives, from 0.01 to 3. Above 1 each
 * Apricorn gives the whole part for sure and the rest as a chance, so 3 gives three seeds per Apricorn. Cobblemon's is 0.1.
 * @property creeperGriefing Whether Creeper explosions break blocks.
 * @property endermanGriefing Whether Endermen pick up and put down blocks.
 * @property ghastGriefing Whether Ghast fireballs break blocks and start fires.
 * @property tierShareBlocklist Players left out of the shared tiers, who progress with their own captures only.
 * @property caracatronScreenColor Caracatron screen color, a folder name in `textures/gui/caracatron/colors/`. It's each
 * player's own choice, so the server's value never replaces the client's.
 * @property caracatronScanSpeed How many times faster the Caracatron scans than a Pokédex, from 1 to 5.
 * @property caracatronDisabledPages Caracatron pages the player turned off, by key. The Pokédex page can't be turned off.
 * It's each player's own choice, like the screen color.
 * @property caracatronDisabledWikiTiers Wiki guide tiers the player hid, by key ([DynamicConfig.WIKI_TIERS]). Each
 * player's own choice, like the screen color.
 * @property tramplingProtection When players falling on farmland don't trample it, so the plant on it stays.
 * @property caracatronMemory What the Caracatron brings back from when it was last closed. It's each player's own choice,
 * like the screen color.
 * @property wikiFfmpegPath Where FFmpeg is on the player's computer, for videos in the Wiki editor: its file or folder, or
 * empty to look for it on the system path. Each player's own choice, like the screen color.
 * @property modConflictsKept Mechanics left on in both this mod and another one, as `<option key>/<mod id>`, so the conflict
 * window doesn't ask again ([ModConflicts]). Each computer's own choice, like the screen color.
 * @property chatterCooldowns Shortest and longest wait of each kind of chatter, by [ChatterCategory] id (Pokémon chatter
 * jar only): the weather and places, NPCs and mobs, other Pokémon, home, the trainer's gear, the Pokémon itself and its
 * memories. Shorter waits make a kind come up more often once a Pokémon's silence is over.
 * @property chatterBubbleSeconds How long the speech bubble over a talking Pokémon stays, in seconds, from 3 to 15.
 * @property chatterTriggerSeconds Longest time, in seconds, a Pokémon keeps a lower chance of reacting again to the same
 * kind of moment (rain starting, a monster showing up, a new biome) after reacting to it.
 * @property xaeroPokemonLevel Shows each Pokémon's level over its icon on the radar of Xaero's Minimap. Each player's own choice, like
 * the screen color.
 * @property xaeroPokemonLevelDistance How far the level on Xaero's Minimap sits from the Pokémon's icon, from 0 to 5 (2 by default),
 * each step a pixel. Each player's own choice, like the screen color.
 * @property chatterHardCooldownSeconds Seconds a Pokémon stays quiet after any line, from 5 to 300. Only send out lines and
 * `/caraca speak` talk during it. Quiet natured ones wait half as long again.
 * @property chatterFightCooldownSeconds Same silence for lines about the trainer's fights with mobs and the Pokémon's own
 * battles, from 5 to 300. The two silences don't touch each other.
 *
 * @author hadouz01
 * @since 1.0.0
 */
data class ConfigData(
    var debugGrowthTick: Boolean = false,
    var globalHoeFortuneChance: Float = 0.57f,
    var defaultBerryConfig: BerryConfigEntry = BerryConfigEntry(
        minYield = 1,
        maxYield = 6,
        minGrowthTime = 1.0f,
        maxGrowthTime = 5.0f,
        fortuneBonus = DynamicConfig.DEFAULT_FORTUNE_BONUS
    ),
    var defaultRegularPokeBallConfig: PokeBallConfigEntry = PokeBallConfigEntry(
        defaultCaptureRate = 1.0f,
        boostedCaptureRate = 1.5f
    ),
    var defaultUltraPokeBallConfig: PokeBallConfigEntry = PokeBallConfigEntry(
        defaultCaptureRate = 3.35f,
        boostedCaptureRate = 6.7f
    ),
    var defaultCaracaBallConfig: PokeBallConfigEntry = PokeBallConfigEntry(
        defaultCaptureRate = 6.7f,
        boostedCaptureRate = 6.7f
    ),
    val defaultExpShareConfig: ExpShareConfigEntry = ExpShareConfigEntry(
        expDivisionMethod = ExpDivisionMethod.MULTIPLIED,
        expShareMethod = ExpShareMethod.EQUALLY,
        expShareMultiplier = 0.5f,
        expShareItemBonus = 0.5f,
        trainerExpRate = 0.1f,
        captureExpRate = 0.7f
    ),
    var customBallsEnabled: Boolean = true,
    var regularBallMaterial: String = BallMaterials.REGULAR_OPTIONS.first(),
    var ultraBallMaterial: String = BallMaterials.ULTRA_OPTIONS.first(),
    var ultraBallCornerFill: String = BallMaterials.NO_CORNER_FILL,
    var berryMechanicsEnabled: Boolean = true,
    var dynamicFollowSpeedEnabled: Boolean = true,
    var expShareAllEnabled: Boolean = true,
    var levelCapEnabled: Boolean = true,
    var tierCount: Int = 6,
    var tierLevelCaps: MutableList<Int> = DEFAULT_TIER_LEVEL_CAPS.toMutableList(),
    var maxTierCaptureCount: Int = 512,
    var spawnCapEnabled: Boolean = true,
    var tierSpeciesSurplus: Float = 0.4f,
    var tierSpawnLevelsEnabled: Boolean = true,
    var averageSpawnLevelRange: Int = 6,
    var averageSpawnLevelChance: Float = 0.65f,
    val spawnGroups: MutableMap<String, SpawnGroupConfigEntry> = linkedMapOf(),
    var playerSharedTieringEnabled: Boolean = false,
    var pokemonEnduranceEnabled: Boolean = true,
    var pokemonRetreatEnabled: Boolean = true,
    var pokemonToInventoryEnabled: Boolean = true,
    var easyHealingMachineRecipe: Boolean = false,
    var easyPcRecipe: Boolean = false,
    var apricornDropBoostEnabled: Boolean = false,
    var apricornMinDrop: Int = 1,
    var apricornMaxDrop: Int = 3,
    var apricornSeedChance: Float = 0.1f,
    var creeperGriefing: Boolean = true,
    var endermanGriefing: Boolean = true,
    var ghastGriefing: Boolean = true,
    var tierShareBlocklist: MutableList<String> = mutableListOf(),
    var caracatronScreenColor: String = DynamicConfig.DEFAULT_CARACATRON_COLOR,
    var caracatronScanSpeed: Int = 2,
    var caracatronDisabledPages: MutableList<String> = mutableListOf(),
    var caracatronDisabledWikiTiers: MutableList<String> = mutableListOf(),
    var tramplingProtection: TramplingProtection = TramplingProtection.NEVER,
    var caracatronMemory: CaracatronMemory = CaracatronMemory.PAGE_AND_SEARCH,
    var wikiFfmpegPath: String = "",
    var modConflictsKept: MutableList<String> = mutableListOf(),
    var chatterCooldowns: MutableMap<String, ChatterCooldownEntry> = linkedMapOf(),
    var chatterBubbleSeconds: Int = 6,
    var chatterTriggerSeconds: Int = 300,
    var chatterHardCooldownSeconds: Int = 45,
    var chatterFightCooldownSeconds: Int = 30,
    var xaeroPokemonLevel: Boolean = true,
    var xaeroPokemonLevelDistance: Int = 2
)

/**
 * Loads, saves and sanitizes the mod config, `config/caraca_customs/server_config.json`.
 *
 * @author hadouz01
 * @since 1.0.0
 */
object DynamicConfig {

    /**
     * Bounds of the Apricorns a boosted harvest gives ([ConfigData.apricornMinDrop], [ConfigData.apricornMaxDrop]).
     */
    const val MIN_APRICORN_DROP = 1
    const val MAX_APRICORN_DROP = 6

    /**
     * Bounds of the chance of an Apricorn Seed per Apricorn ([ConfigData.apricornSeedChance]).
     */
    const val MIN_APRICORN_SEED_CHANCE = 0.01f
    const val MAX_APRICORN_SEED_CHANCE = 3.0f

    /**
     * Highest berry yield a tree can be configured with, without Rich Mulch.
     */
    const val MAX_YIELD_CAP = 6

    /**
     * Lowest yield of a tree with Rich Mulch.
     */
    const val MIN_RICH_MULCH_YIELD = 3

    /**
     * Highest yield of a tree with Rich Mulch, the configured yield doubled.
     */
    const val MAX_RICH_MULCH_YIELD = MAX_YIELD_CAP * 2

    private const val GLOBAL_MIN_YIELD_BOUND = 1
    /**
     * Bounds of the berry growth times, in minutes: the min time from [MIN_GROWTH_TIME] (3 seconds), the max time from
     * [MIN_MAX_GROWTH_TIME] (6 seconds), both up to [MAX_GROWTH_TIME].
     */
    const val MIN_GROWTH_TIME = 0.05f
    const val MIN_MAX_GROWTH_TIME = 0.10f
    const val MAX_GROWTH_TIME = 300.0f

    /**
     * Bounds and default of the berries each successful Hoe Fortune roll adds ([BerryConfigEntry.fortuneBonus]).
     */
    const val MIN_FORTUNE_BONUS = 1
    const val MAX_FORTUNE_BONUS = 6
    const val DEFAULT_FORTUNE_BONUS = 2

    private const val GLOBAL_BALL_RATE_FLOOR = 0.01f
    private const val ABSOLUTE_BALL_RATE_CEILING = 10000.0f

    private const val MIN_FORTUNE_CHANCE = 0.0f
    private const val MAX_FORTUNE_CHANCE = 1.0f

    /**
     * Bounds of [ConfigData.tierCount].
     */
    const val MIN_TIER_COUNT = 1
    const val MAX_TIER_COUNT = 10

    /**
     * Bounds of each of [ConfigData.tierLevelCaps].
     */
    const val MIN_TIER_LEVEL_CAP = 1
    const val MAX_TIER_LEVEL_CAP = 1000

    /**
     * Bounds of [ConfigData.maxTierCaptureCount].
     */
    const val MIN_TIER_CAPTURE_COUNT = 50
    const val MAX_TIER_CAPTURE_COUNT = 1025

    private const val OLD_TIER_COUNT = 6
    private const val PREVIOUS_TIER_COUNT = 5

    private val OLD_SPAWN_GROUP_DEFAULTS: Map<String, SpawnGroupConfigEntry> = mapOf(
        "stage_1_low" to SpawnGroupConfigEntry(startTier = 1),
        "stage_2_lowest" to SpawnGroupConfigEntry(startTier = 2),
        "stage_2_low" to SpawnGroupConfigEntry(startTier = 3),
        "stage_3_lowest" to SpawnGroupConfigEntry(startTier = 3),
        "stage_3_low" to SpawnGroupConfigEntry(startTier = 4),
        "stage_1_medium" to SpawnGroupConfigEntry(startTier = 2, reducedRateInterval = 1, earlyTierSpawnRate = 0.5f),
        "stage_2_medium" to SpawnGroupConfigEntry(startTier = 3),
        "stage_3_medium" to SpawnGroupConfigEntry(startTier = 4),
        "stage_1_high" to SpawnGroupConfigEntry(startTier = 3),
        "stage_2_high" to SpawnGroupConfigEntry(startTier = 4),
        "stage_3_high" to SpawnGroupConfigEntry(startTier = 5, reducedRateInterval = 1),
        "starter_stage_1" to SpawnGroupConfigEntry(startTier = 2),
        "starter_stage_2" to SpawnGroupConfigEntry(startTier = 3),
        "starter_stage_3" to SpawnGroupConfigEntry(startTier = 4),
        "regular_legendary" to SpawnGroupConfigEntry(startTier = 5, reducedRateInterval = 1),
        "mythical_legendary" to SpawnGroupConfigEntry(startTier = 6, reducedRateInterval = 1)
    )

    /**
     * Highest value of [ExpShareConfigEntry.expShareItemBonus].
     */
    const val MAX_EXP_SHARE_ITEM_BONUS = 100.0f

    /**
     * Bounds of [ExpShareConfigEntry.trainerExpRate].
     */
    const val MIN_TRAINER_EXP_RATE = 0.01f
    const val MAX_TRAINER_EXP_RATE = 1.0f

    /**
     * Bounds of the [SpawnGroupConfigEntry] fields.
     */
    const val MIN_SPAWN_RATE_MULTIPLIER = 0.01f
    const val MAX_SPAWN_RATE_MULTIPLIER = 100.0f
    const val MAX_REDUCED_RATE_INTERVAL = 3
    const val MAX_REDUCED_SPAWN_RATE = 99.99f
    const val SPAWN_RATE_STEP = 0.01f
    const val MAX_EARLY_TIER_SPAWN_RATE = 1.0f

    /**
     * Bounds of [ConfigData.tierSpeciesSurplus].
     */
    const val MAX_TIER_SPECIES_SURPLUS = 2.0f

    /**
     * Default value of [ConfigData.caracatronScreenColor].
     */
    const val DEFAULT_CARACATRON_COLOR = "cerulean"

    /**
     * Caracatron screen colors whose folder was renamed, by old name. The blue screen became Cerulean in 1.25.3.
     */
    private val RENAMED_CARACATRON_COLORS = mapOf("blue" to "cerulean")

    /**
     * Bounds of [ConfigData.caracatronScanSpeed].
     */
    const val MIN_CARACATRON_SCAN_SPEED = 1
    const val MAX_CARACATRON_SCAN_SPEED = 5

    /**
     * Bounds of the [ConfigData.chatterCooldowns] waits.
     */
    const val MIN_CHATTER_SECONDS = 3
    const val MAX_CHATTER_SECONDS = 7200

    /**
     * Bounds of [ConfigData.chatterBubbleSeconds].
     */
    const val MIN_CHATTER_BUBBLE_SECONDS = 3
    const val MAX_CHATTER_BUBBLE_SECONDS = 15

    /**
     * Bounds of [ConfigData.chatterTriggerSeconds].
     */
    const val MIN_CHATTER_TRIGGER_SECONDS = 10
    const val MAX_CHATTER_TRIGGER_SECONDS = 600

    /**
     * Bounds of [ConfigData.xaeroPokemonLevelDistance].
     */
    const val MIN_XAERO_LEVEL_DISTANCE = 0
    const val MAX_XAERO_LEVEL_DISTANCE = 5

    /**
     * Bounds of [ConfigData.averageSpawnLevelRange].
     */
    const val MIN_AVERAGE_SPAWN_LEVEL_RANGE = 1
    const val MAX_AVERAGE_SPAWN_LEVEL_RANGE = 20

    /**
     * Bounds of [ConfigData.chatterHardCooldownSeconds] and [ConfigData.chatterFightCooldownSeconds].
     */
    const val MIN_CHATTER_SILENCE_SECONDS = 5
    const val MAX_CHATTER_SILENCE_SECONDS = 300

    /**
     * Keys of the Caracatron pages a player can turn off, every page but the Pokédex.
     */
    val TOGGLEABLE_CARACATRON_PAGES = listOf("caraca", "drops", "materials", "wiki", "notes")

    /**
     * Tiers of the Caracatron's Wiki guides, from the simplest to the hardest. Guides with no tier are basic.
     */
    val WIKI_TIERS = listOf("novice", "basic", "moderate", "advanced")

    /**
     * Caracatron pages whose key was renamed, by old key. The Guide became the Wiki.
     */
    private val RENAMED_CARACATRON_PAGES = mapOf("guide" to "wiki")

    /**
     * Gets the current key of a Caracatron page saved under an older one ([RENAMED_CARACATRON_PAGES]).
     *
     * @param key Saved page key.
     */
    fun renamedCaracatronPage(key: String): String = RENAMED_CARACATRON_PAGES[key] ?: key

    private val GSON: Gson = GsonBuilder().setPrettyPrinting().create()
    private val NETWORK_GSON: Gson = Gson()
    private val CONFIG_FILE: File = FabricLoader.getInstance().configDir
        .resolve("caraca_customs")
        .resolve("server_config.json")
        .toFile()

    /**
     * Config in use. Java code reads it through [DynamicConfig.getData].
     */
    @JvmStatic
    var data: ConfigData = ConfigData()
        private set

    /**
     * Whether [data] came from a server ([loadFromJsonString]) instead of the config file.
     */
    var isFromServer: Boolean = false
        private set

    /**
     * Loads the config file, or creates it with the defaults.
     */
    fun load() {
        isFromServer = false
        if (!CONFIG_FILE.parentFile.exists()) {
            CONFIG_FILE.parentFile.mkdirs()
        }

        if (!CONFIG_FILE.exists()) {
            data = ConfigData()
            populateMissingDefaults()
            save()
            return
        }

        runCatching {
            FileReader(CONFIG_FILE).use { reader ->
                data = GSON.fromJson(reader, ConfigData::class.java) ?: ConfigData()
            }
        }.onFailure {
            data = ConfigData()
        }

        moveOffSixTierDefaults()
        moveToSixTiers()
        populateMissingDefaults()
        sanitizeAndValidateEntries()
        save()
    }

    /**
     * Moves configs still on the old default 5 tiers to the 6 tier default, when no spawn group was changed by hand.
     */
    private fun moveToSixTiers() {
        if (data.tierCount != PREVIOUS_TIER_COUNT) return
        val untouched = SpawnGroup.entries.all { group -> (data.spawnGroups[group.id] ?: group.defaultConfig) == group.defaultConfig }
        if (untouched) data.tierCount = ConfigData().tierCount
    }

    /**
     * Moves configs still on the old default 6 tiers to the default spawn group rules. The tier count stays.
     * Configs with a different tier count or any spawn group changed by hand are left alone.
     */
    private fun moveOffSixTierDefaults() {
        if (data.tierCount != OLD_TIER_COUNT) return
        val untouched = data.spawnGroups.all { (id, entry) -> OLD_SPAWN_GROUP_DEFAULTS[id]?.let { it == entry } ?: true }
        if (!untouched) return
        data.tierCount = ConfigData().tierCount
        SpawnGroup.entries.forEach { group -> data.spawnGroups[group.id] = group.defaultConfig }
    }

    /**
     * Sanitizes the config and saves it to disk.
     */
    fun save() {
        sanitizeAndValidateEntries()
        SpawnTierTable.invalidate()
        runCatching {
            FileWriter(CONFIG_FILE).use { writer ->
                GSON.toJson(data, writer)
            }
        }
    }

    /**
     * Changes the Caracatron screen color and saves it with [savePersonalChoices].
     *
     * @param color Name of the color folder.
     */
    fun saveCaracatronScreenColor(color: String) {
        data.caracatronScreenColor = sanitizeCaracatronColor(color)
        savePersonalChoices()
    }

    /**
     * Writes only the personal choices ([keepPersonalChoices]) to the config file, leaving every other value in it as
     * it was, so a client connected to a server never saves the server's settings as its own.
     */
    fun savePersonalChoices() {
        sanitizeAndValidateEntries()
        val local = runCatching { FileReader(CONFIG_FILE).use { GSON.fromJson(it, ConfigData::class.java) } }.getOrNull() ?: return
        keepPersonalChoices(data, local)
        runCatching {
            FileWriter(CONFIG_FILE).use { writer ->
                GSON.toJson(local, writer)
            }
        }
    }

    /**
     * Copies the choices each player makes for themselves, which a server never overrides: the Caracatron screen
     * color, its turned off pages and Wiki tiers, what it remembers, where FFmpeg is and the levels on Xaero's Minimap.
     *
     * @param from Config to copy from.
     * @param into Config to copy into.
     */
    private fun keepPersonalChoices(from: ConfigData, into: ConfigData) {
        into.caracatronScreenColor = from.caracatronScreenColor
        into.caracatronDisabledPages = from.caracatronDisabledPages
        into.caracatronDisabledWikiTiers = from.caracatronDisabledWikiTiers
        into.caracatronMemory = from.caracatronMemory
        into.wikiFfmpegPath = from.wikiFfmpegPath
        into.modConflictsKept = from.modConflictsKept
        into.xaeroPokemonLevel = from.xaeroPokemonLevel
        into.xaeroPokemonLevelDistance = from.xaeroPokemonLevelDistance
    }

    /**
     * Adds every spawn group missing from the config.
     */
    private fun populateMissingDefaults() {
        populateSpawnGroupDefaults()
    }

    /**
     * Keeps one wait per chatter category, in [ChatterCategory] order: missing ones get their defaults, unknown ones are
     * dropped, and both bounds stay between [MIN_CHATTER_SECONDS] and [MAX_CHATTER_SECONDS], the longest never below the
     * shortest.
     *
     * @param cooldowns Waits as read from the file, `null` when it has none.
     */
    private fun sanitizeChatterCooldowns(cooldowns: MutableMap<String, ChatterCooldownEntry>?): MutableMap<String, ChatterCooldownEntry> {
        val sanitized = linkedMapOf<String, ChatterCooldownEntry>()
        ChatterCategory.entries.forEach { category ->
            val entry = cooldowns?.get(category.id) ?: category.defaultEntry()
            entry.minSeconds = entry.minSeconds.coerceIn(MIN_CHATTER_SECONDS, MAX_CHATTER_SECONDS)
            entry.maxSeconds = entry.maxSeconds.coerceIn(entry.minSeconds, MAX_CHATTER_SECONDS)
            sanitized[category.id] = entry
        }
        return sanitized
    }

    /**
     * Wait between two lines of a kind of chatter, or its defaults when it's missing from the config.
     *
     * @param category Kind of lines.
     */
    fun chatterCooldownOf(category: ChatterCategory): ChatterCooldownEntry =
        data.chatterCooldowns[category.id] ?: category.defaultEntry()

    /**
     * Adds every spawn group missing from the config, with its defaults.
     */
    private fun populateSpawnGroupDefaults() {
        SpawnGroup.entries.forEach { group ->
            data.spawnGroups.putIfAbsent(group.id, group.defaultConfig)
        }
    }

    /**
     * Keeps a spawn group entry within its bounds:
     * - the start tier between 1 and the tier count;
     * - the max multiplier between 0.01 and 100, the interval between 0 and 3 and the early tier rate between 0.01 and 1;
     * - the reduction tier above the start tier and up to the tier count, or `0` (disabled) when that's impossible;
     * - the reduced rate between 0.01 and 99.99 and at least 0.01 below the max multiplier, or `0` (disabled).
     *
     * @param entry Spawn group entry.
     * @param tierCount Amount of tiers configured.
     */
    private fun sanitizeSpawnGroup(entry: SpawnGroupConfigEntry, tierCount: Int) {
        entry.startTier = entry.startTier.coerceIn(1, tierCount)
        entry.maxSpawnRateMultiplier = entry.maxSpawnRateMultiplier.coerceIn(MIN_SPAWN_RATE_MULTIPLIER, MAX_SPAWN_RATE_MULTIPLIER)
        entry.reducedRateInterval = entry.reducedRateInterval.coerceIn(0, MAX_REDUCED_RATE_INTERVAL)
        entry.earlyTierSpawnRate = entry.earlyTierSpawnRate.coerceIn(MIN_SPAWN_RATE_MULTIPLIER, MAX_EARLY_TIER_SPAWN_RATE)

        if (entry.reduceSpawnRateTier != 0) {
            entry.reduceSpawnRateTier = entry.reduceSpawnRateTier.coerceAtMost(tierCount)
            if (entry.reduceSpawnRateTier <= entry.startTier) {
                entry.reduceSpawnRateTier = 0
            }
        }

        if (entry.maxReducedSpawnRate <= 0.0f) {
            entry.maxReducedSpawnRate = 0.0f
            return
        }

        val reducedCeiling = minOf(MAX_REDUCED_SPAWN_RATE, entry.maxSpawnRateMultiplier - SPAWN_RATE_STEP)
        entry.maxReducedSpawnRate = if (reducedCeiling < MIN_SPAWN_RATE_MULTIPLIER) {
            0.0f
        } else {
            entry.maxReducedSpawnRate.coerceIn(MIN_SPAWN_RATE_MULTIPLIER, reducedCeiling)
        }
    }

    /**
     * Gets the spawn rules of a group, or its defaults when it's missing from the config.
     *
     * @param group Spawn group.
     */
    @JvmStatic
    fun getSpawnGroupConfigFor(group: SpawnGroup): SpawnGroupConfigEntry {
        return data.spawnGroups[group.id] ?: group.defaultConfig
    }

    /**
     * Makes [ConfigData.tierLevelCaps] ten values, each within bounds and never lower than the one before.
     */
    private fun sanitizeTierLevelCaps() {
        val caps = data.tierLevelCaps.toMutableList()
        while (caps.size < MAX_TIER_COUNT) caps.add(DEFAULT_TIER_LEVEL_CAPS[caps.size])
        var previous = MIN_TIER_LEVEL_CAP
        data.tierLevelCaps = caps.take(MAX_TIER_COUNT).map { cap ->
            cap.coerceIn(previous, MAX_TIER_LEVEL_CAP).also { previous = it }
        }.toMutableList()
    }

    /**
     * Keeps every value of the config within its bounds.
     */
    private fun sanitizeAndValidateEntries() {
        data.globalHoeFortuneChance = data.globalHoeFortuneChance.coerceIn(MIN_FORTUNE_CHANCE, MAX_FORTUNE_CHANCE)
        data.apricornMinDrop = data.apricornMinDrop.coerceIn(MIN_APRICORN_DROP, MAX_APRICORN_DROP)
        data.apricornMaxDrop = data.apricornMaxDrop.coerceIn(data.apricornMinDrop, MAX_APRICORN_DROP)
        data.apricornSeedChance = data.apricornSeedChance.coerceIn(MIN_APRICORN_SEED_CHANCE, MAX_APRICORN_SEED_CHANCE)
        data.tierCount = data.tierCount.coerceIn(MIN_TIER_COUNT, MAX_TIER_COUNT)
        data.maxTierCaptureCount = data.maxTierCaptureCount.coerceIn(MIN_TIER_CAPTURE_COUNT, MAX_TIER_CAPTURE_COUNT)
        sanitizeTierLevelCaps()
        data.tierSpeciesSurplus = data.tierSpeciesSurplus.coerceIn(0.0f, MAX_TIER_SPECIES_SURPLUS)
        data.xaeroPokemonLevelDistance = data.xaeroPokemonLevelDistance.coerceIn(MIN_XAERO_LEVEL_DISTANCE, MAX_XAERO_LEVEL_DISTANCE)
        data.averageSpawnLevelRange = data.averageSpawnLevelRange.coerceIn(MIN_AVERAGE_SPAWN_LEVEL_RANGE, MAX_AVERAGE_SPAWN_LEVEL_RANGE)
        data.averageSpawnLevelChance = data.averageSpawnLevelChance.coerceIn(0.0f, 1.0f)
        data.spawnGroups.values.forEach { entry -> sanitizeSpawnGroup(entry, data.tierCount) }
        sanitizeGlobalDefaultBerryConfig(data.defaultBerryConfig)

        sanitizeGlobalPokeBallConfig(data.defaultRegularPokeBallConfig)
        sanitizeGlobalPokeBallConfig(data.defaultUltraPokeBallConfig)
        sanitizeGlobalPokeBallConfig(data.defaultCaracaBallConfig)

        sanitizeExpShareConfig(data.defaultExpShareConfig)
        data.caracatronScreenColor = sanitizeCaracatronColor(data.caracatronScreenColor as String?)
        data.caracatronScanSpeed = data.caracatronScanSpeed.coerceIn(MIN_CARACATRON_SCAN_SPEED, MAX_CARACATRON_SCAN_SPEED)
        data.chatterCooldowns = sanitizeChatterCooldowns(data.chatterCooldowns as MutableMap<String, ChatterCooldownEntry>?)
        data.chatterBubbleSeconds = data.chatterBubbleSeconds.coerceIn(MIN_CHATTER_BUBBLE_SECONDS, MAX_CHATTER_BUBBLE_SECONDS)
        data.chatterTriggerSeconds = data.chatterTriggerSeconds.coerceIn(MIN_CHATTER_TRIGGER_SECONDS, MAX_CHATTER_TRIGGER_SECONDS)
        data.chatterHardCooldownSeconds = data.chatterHardCooldownSeconds.coerceIn(MIN_CHATTER_SILENCE_SECONDS, MAX_CHATTER_SILENCE_SECONDS)
        data.chatterFightCooldownSeconds = data.chatterFightCooldownSeconds.coerceIn(MIN_CHATTER_SILENCE_SECONDS, MAX_CHATTER_SILENCE_SECONDS)
        data.tramplingProtection = (data.tramplingProtection as TramplingProtection?) ?: TramplingProtection.NEVER
        data.caracatronMemory = (data.caracatronMemory as CaracatronMemory?) ?: CaracatronMemory.PAGE_AND_SEARCH
        data.wikiFfmpegPath = (data.wikiFfmpegPath as String?).orEmpty().trim()
        data.modConflictsKept = (data.modConflictsKept as MutableList<String>?).orEmpty().map { it.trim() }.filter { it.isNotEmpty() }.distinct().toMutableList()
        data.caracatronDisabledPages = (data.caracatronDisabledPages as MutableList<String>?).orEmpty()
            .map(::renamedCaracatronPage)
            .filter { it in TOGGLEABLE_CARACATRON_PAGES }
            .distinct()
            .toMutableList()
        data.caracatronDisabledWikiTiers = (data.caracatronDisabledWikiTiers as MutableList<String>?).orEmpty()
            .filter { it in WIKI_TIERS }
            .distinct()
            .toMutableList()
        data.regularBallMaterial = BallMaterials.sanitize(data.regularBallMaterial as String?, BallMaterials.REGULAR_OPTIONS)
        data.ultraBallMaterial = BallMaterials.sanitize(data.ultraBallMaterial as String?, BallMaterials.ULTRA_OPTIONS)
        data.ultraBallCornerFill = BallMaterials.sanitize(data.ultraBallCornerFill as String?, BallMaterials.CORNER_OPTIONS)
        data.tierShareBlocklist = (data.tierShareBlocklist as MutableList<String>?).orEmpty()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .toMutableList()
    }

    /**
     * Restores enum values Gson left as `null` after a typo in the file, keeps the multiplier between 0 and 1 and the
     * Exp. Share bonus between 0 and [MAX_EXP_SHARE_ITEM_BONUS], both with two decimals.
     *
     * @param entry Exp. Share All configuration entry.
     */
    /**
     * Turns a stored screen color into a valid folder name, lowercase (older files kept `BLUE`), falling back to
     * [DEFAULT_CARACATRON_COLOR] when it's missing or can't be a folder name. Colors renamed since then are moved to
     * their new folder ([RENAMED_CARACATRON_COLORS]).
     */
    private fun sanitizeCaracatronColor(color: String?): String {
        val folder = color?.trim()?.lowercase().orEmpty()
        if (folder.isEmpty() || '/' in folder || !ResourceLocation.isValidPath(folder)) return DEFAULT_CARACATRON_COLOR
        return RENAMED_CARACATRON_COLORS[folder] ?: folder
    }

    private fun sanitizeExpShareConfig(entry: ExpShareConfigEntry) {
        if ((entry.expDivisionMethod as ExpDivisionMethod?) == null) entry.expDivisionMethod = ExpDivisionMethod.MULTIPLIED
        if ((entry.expShareMethod as ExpShareMethod?) == null) entry.expShareMethod = ExpShareMethod.EQUALLY
        entry.expShareMultiplier = (entry.expShareMultiplier.coerceIn(0.0f, 1.0f) * 100).roundToInt() / 100.0f
        entry.expShareItemBonus = (entry.expShareItemBonus.coerceIn(0.0f, MAX_EXP_SHARE_ITEM_BONUS) * 100).roundToInt() / 100.0f
        entry.trainerExpRate = (entry.trainerExpRate.coerceIn(MIN_TRAINER_EXP_RATE, MAX_TRAINER_EXP_RATE) * 100).roundToInt() / 100.0f
        entry.captureExpRate = (entry.captureExpRate.coerceIn(0.0f, 1.0f) * 100).roundToInt() / 100.0f
    }

    /**
     * Keeps a tier's default catch rates between 0.01 and 10000, with the boosted rate never below the default one.
     *
     * @param entry Default catch rates of a tier.
     */
    private fun sanitizeGlobalPokeBallConfig(entry: PokeBallConfigEntry) {
        entry.defaultCaptureRate = entry.defaultCaptureRate.coerceIn(GLOBAL_BALL_RATE_FLOOR, ABSOLUTE_BALL_RATE_CEILING)
        entry.boostedCaptureRate = entry.boostedCaptureRate.coerceIn(GLOBAL_BALL_RATE_FLOOR, ABSOLUTE_BALL_RATE_CEILING)

        if (entry.boostedCaptureRate < entry.defaultCaptureRate) {
            entry.boostedCaptureRate = entry.defaultCaptureRate
        }
    }

    /**
     * Keeps the default berry settings above zero and the yield under [MAX_YIELD_CAP].
     *
     * @param defaultEntry Default berry settings.
     */
    private fun sanitizeGlobalDefaultBerryConfig(defaultEntry: BerryConfigEntry) {
        defaultEntry.minYield = defaultEntry.minYield.coerceIn(GLOBAL_MIN_YIELD_BOUND, MAX_YIELD_CAP)
        defaultEntry.maxYield = defaultEntry.maxYield.coerceIn(defaultEntry.minYield, MAX_YIELD_CAP)

        defaultEntry.minGrowthTime = growthTime(defaultEntry.minGrowthTime, MIN_GROWTH_TIME)
        defaultEntry.maxGrowthTime = growthTime(defaultEntry.maxGrowthTime, MIN_MAX_GROWTH_TIME).coerceAtLeast(defaultEntry.minGrowthTime)

        if (defaultEntry.fortuneBonus <= 0) defaultEntry.fortuneBonus = DEFAULT_FORTUNE_BONUS
        defaultEntry.fortuneBonus = defaultEntry.fortuneBonus.coerceAtMost(MAX_FORTUNE_BONUS)
    }

    /**
     * Rounds a growth time to two decimals and keeps it between its lowest value and [MAX_GROWTH_TIME].
     *
     * @param minutes Growth time, in minutes.
     * @param lowest Lowest value allowed.
     */
    private fun growthTime(minutes: Float, lowest: Float): Float {
        return (Math.round(minutes * 100) / 100.0f).coerceIn(lowest, MAX_GROWTH_TIME)
    }

    /**
     * Gets the settings of a berry, which are always [ConfigData.defaultBerryConfig].
     *
     * @param berryId Full id of the berry.
     */
    @JvmStatic
    fun getConfigFor(berryId: String): BerryConfigEntry {
        return data.defaultBerryConfig
    }

    /**
     * Gets the catch rates of a custom ball, always its tier's defaults.
     *
     * @param ballId Path of the ball.
     */
    @JvmStatic
    fun getPokeBallConfigFor(ballId: String): PokeBallConfigEntry {
        return resolveCategoryDefault(ballId.lowercase())
    }

    /**
     * Writes the config as JSON to send it to clients.
     */
    fun serializeToString(): String {
        return NETWORK_GSON.toJson(data)
    }

    /**
     * Replaces the config with the one sent by the server, after sanitizing it. The client keeps its own personal
     * choices ([keepPersonalChoices]).
     *
     * @param json Config sent by the server.
     */
    fun loadFromJsonString(json: String) {
        val serverData = runCatching { GSON.fromJson(json, ConfigData::class.java) }.getOrNull() ?: return
        keepPersonalChoices(data, serverData)
        data = serverData
        isFromServer = true
        SpawnTierTable.invalidate()
        sanitizeAndValidateEntries()
    }

    /**
     * Default catch rates for a ball's [BallTier], the regular ones for unknown balls.
     *
     * @param cleanId Lowercase path of the ball.
     */
    private fun resolveCategoryDefault(cleanId: String): PokeBallConfigEntry {
        return when (CustomBallRegistry.getBallByName(cleanId)?.props?.tier) {
            BallTier.CARACA -> data.defaultCaracaBallConfig
            BallTier.ULTRA -> data.defaultUltraPokeBallConfig
            else -> data.defaultRegularPokeBallConfig
        }
    }
}