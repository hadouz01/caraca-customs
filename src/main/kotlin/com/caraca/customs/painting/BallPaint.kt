package com.caraca.customs.painting

import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import com.mojang.serialization.codecs.RecordCodecBuilder
import io.netty.buffer.ByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.resources.ResourceLocation
import java.util.Optional

/**
 * Paint of a Colourful Ball: the [PaintColor] of its top lid, middle band and bottom lid, the send out sparkle it
 * shows and the ball it was painted from. A part without color keeps the look of that ball. Kept on the item as the
 * `caraca_customs:ball_paint` component, and on thrown balls and caught Pokémon as an aspect ([aspect]).
 *
 * @property top Top lid color, `null` to keep the base ball's.
 * @property band Band color, `null` to keep the base ball's.
 * @property bottom Bottom lid color, `null` to keep the base ball's.
 * @property sparkle Particle folder of the send out sparkle, like `azureball`, `null` for the Poké Ball's.
 * @property base Ball it was painted from, `null` for none.
 * @property named Apricorn color that names the ball, given when both lids were painted with two Apricorns of that color,
 * `null` for a plain Colourful Ball.
 *
 * @author hadouz01
 * @since 1.9.0
 */
data class BallPaint(
    val top: PaintColor? = null,
    val band: PaintColor? = null,
    val bottom: PaintColor? = null,
    val sparkle: String? = null,
    val base: ResourceLocation? = null,
    val named: PaintColor? = null
) {

    companion object {
        /**
         * Start of the aspect that carries a paint.
         */
        const val ASPECT_PREFIX = "caraca_paint="

        private const val SEPARATOR = ";"
        private const val NONE = "-"
        private const val MAX_SPARKLE_LENGTH = 64
        private val SPARKLE_PATTERN = Regex("[a-z0-9_]{1,$MAX_SPARKLE_LENGTH}")

        private val COLOR_CODEC: Codec<PaintColor> = Codec.STRING.comapFlatMap(
            { key -> PaintColor.byKey(key)?.let { DataResult.success(it) } ?: DataResult.error { "Unknown paint color $key" } },
            PaintColor::key
        )

        private val COLOR_STREAM_CODEC: StreamCodec<ByteBuf, PaintColor> = ByteBufCodecs.idMapper({ PaintColor.entries[it] }, PaintColor::ordinal)

        /**
         * Saves the paint in the item's data.
         */
        val CODEC: Codec<BallPaint> = RecordCodecBuilder.create { instance ->
            instance.group(
                COLOR_CODEC.optionalFieldOf("top").forGetter { Optional.ofNullable(it.top) },
                COLOR_CODEC.optionalFieldOf("band").forGetter { Optional.ofNullable(it.band) },
                COLOR_CODEC.optionalFieldOf("bottom").forGetter { Optional.ofNullable(it.bottom) },
                Codec.STRING.optionalFieldOf("sparkle").forGetter { Optional.ofNullable(it.sparkle) },
                ResourceLocation.CODEC.optionalFieldOf("base").forGetter { Optional.ofNullable(it.base) },
                COLOR_CODEC.optionalFieldOf("named").forGetter { Optional.ofNullable(it.named) }
            ).apply(instance) { top, band, bottom, sparkle, base, named ->
                BallPaint(top.orElse(null), band.orElse(null), bottom.orElse(null), sparkle.orElse(null), base.orElse(null), named.orElse(null))
            }
        }

        /**
         * Sends the paint to clients.
         */
        val STREAM_CODEC: StreamCodec<ByteBuf, BallPaint> = StreamCodec.composite(
            ByteBufCodecs.optional(COLOR_STREAM_CODEC), { Optional.ofNullable(it.top) },
            ByteBufCodecs.optional(COLOR_STREAM_CODEC), { Optional.ofNullable(it.band) },
            ByteBufCodecs.optional(COLOR_STREAM_CODEC), { Optional.ofNullable(it.bottom) },
            ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8), { Optional.ofNullable(it.sparkle) },
            ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), { Optional.ofNullable(it.base) },
            ByteBufCodecs.optional(COLOR_STREAM_CODEC), { Optional.ofNullable(it.named) }
        ) { top, band, bottom, sparkle, base, named ->
            BallPaint(top.orElse(null), band.orElse(null), bottom.orElse(null), sparkle.orElse(null), base.orElse(null), named.orElse(null))
        }

        /**
         * Checks if a sparkle name is safe to keep: a particle folder name, lowercase letters, digits and underscores.
         *
         * @param sparkle Sparkle name.
         */
        fun isValidSparkle(sparkle: String): Boolean = SPARKLE_PATTERN.matches(sparkle)

        /**
         * Reads the paint of a set of aspects, if it has one.
         *
         * @param aspects Aspects of a ball or a Pokémon.
         */
        fun fromAspects(aspects: Collection<String>): BallPaint? {
            val aspect = aspects.firstOrNull { it.startsWith(ASPECT_PREFIX) } ?: return null
            val parts = aspect.removePrefix(ASPECT_PREFIX).split(SEPARATOR)
            if (parts.size < 5) return null
            return BallPaint(
                PaintColor.byKey(parts[0]),
                PaintColor.byKey(parts[1]),
                PaintColor.byKey(parts[2]),
                parts[3].takeIf { it != NONE && isValidSparkle(it) },
                parts[4].takeIf { it != NONE }?.let(ResourceLocation::tryParse),
                PaintColor.byKey(parts.getOrNull(5))
            )
        }
    }

    /**
     * The paint as an aspect, like `caraca_paint=red;black;red;azureball;caraca_customs:poke_ball;red`.
     */
    fun aspect(): String = ASPECT_PREFIX +
        listOf(top?.key ?: NONE, band?.key ?: NONE, bottom?.key ?: NONE, sparkle ?: NONE, base?.toString() ?: NONE, named?.key ?: NONE)
            .joinToString(SEPARATOR)

    /**
     * Color of a part.
     *
     * @param part 0 for the top lid, 1 for the band, 2 for the bottom lid.
     */
    fun part(part: Int): PaintColor? = when (part) {
        0 -> top
        1 -> band
        else -> bottom
    }

    /**
     * Paints this one over another: parts and sparkle left empty here keep the other's. The name is never taken from
     * the other one, the painter works it out.
     *
     * @param under Paint underneath.
     */
    fun over(under: BallPaint): BallPaint = BallPaint(
        top ?: under.top,
        band ?: under.band,
        bottom ?: under.bottom,
        sparkle ?: under.sparkle,
        under.base ?: base,
        named
    )
}
