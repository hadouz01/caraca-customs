package com.caraca.customs.conveyor

import com.caraca.customs.balls.CustomBallRegistry
import com.caraca.customs.balls.customs.CustomBalls
import com.caraca.customs.balls.modules.BallTier
import com.caraca.customs.config.Feature
import com.cobblemon.mod.common.api.pokeball.PokeBalls
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.Item

/**
 * The Poké Balls a Belt Conveyor can make, in the order of its screen: regular balls, regular ancient balls, the other
 * Cobblemon balls (by the tier of the materials of their recipes, then by name), the Ultra Ball, regular Ultra balls,
 * regular ancient Ultra balls, Caraca balls, the Beast and Cherish Balls and the Master Ball. Colourful Balls aren't here. Client and server build the same list, so a ball is told by its place in it.
 *
 * @author hadouz01
 * @since 1.10.10
 */
object BeltConveyorBalls {

    private const val COBBLEMON = "cobblemon"
    private const val ULTRA_BALL = "ultra_ball"
    private const val MASTER_BALL = "master_ball"
    private const val DEFAULT_BALL = "poke_ball"
    private const val LAST_TIER = 5
    private val BEFORE_MASTER = listOf("beast_ball", "cherish_ball")

    private val TIERS: Map<String, Int> = mapOf(
        1 to listOf("safari_ball", "heal_ball", "ancient_feather_ball", "ancient_heavy_ball"),
        2 to listOf(
            "great_ball", "fast_ball", "level_ball", "lure_ball", "heavy_ball", "friend_ball", "moon_ball", "sport_ball", "net_ball",
            "dive_ball", "nest_ball", "park_ball", "ancient_great_ball", "ancient_wing_ball", "ancient_leaden_ball"
        ),
        3 to listOf("love_ball", "repeat_ball", "timer_ball", "luxury_ball", "dusk_ball", "quick_ball", "ancient_jet_ball", "ancient_gigaton_ball", "ancient_ultra_ball"),
        4 to listOf("dream_ball")
    ).flatMap { (tier, names) -> names.map { it to tier } }.toMap()

    private var cache: List<Item> = emptyList()
    private var picksCache: List<Item> = emptyList()
    private var cachedWithCustomBalls: Boolean? = null

    /**
     * Every ball of the screen, in order.
     */
    fun all(): List<Item> {
        val custom = Feature.CUSTOM_BALLS.isEnabled
        if (cachedWithCustomBalls != custom || cache.isEmpty()) {
            cache = build()
            picksCache = cache + BeltConveyorMisc.ITEMS
            cachedWithCustomBalls = custom
        }
        return cache
    }

    /**
     * Everything a conveyor can be told to make: every ball, then the Misc items ([BeltConveyorMisc]). The place of an
     * item in this list is what the screen, the menu and the block entity use to tell it.
     */
    fun picks(): List<Item> {
        all()
        return picksCache
    }

    /**
     * The plain Poké Ball, the one the conveyor shows going across for the Misc items.
     *
     * @return Its item, the custom one while custom balls are on.
     */
    fun defaultBall(): Item? = itemOf(DEFAULT_BALL)

    private fun build(): List<Item> {
        val customNames = CustomBalls.ALL.map { it.nameId }.toSet()
        val regular = CustomBalls.REGULAR.filter { it.tier != BallTier.CARACA }.mapNotNull { itemOf(it.nameId) }
        val ancient = CustomBalls.ANCIENT.filter { it.tier != BallTier.CARACA }.mapNotNull { itemOf(it.nameId) }
        val others = PokeBalls.all()
            .filter {
                it.name.namespace == COBBLEMON && it.name.path !in customNames && it.name.path != ULTRA_BALL && it.name.path != MASTER_BALL &&
                    it.name.path !in BEFORE_MASTER
            }
            .sortedWith(compareBy({ TIERS[it.name.path] ?: LAST_TIER }, { it.name.path }))
            .mapNotNull { cobblemonItem(it.name.path) }
        val ultraBall = listOfNotNull(cobblemonItem(ULTRA_BALL))
        val ultra = CustomBalls.REGULAR_ULTRA.mapNotNull { itemOf(it.nameId) }
        val ancientUltra = CustomBalls.ANCIENT_ULTRA.mapNotNull { itemOf(it.nameId) }
        val caraca = CustomBalls.ALL.filter { it.tier == BallTier.CARACA }.mapNotNull { itemOf(it.nameId) }
        val master = (BEFORE_MASTER + MASTER_BALL).mapNotNull { cobblemonItem(it) }
        return (regular + ancient + others + ultraBall + ultra + ancientUltra + caraca + master).distinct()
    }

    private fun cobblemonItem(path: String): Item? =
        BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath(COBBLEMON, path)).orElse(null)

    private fun itemOf(name: String): Item? {
        val custom = CustomBallRegistry.getBallByName(name)?.item
        return if (Feature.CUSTOM_BALLS.isEnabled) custom else cobblemonItem(name) ?: custom
    }
}
