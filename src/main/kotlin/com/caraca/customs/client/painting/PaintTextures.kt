package com.caraca.customs.client.painting

import com.caraca.CaracaCustoms
import com.caraca.customs.painting.PaintColor
import com.mojang.blaze3d.platform.NativeImage
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.resources.ResourceLocation

/**
 * Drawn part textures of both Colourful Balls (the ancient one's live in `<folder>_ancient`), and whole ball icons put
 * together from them for the screens that show a ball by its file (Cobblemon's party, PC, summary and trade screens).
 * A put together icon is only layering the drawn parts over the details, nothing is tinted; each combination is made
 * once and kept while the game runs.
 *
 * @author hadouz01
 * @since 1.9.0
 */
object PaintTextures {

    /**
     * Kind of ball texture, by the folder its parts live in.
     *
     * @property folder Folder under `textures/`.
     */
    enum class Kind(val folder: String) {
        SPRITE("item/poke_balls/colourful"),
        MODEL("item/poke_balls/models/colourful"),
        ICON("gui/ball/colourful")
    }

    private const val ANCIENT_SUFFIX = "_ancient"
    private const val ANCIENT_KEY = "ancient_"

    private val images = HashMap<ResourceLocation, NativeImage?>()
    private val composed = HashMap<String, ResourceLocation>()

    /**
     * Texture file of one part in one color.
     *
     * @param kind Kind of texture.
     * @param part Part index, 0 top to 2 bottom.
     * @param color Its color.
     * @param ancient Whether it's the Ancient Colourful Ball's.
     */
    fun part(kind: Kind, part: Int, color: PaintColor, ancient: Boolean = false): ResourceLocation =
        CaracaCustoms.id("textures/${folderOf(kind, ancient)}/${ColourfulBallModels.PARTS[part]}_${color.key}.png")

    /**
     * A whole ball texture in some colors, made the first time it's asked for.
     *
     * @param kind Kind of texture, the item sprite or the party icon.
     * @param colors Top, band and bottom colors.
     * @param ancient Whether it's the Ancient Colourful Ball.
     * @return Its texture, or `null` when a part can't be read.
     */
    fun composed(kind: Kind, colors: List<PaintColor>, ancient: Boolean = false): ResourceLocation? {
        val key = "${if (ancient) ANCIENT_KEY else ""}${kind.name.lowercase()}/${colors.joinToString("_") { it.key }}"
        composed[key]?.let { return it }
        val details = image(CaracaCustoms.id("textures/${folderOf(kind, ancient)}/details.png")) ?: return null
        val result = NativeImage(details.width, details.height, true)
        result.copyFrom(details)
        colors.forEachIndexed { index, color ->
            val part = image(part(kind, index, color, ancient)) ?: return null
            for (y in 0 until minOf(part.height, result.height)) for (x in 0 until minOf(part.width, result.width)) {
                val pixel = part.getPixelRGBA(x, y)
                if ((pixel ushr 24) != 0) result.setPixelRGBA(x, y, pixel)
            }
        }
        val id = CaracaCustoms.id("dynamic/colourful_ball/$key")
        Minecraft.getInstance().textureManager.register(id, DynamicTexture(result))
        composed[key] = id
        return id
    }

    /**
     * Releases every put together texture and read part, after a resource reload.
     */
    fun clear() {
        val textures = Minecraft.getInstance().textureManager
        composed.values.forEach(textures::release)
        composed.clear()
        images.values.forEach { it?.close() }
        images.clear()
    }

    private fun folderOf(kind: Kind, ancient: Boolean): String = if (ancient) kind.folder + ANCIENT_SUFFIX else kind.folder

    private fun image(id: ResourceLocation): NativeImage? = images.getOrPut(id) {
        val resource = Minecraft.getInstance().resourceManager.getResource(id).orElse(null) ?: return@getOrPut null
        runCatching { resource.open().use(NativeImage::read) }.getOrNull()
    }
}
