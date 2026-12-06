package com.caraca.customs.client.painting

import com.caraca.CaracaCustoms
import com.caraca.customs.painting.BallPainting
import com.caraca.customs.painting.PaintColor
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin
import net.fabricmc.fabric.api.client.model.loading.v1.ModelModifier
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext
import net.minecraft.client.Minecraft
import net.minecraft.client.resources.model.BakedModel
import net.minecraft.client.resources.model.ModelResourceLocation
import net.minecraft.resources.ResourceLocation
import net.minecraft.util.RandomSource
import net.minecraft.world.item.ItemStack
import java.util.function.Supplier

/**
 * Item models of both Colourful Balls, put together from drawn parts instead of tinted: the flat sprites and the 3D
 * models only hold the ball's fixed details (button, inside, outline, the ancient one's clasp), and each of them is
 * wrapped in a [PaintedModel] that adds, with the same transforms, the model of each part in its [PaintColor]
 * (`item/colourful/<sprite|model|ancient_sprite|ancient_model>/<part>_<color>`, 17 colors × 3 parts each).
 *
 * @author hadouz01
 * @since 1.9.0
 */
object ColourfulBallModels {

    /**
     * Which look of the ball a model is.
     *
     * @property folder Folder of its part models.
     * @property id Details model it goes with.
     * @property variant Variant of that model.
     */
    private enum class Kind(val folder: String, val id: ResourceLocation, val variant: String) {
        SPRITE("sprite", BallPainting.COLOURFUL_BALL.model2d, "inventory"),
        MODEL("model", BallPainting.COLOURFUL_BALL.model3d, EXTRA_MODEL_VARIANT),
        ANCIENT_SPRITE("ancient_sprite", BallPainting.ANCIENT_COLOURFUL_BALL.model2d, "inventory"),
        ANCIENT_MODEL("ancient_model", BallPainting.ANCIENT_COLOURFUL_BALL.model3d, EXTRA_MODEL_VARIANT);

        val location = ModelResourceLocation(id, variant)

        /**
         * Whether a model being baked is this one. Item models come with their [ModelResourceLocation], while models
         * added through [ModelLoadingPlugin] come with no top level id, only their [ResourceLocation].
         */
        fun matches(bake: ModelModifier.AfterBake.Context): Boolean =
            bake.topLevelId()?.let { it == location } ?: (variant == EXTRA_MODEL_VARIANT && bake.resourceId() == id)
    }

    private const val EXTRA_MODEL_VARIANT = "fabric_resource"

    /**
     * Name of each part, top to bottom.
     */
    val PARTS = listOf("top", "band", "bottom")

    private val partModels = HashMap<ResourceLocation, BakedModel>()

    /**
     * Loads every part model with the other models and wraps the four details models in a [PaintedModel].
     */
    fun register() {
        ModelLoadingPlugin.register { context ->
            partModels.clear()
            context.addModels(Kind.entries.flatMap { kind -> PARTS.flatMap { part -> PaintColor.entries.map { partId(kind, part, it) } } })
            context.modifyModelAfterBake().register { model, bake ->
                val kind = Kind.entries.firstOrNull { it.matches(bake) }
                if (kind == null || model == null) model else PaintedModel(model, kind)
            }
        }
    }

    /**
     * A Colourful Ball's details model that also draws its parts in the stack's colors. It's never a vanilla model, so
     * Minecraft's renderer (Fabric's Indigo, or Sodium when installed) always asks it for its item quads.
     *
     * @param details Details model.
     * @param kind Which look of the ball it is.
     */
    private class PaintedModel(details: BakedModel, private val kind: Kind) : ForwardingBakedModel(details) {

        override fun isVanillaAdapter(): Boolean = false

        override fun emitItemQuads(stack: ItemStack, randomSupplier: Supplier<RandomSource>, context: RenderContext) {
            super.emitItemQuads(stack, randomSupplier, context)
            if (!BallPainting.isColourful(stack)) return
            val colors = BallPaintColors.colorsOf(stack.get(BallPainting.PAINT))
            PARTS.forEachIndexed { index, part -> partModel(kind, part, colors[index])?.emitItemQuads(stack, randomSupplier, context) }
        }
    }

    private fun partId(kind: Kind, part: String, color: PaintColor): ResourceLocation =
        CaracaCustoms.id("item/colourful/${kind.folder}/${part}_${color.key}")

    private fun partModel(kind: Kind, part: String, color: PaintColor): BakedModel? {
        val id = partId(kind, part, color)
        partModels[id]?.let { return it }
        val models = Minecraft.getInstance().modelManager
        val model = models.getModel(ModelResourceLocation(id, EXTRA_MODEL_VARIANT)).takeIf { it !== models.missingModel } ?: return null
        partModels[id] = model
        return model
    }
}
