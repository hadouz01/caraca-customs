package com.caraca.customs.client.render

import com.caraca.CaracaCustoms
import com.caraca.customs.config.DynamicConfig
import com.caraca.customs.painting.PokeBallChangerBlock
import com.caraca.customs.painting.PokeBallChangerBlockEntity
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import net.fabricmc.fabric.api.client.model.loading.v1.PreparableModelLoadingPlugin
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.LightTexture
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider
import net.minecraft.client.resources.model.ModelResourceLocation
import net.minecraft.core.Direction
import net.minecraft.resources.ResourceLocation
import java.util.concurrent.CompletableFuture

/**
 * Draws the Poké Ball Changer's screen, turned on, in the viewer's own Caracatron screen color
 * (`models/block/poke_ball_changer/screens/<color>.json`), falling back to the default color. The rest of the monitor
 * is its block model.
 *
 * @author hadouz01
 * @since 1.9.0
 */
class PokeBallChangerRenderer(@Suppress("UNUSED_PARAMETER") context: BlockEntityRendererProvider.Context) :
    BlockEntityRenderer<PokeBallChangerBlockEntity> {

    companion object {
        private const val EXTRA_MODEL_VARIANT = "fabric_resource"
        private const val SCREENS = "models/block/poke_ball_changer/screens"
        private const val SCREEN_MODELS = "block/poke_ball_changer/screens"
        private const val QUARTER_TURN = 90f
        private const val HALF = 0.5f

        private var screenModels: Map<String, ResourceLocation> = emptyMap()

        /**
         * Lists the screen color models with the other models, on every resource reload.
         */
        fun registerModels() {
            PreparableModelLoadingPlugin.register({ resources, executor ->
                CompletableFuture.supplyAsync({
                    resources.listResources(SCREENS) { it.namespace == CaracaCustoms.MOD_ID && it.path.endsWith(".json") }
                        .keys
                        .associate { id ->
                            val folder = id.path.removePrefix("$SCREENS/").removeSuffix(".json")
                            folder to CaracaCustoms.id("$SCREEN_MODELS/$folder")
                        }
                        .filterKeys { it.isNotEmpty() && '/' !in it }
                }, executor)
            }) { screens: Map<String, ResourceLocation>, context ->
                screenModels = screens
                context.addModels(screens.values)
            }
        }

        private fun turnsOf(facing: Direction): Int = when (facing) {
            Direction.EAST -> 1
            Direction.SOUTH -> 2
            Direction.WEST -> 3
            else -> 0
        }
    }

    override fun render(
        blockEntity: PokeBallChangerBlockEntity,
        partialTick: Float,
        poseStack: PoseStack,
        buffers: MultiBufferSource,
        packedLight: Int,
        packedOverlay: Int
    ) {
        val id = screenModels[DynamicConfig.data.caracatronScreenColor] ?: screenModels[DynamicConfig.DEFAULT_CARACATRON_COLOR] ?: return
        val minecraft = Minecraft.getInstance()
        val models = minecraft.modelManager
        val model = models.getModel(ModelResourceLocation(id, EXTRA_MODEL_VARIANT)).takeIf { it !== models.missingModel } ?: return
        val facing = blockEntity.blockState.getValue(PokeBallChangerBlock.FACING)

        poseStack.pushPose()
        poseStack.translate(HALF, 0f, HALF)
        poseStack.mulPose(Axis.YP.rotationDegrees(-turnsOf(facing) * QUARTER_TURN))
        poseStack.translate(-HALF, 0f, -HALF)
        minecraft.blockRenderer.modelRenderer.renderModel(poseStack.last(), buffers.getBuffer(RenderType.cutout()), blockEntity.blockState,
            model, 1f, 1f, 1f, LightTexture.FULL_BRIGHT, packedOverlay)
        poseStack.popPose()
    }
}
