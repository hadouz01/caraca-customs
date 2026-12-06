package com.caraca.customs.client.render

import com.caraca.customs.caracatron.Caracatron
import com.caraca.customs.caracatron.CaracatronBlock
import com.caraca.customs.caracatron.CaracatronBlockEntity
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider
import net.minecraft.world.item.ItemDisplayContext
import net.minecraft.world.item.ItemStack
import kotlin.math.sin

/**
 * Draws a placed Caracatron with its handheld 3D model, screen on, in the viewer's own screen color. It faces the
 * block's [CaracatronBlock.ROTATION], tilted back, and floats gently up and down, each one at its own pace.
 *
 * @author hadouz01
 * @since 1.7.11
 */
class CaracatronBlockRenderer(@Suppress("UNUSED_PARAMETER") context: BlockEntityRendererProvider.Context) :
    BlockEntityRenderer<CaracatronBlockEntity> {

    companion object {
        private val STACK = ItemStack(Caracatron.ITEM)
        private const val DEGREES_PER_DIRECTION = 45.0f
        private const val TILT = 45.0f
        private const val SCALE = 0.75f

        /**
         * How far the model's own center sits below the middle of its 0 to 1 box, lifted back so it turns around it.
         */
        private const val MODEL_CENTER_OFFSET = 0.375f
        private const val FLOAT_HEIGHT = 0.04f
        private const val FLOAT_SPEED = 0.05f
    }

    override fun render(
        blockEntity: CaracatronBlockEntity,
        partialTick: Float,
        poseStack: PoseStack,
        buffers: MultiBufferSource,
        packedLight: Int,
        packedOverlay: Int
    ) {
        val minecraft = Minecraft.getInstance()
        val model = CaracatronItemModels.placed(minecraft.modelManager) ?: return
        val rotation = blockEntity.blockState.getValue(CaracatronBlock.ROTATION)
        val time = (blockEntity.level?.gameTime ?: 0L) + partialTick
        val float = sin(time * FLOAT_SPEED + blockEntity.blockPos.hashCode()) * FLOAT_HEIGHT

        poseStack.pushPose()
        poseStack.translate(0.5f, 0.5f + float, 0.5f)
        poseStack.mulPose(Axis.YP.rotationDegrees(-rotation * DEGREES_PER_DIRECTION))
        poseStack.mulPose(Axis.XP.rotationDegrees(TILT))
        poseStack.scale(SCALE, SCALE, SCALE)
        poseStack.translate(0.0f, MODEL_CENTER_OFFSET, 0.0f)
        minecraft.itemRenderer.render(STACK, ItemDisplayContext.NONE, false, poseStack, buffers, packedLight, packedOverlay, model)
        poseStack.popPose()
    }
}
