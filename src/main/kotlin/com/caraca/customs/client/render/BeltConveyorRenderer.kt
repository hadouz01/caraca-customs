package com.caraca.customs.client.render

import com.caraca.customs.conveyor.BeltConveyorBalls
import com.caraca.customs.conveyor.BeltConveyorBlock
import com.caraca.customs.conveyor.BeltConveyorBlockEntity
import com.cobblemon.mod.common.item.PokeBallItem
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider
import net.minecraft.client.resources.model.ModelResourceLocation
import net.minecraft.world.item.ItemDisplayContext
import net.minecraft.world.item.ItemStack

/**
 * Draws the Poké Ball a working Belt Conveyor carries: the 3D model of the ball it is crafting, in its own colors, resting
 * on the belt, with its button on the side of the red light, and going from the sending end to the receiving end in exactly
 * one craft (5 seconds). It starts and ends inside the containers at the ends, which hide it, so it never shrinks. Misc
 * items (bread) have no ball of their own, so they always show the plain Poké Ball.
 *
 * The belt's rollers (`belt_active.png`) move one pixel every [TICKS_PER_PIXEL] ticks, the same speed as the ball.
 *
 * @author hadouz01
 * @since 1.10.11
 */
class BeltConveyorRenderer(@Suppress("UNUSED_PARAMETER") context: BlockEntityRendererProvider.Context) :
    BlockEntityRenderer<BeltConveyorBlockEntity> {

    companion object {
        /**
         * Ticks the rollers of the belt take to move one pixel, written in `belt_active.png.mcmeta` as the frame time.
         */
        const val TICKS_PER_PIXEL = 6

        private const val EXTRA_MODEL_VARIANT = "fabric_resource"
        private const val PIXEL = 1.0f / 16.0f
        private const val TRAVEL = BeltConveyorBlockEntity.CRAFT_TICKS / TICKS_PER_PIXEL.toFloat()
        private const val BALL_SCALE = 0.35f

        /**
         * The 3D ball model is 8.5 pixels wide and tall, from -0.25 to 8.25 in its height, so its middle is 4 pixels up.
         */
        private const val MODEL_MIDDLE = 4.0f * PIXEL
        private const val MODEL_RADIUS = 4.25f
        private const val BELT_SURFACE = 4.0f
        private const val BALL_RADIUS = MODEL_RADIUS * BALL_SCALE

        /**
         * The model's button faces north, and the conveyor's red light sits on the west side of its unrotated model. Turning the
         * ball 90 degrees (counterclockwise from above) and then with the block, which `blockstates` turn clockwise by the
         * facing, puts the button on the red light's side whatever the facing.
         */
        private const val FRONT_TURN = 90.0f
    }

    override fun render(
        blockEntity: BeltConveyorBlockEntity,
        partialTick: Float,
        poseStack: PoseStack,
        buffers: MultiBufferSource,
        packedLight: Int,
        packedOverlay: Int
    ) {
        val level = blockEntity.level ?: return
        val state = blockEntity.blockState
        if (!state.getValue(BeltConveyorBlock.ACTIVE)) return
        val item = (blockEntity.shown as? PokeBallItem ?: BeltConveyorBalls.defaultBall() as? PokeBallItem) ?: return
        val minecraft = Minecraft.getInstance()
        val model = minecraft.modelManager.getModel(ModelResourceLocation(item.pokeBall.model3d, EXTRA_MODEL_VARIANT))
        if (model === minecraft.modelManager.missingModel) return

        val facing = state.getValue(BeltConveyorBlock.FACING)
        val along = (blockEntity.cyclePhase(level, partialTick) - 0.5f) * TRAVEL * PIXEL
        poseStack.pushPose()
        poseStack.translate(
            0.5f + facing.stepX * along,
            (BELT_SURFACE + BALL_RADIUS) * PIXEL,
            0.5f + facing.stepZ * along
        )
        poseStack.mulPose(Axis.YP.rotationDegrees(FRONT_TURN - facing.toYRot()))
        poseStack.scale(BALL_SCALE, BALL_SCALE, BALL_SCALE)
        poseStack.translate(0.5f, 0.5f - MODEL_MIDDLE, 0.5f)
        minecraft.itemRenderer.render(
            ItemStack(item), ItemDisplayContext.NONE, false, poseStack, buffers, packedLight, packedOverlay, model
        )
        poseStack.popPose()
    }
}
