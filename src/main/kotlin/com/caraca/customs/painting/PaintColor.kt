package com.caraca.customs.painting

import com.cobblemon.mod.common.api.apricorn.Apricorn
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.ItemStack

/**
 * The 17 colors a Colourful Ball part can have: the top lid colors of the 14 regular Poké Balls, plus Iris, Navy and
 * Cream. Every part of every ball texture has a drawn version in each color (`colourful/<part>_<color>.png`), so balls
 * are put together from those instead of being tinted.
 *
 * The 7 Apricorn colors come straight from an Apricorn; the others are mixes of two colors ([mix]), so a few of them
 * (Iris, Navy) can only be made by painting over a part that already has one of the mixed colors.
 *
 * @property key Id used in the paint data, texture names and lang keys.
 * @property ball Regular ball whose top lid this color is, `null` for the new ones.
 * @property rgb Main color, for tooltips and to match other balls' colors.
 *
 * @author hadouz01
 * @since 1.9.0
 */
enum class PaintColor(val key: String, val ball: String?, val rgb: Int) {
    BLACK("black", "slate", 0x454C6B),
    WHITE("white", "premier", 0xEBEBEB),
    GRAY("gray", "smoked", 0x7E7E7E),
    RED("red", "poke", 0xCD3028),
    YELLOW("yellow", "citrine", 0xFAD534),
    GREEN("green", "verdant", 0x60C10D),
    BLUE("blue", "azure", 0x3789FD),
    PINK("pink", "roseate", 0xCD649A),
    PURPLE("purple", "lavender", 0x9A3BBF),
    ORANGE("orange", "saffron", 0xFF5F00),
    TEAL("teal", "aquamarine", 0x00B4A7),
    BROWN("brown", "cinnamon", 0x905F45),
    HOT_PINK("hot_pink", "cherry", 0xE83C85),
    LIME("lime", "lime", 0x81BA00),
    IRIS("iris", null, 0x879FF0),
    NAVY("navy", null, 0x005A61),
    CREAM("cream", null, 0xFAF3CB);

    /**
     * Name shown in game.
     */
    fun displayName(): Component = Component.translatable("text.caraca_customs.paint_color.$key")

    companion object {
        private const val ANCIENT = "ancient_"
        private const val BALL = "_ball"
        private const val GRAY_SATURATION = 0.15f
        private const val WHITE_BRIGHTNESS = 150
        private const val GRAY_BRIGHTNESS = 60

        private val BY_KEY = entries.associateBy { it.key }
        private val BY_BALL = entries.filter { it.ball != null }.associateBy { it.ball!! } + ("ivory" to WHITE)

        private val MIXES: Map<Set<PaintColor>, PaintColor> = mapOf(
            setOf(BLACK, WHITE) to GRAY,
            setOf(BLUE, RED) to PURPLE,
            setOf(YELLOW, RED) to ORANGE,
            setOf(GREEN, BLUE) to TEAL,
            setOf(RED, GREEN) to BROWN,
            setOf(RED, PINK) to HOT_PINK,
            setOf(YELLOW, GREEN) to LIME,
            setOf(GRAY, BLUE) to IRIS,
            setOf(TEAL, BLACK) to NAVY,
            setOf(WHITE, YELLOW) to CREAM
        )

        private val APRICORNS: Map<Apricorn, PaintColor> = mapOf(
            Apricorn.RED to RED,
            Apricorn.YELLOW to YELLOW,
            Apricorn.BLUE to BLUE,
            Apricorn.GREEN to GREEN,
            Apricorn.PINK to PINK,
            Apricorn.BLACK to BLACK,
            Apricorn.WHITE to WHITE
        )

        private val BY_APRICORN by lazy { APRICORNS.mapKeys { (apricorn, _) -> apricorn.item() } }

        /**
         * Finds a color by its key.
         *
         * @param key Color key.
         */
        fun byKey(key: String?): PaintColor? = key?.let(BY_KEY::get)

        /**
         * Color of an Apricorn item.
         *
         * @param stack Stack to check.
         * @return Its color, or `null` when it isn't an Apricorn.
         */
        fun ofApricorn(stack: ItemStack): PaintColor? = if (stack.isEmpty) null else BY_APRICORN[stack.item]

        /**
         * Mixes two colors: the same color twice stays itself, a pair from the mixing table gives its result.
         *
         * @return The mix, or `null` when the two don't mix.
         */
        fun mix(first: PaintColor, second: PaintColor): PaintColor? = if (first == second) first else MIXES[setOf(first, second)]

        /**
         * Top lid color of a regular Poké Ball, Ancient ones included, like Red for the Poké Ball (the Ancient Ivory Ball
         * is White, like the Premier Ball it stands for).
         *
         * @param ball Ball id.
         * @return Its color, or `null` for any other ball.
         */
        fun topOfBall(ball: ResourceLocation): PaintColor? = BY_BALL[ball.path.removePrefix(ANCIENT).removeSuffix(BALL)]

        /**
         * Color closest to an RGB color, for balls whose parts aren't one of these colors. Grayish colors only go to
         * black, gray or white, by brightness: sprites draw their lids shaded, so a white lid reads as light gray and,
         * matched by distance alone, ended up closer to Iris than to White.
         *
         * @param rgb Color to match.
         */
        fun nearest(rgb: Int): PaintColor {
            val max = maxOf(rgb shr 16 and 0xFF, rgb shr 8 and 0xFF, rgb and 0xFF)
            val min = minOf(rgb shr 16 and 0xFF, rgb shr 8 and 0xFF, rgb and 0xFF)
            if (max == 0 || (max - min).toFloat() / max < GRAY_SATURATION) {
                return when {
                    max >= WHITE_BRIGHTNESS -> WHITE
                    max >= GRAY_BRIGHTNESS -> GRAY
                    else -> BLACK
                }
            }
            return entries.minBy { distance(it.rgb, rgb) }
        }

        private fun distance(first: Int, second: Int): Int {
            val red = (first shr 16 and 0xFF) - (second shr 16 and 0xFF)
            val green = (first shr 8 and 0xFF) - (second shr 8 and 0xFF)
            val blue = (first and 0xFF) - (second and 0xFF)
            return red * red + green * green + blue * blue
        }
    }
}
