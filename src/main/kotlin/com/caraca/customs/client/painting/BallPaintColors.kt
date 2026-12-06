package com.caraca.customs.client.painting

import com.caraca.customs.painting.BallPaint
import com.caraca.customs.painting.PaintColor
import com.mojang.blaze3d.platform.NativeImage
import net.minecraft.client.Minecraft
import net.minecraft.resources.ResourceLocation

/**
 * Colors a Colourful Ball is drawn with. Painted parts use their paint; the others take the color of the ball it was
 * painted from: a regular ball's top lid is its own [PaintColor], and every other part is read once from that ball's
 * item sprite (`textures/item/poke_balls/<ball>.png`, the same one Cobblemon's PC shows) and matched to the closest
 * paint color. Balls painted from nothing get [DEFAULTS].
 *
 * @author hadouz01
 * @since 1.9.0
 */
object BallPaintColors {

    /**
     * Teal top, yellow band and purple bottom, the look of a Colourful Ball with no paint.
     */
    val DEFAULTS = listOf(PaintColor.TEAL, PaintColor.YELLOW, PaintColor.PURPLE)

    private const val SPRITE_SIZE = 16f
    private val PART_ROWS = listOf(2..6, 7..9, 10..13)
    private const val BRIGHT = 70
    private const val DARK = 80
    private const val OPAQUE = 128
    private const val RGB = 0xFFFFFF

    private val baseColors = HashMap<ResourceLocation, List<PaintColor>>()

    /**
     * Top, band and bottom colors of a paint.
     *
     * @param paint Paint, `null` for an unpainted ball.
     */
    fun colorsOf(paint: BallPaint?): List<PaintColor> {
        val base = paint?.base?.let(::baseColorsOf) ?: DEFAULTS
        return List(PART_ROWS.size) { paint?.part(it) ?: base[it] }
    }

    /**
     * Forgets the colors read from sprites, after a resource reload.
     */
    fun clear() {
        baseColors.clear()
    }

    private fun baseColorsOf(ball: ResourceLocation): List<PaintColor> = baseColors.getOrPut(ball) {
        val sprite = ResourceLocation.fromNamespaceAndPath(ball.namespace, "textures/item/poke_balls/${ball.path}.png")
        val resource = Minecraft.getInstance().resourceManager.getResource(sprite).orElse(null) ?: return@getOrPut DEFAULTS
        val sampled = runCatching {
            resource.open().use { stream ->
                NativeImage.read(stream).use { image ->
                    PART_ROWS.mapIndexed { part, rows ->
                        val wanted: (Int) -> Boolean = if (part == 1) { brightness -> brightness < DARK } else { brightness -> brightness >= BRIGHT }
                        mostCommon(image, rows, wanted)?.let(PaintColor::nearest) ?: DEFAULTS[part]
                    }
                }
            }
        }.getOrDefault(DEFAULTS)
        listOf(PaintColor.topOfBall(ball) ?: sampled[0], sampled[1], sampled[2])
    }

    /**
     * Most common opaque color of some rows whose brightness passes [wanted], or of all of them when none does.
     */
    private fun mostCommon(image: NativeImage, rows: IntRange, wanted: (Int) -> Boolean): Int? {
        val scale = image.height / SPRITE_SIZE
        val colors = ArrayList<Int>()
        for (row in rows) {
            val y = (row * scale).toInt().coerceIn(0, image.height - 1)
            for (x in 0 until image.width) {
                val abgr = image.getPixelRGBA(x, y)
                if ((abgr ushr 24) < OPAQUE) continue
                colors += ((abgr and 0xFF) shl 16) or (abgr and 0xFF00) or ((abgr shr 16) and 0xFF)
            }
        }
        val picked = colors.filter { wanted(brightness(it)) }.ifEmpty { colors }
        return picked.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key?.and(RGB)
    }

    private fun brightness(rgb: Int): Int = maxOf(rgb shr 16 and 0xFF, rgb shr 8 and 0xFF, rgb and 0xFF)
}
