package com.caraca.customs.client.gui.painting

import com.caraca.CaracaCustoms
import com.caraca.customs.client.painting.PaintSparkles
import com.caraca.customs.painting.BallPainting
import com.caraca.customs.painting.PokeBallPainterMenu
import com.cobblemon.mod.common.item.PokeBallItem
import com.mojang.blaze3d.platform.Lighting
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.math.Axis
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.renderer.LightTexture
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.client.resources.model.ModelResourceLocation
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.item.ItemDisplayContext
import net.minecraft.world.item.ItemStack

/**
 * The Poké Ball Painter's preview square and the parts both painting screens share. The square shows the 3D model of
 * the ball, turning about one radian a second, like a ball lying on the ground, while "360°" is on, or a sparkle's send
 * out flash, with the "360°" toggle and the check on its corners (sprites cut from `painter_main_screen.png`). Shared:
 * textures drawn with blending on ([blit]), the Minecraft button, the click sound and the player's
 * inventory panel under the screen.
 *
 * @author hadouz01
 * @since 1.9.0
 */
class PaintingPreview {

    companion object {
        /**
         * Height of the inventory panel.
         */
        const val INVENTORY_HEIGHT = 90

        private val INVENTORY = CaracaCustoms.id("textures/gui/poke_ball_painter/inventory.png")
        private val ROTATE = CaracaCustoms.id("textures/gui/poke_ball_painter/rotate.png")
        /**
         * The check that confirms, and its size.
         */
        val CONFIRM: ResourceLocation = CaracaCustoms.id("textures/gui/poke_ball_painter/confirm.png")
        const val CONFIRM_WIDTH = 14
        const val CONFIRM_HEIGHT = 12

        private val BUTTON = ResourceLocation.withDefaultNamespace("widget/button")
        private val BUTTON_HIGHLIGHTED = ResourceLocation.withDefaultNamespace("widget/button_highlighted")
        private val BUTTON_DISABLED = ResourceLocation.withDefaultNamespace("widget/button_disabled")

        private const val INVENTORY_WIDTH = 176
        private const val PREVIEW_X = 86
        private const val PREVIEW_Y = 7
        private const val PREVIEW_SIZE = 82
        private const val ROTATE_X = 87
        private const val ROTATE_Y = 8
        private const val ROTATE_WIDTH = 31
        private const val ROTATE_HEIGHT = 9
        private const val CONFIRM_X = 154
        private const val CONFIRM_Y = 77
        private const val HOVER_MARGIN = 1
        private const val HOVER_COLOR = 0x30FFFFFF
        private const val DIMMED = 0.45f
        private const val TEXT_ON = 0xFFFFFF
        private const val TEXT_OFF = 0xA0A0A0

        private const val MODEL_Z = 150f
        private const val BALL_SCALE = 90f
        private const val BALL_TILT = 18f
        private const val START_YAW = 0.6f
        private const val BALL_CENTER_X = 0.5f
        private const val BALL_CENTER_Y = 0.242f
        private const val BALL_CENTER_Z = 0.5f
        private const val MILLIS_PER_RADIAN = 1000f

        private const val SPARKLE_SIZE = 80
        private const val SPARKLE_FRAME_MILLIS = 42L
        private const val VARIANT = "fabric_resource"

        /**
         * Draws a whole texture 1:1, with blending on.
         *
         * @param texture Texture to draw.
         * @param width Its width, drawn 1:1.
         * @param height Its height.
         */
        fun blit(context: GuiGraphics, texture: ResourceLocation, x: Int, y: Int, width: Int, height: Int) {
            RenderSystem.enableBlend()
            RenderSystem.defaultBlendFunc()
            context.blit(texture, x, y, 0f, 0f, width, height, width, height)
        }

        /**
         * Draws the player's inventory panel under the screen.
         *
         * @param left Screen's left.
         * @param top Screen's top.
         * @param inventoryTop Top of the panel, from the screen's top.
         * @param inventoryLeft Left of the panel, from the screen's left.
         */
        fun renderInventory(
            context: GuiGraphics, left: Int, top: Int, inventoryTop: Int = PokeBallPainterMenu.INVENTORY_TOP,
            inventoryLeft: Int = PokeBallPainterMenu.INVENTORY_LEFT
        ) {
            blit(context, INVENTORY, left + inventoryLeft, top + inventoryTop, INVENTORY_WIDTH, INVENTORY_HEIGHT)
        }

        /**
         * Draws a Minecraft button with a label.
         *
         * @param hovered Whether the mouse is over it.
         * @param enabled Whether it does something now.
         */
        fun renderButton(context: GuiGraphics, x: Int, y: Int, width: Int, height: Int, label: Component, hovered: Boolean, enabled: Boolean) {
            val sprite = when {
                !enabled -> BUTTON_DISABLED
                hovered -> BUTTON_HIGHLIGHTED
                else -> BUTTON
            }
            context.blitSprite(sprite, x, y, width, height)
            val font = Minecraft.getInstance().font
            context.drawCenteredString(font, label, x + width / 2, y + (height - font.lineHeight) / 2 + 1, if (enabled) TEXT_ON else TEXT_OFF)
        }

        /**
         * Draws a clickable sprite: a faint box behind it while hovered, dimmed while off.
         *
         * @param on Whether it's on.
         */
        fun renderToggle(context: GuiGraphics, texture: ResourceLocation, x: Int, y: Int, width: Int, height: Int, hovered: Boolean, on: Boolean) {
            if (hovered) context.fill(x - HOVER_MARGIN, y - HOVER_MARGIN, x + width + HOVER_MARGIN, y + height + HOVER_MARGIN, HOVER_COLOR)
            if (!on) context.setColor(DIMMED, DIMMED, DIMMED, 1f)
            blit(context, texture, x, y, width, height)
            context.setColor(1f, 1f, 1f, 1f)
        }

        /**
         * Plays the button click.
         */
        fun click() {
            Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f))
        }

        /**
         * Sparkle a ball sends Pokémon out with: its paint's, or its own.
         *
         * @param stack Ball.
         */
        fun sparkleOf(stack: ItemStack): String? {
            stack.get(BallPainting.PAINT)?.sparkle?.let { return it }
            return (stack.item as? PokeBallItem)?.pokeBall?.name?.path?.replace("_", "")
        }

        /**
         * Checks if the mouse is inside a box.
         */
        fun inside(mouseX: Int, mouseY: Int, x: Int, y: Int, width: Int, height: Int): Boolean =
            mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height
    }

    /**
     * Whether the model turns.
     */
    var rotating = true

    private var yaw = START_YAW
    private var lastMillis = System.currentTimeMillis()

    /**
     * Draws the 3D model of a ball in the square.
     *
     * @param left Screen's left.
     * @param top Screen's top.
     * @param stack Ball to draw, nothing when empty.
     */
    fun renderModel(context: GuiGraphics, left: Int, top: Int, stack: ItemStack) {
        renderModelAt(context, left + PREVIEW_X + PREVIEW_SIZE / 2f, top + PREVIEW_Y + PREVIEW_SIZE / 2f, BALL_SCALE, stack)
    }

    /**
     * Draws the 3D model of a ball anywhere, turning like the preview's.
     *
     * @param centerX Center of the ball on the screen.
     * @param centerY Center of the ball on the screen.
     * @param scale Size of one block, in screen pixels.
     * @param stack Ball to draw, nothing when empty.
     */
    fun renderModelAt(context: GuiGraphics, centerX: Float, centerY: Float, scale: Float, stack: ItemStack) {
        turn()
        val ball = (stack.item as? PokeBallItem)?.pokeBall ?: return
        val minecraft = Minecraft.getInstance()
        val model = minecraft.modelManager.getModel(ModelResourceLocation(ball.model3d, VARIANT))
            .takeIf { it !== minecraft.modelManager.missingModel } ?: return

        val pose = context.pose()
        pose.pushPose()
        pose.translate(centerX, centerY, MODEL_Z)
        pose.scale(scale, -scale, scale)
        pose.mulPose(Axis.XP.rotationDegrees(BALL_TILT))
        pose.mulPose(Axis.YP.rotation(yaw))
        pose.translate(BALL_CENTER_X, BALL_CENTER_Y, BALL_CENTER_Z)
        Lighting.setupFor3DItems()
        minecraft.itemRenderer.render(stack, ItemDisplayContext.NONE, false, pose, context.bufferSource(),
            LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, model)
        context.flush()
        pose.popPose()
    }

    /**
     * Draws a sparkle's send out flash in the square, frame by frame, over the sparkle screen's dark square.
     *
     * @param left Screen's left.
     * @param top Screen's top.
     * @param sparkle Sparkle to show, `null` for none.
     */
    fun renderSparkle(context: GuiGraphics, left: Int, top: Int, sparkle: PaintSparkles.Sparkle?) {
        val flash = sparkle?.flash ?: return
        val x = left + PREVIEW_X + (PREVIEW_SIZE - SPARKLE_SIZE) / 2
        val y = top + PREVIEW_Y + (PREVIEW_SIZE - SPARKLE_SIZE) / 2
        val frame = ((System.currentTimeMillis() / SPARKLE_FRAME_MILLIS) % flash.frames).toInt()
        RenderSystem.enableBlend()
        RenderSystem.defaultBlendFunc()
        context.blit(flash.texture, x, y, SPARKLE_SIZE, SPARKLE_SIZE, (frame * flash.stepX).toFloat(), (frame * flash.stepY).toFloat(),
            flash.frameWidth, flash.frameHeight, flash.width, flash.height)
    }

    /**
     * Draws the "360°" toggle and the check; the check is dimmed while there's nothing to confirm.
     *
     * @param left Screen's left.
     * @param top Screen's top.
     * @param canConfirm Whether the check does something now.
     * @param rotate Whether to draw "360°" too; the sparkle view only has the check.
     */
    fun renderButtons(context: GuiGraphics, left: Int, top: Int, mouseX: Int, mouseY: Int, canConfirm: Boolean, rotate: Boolean = true) {
        val pose = context.pose()
        pose.pushPose()
        pose.translate(0f, 0f, MODEL_Z * 2)
        if (rotate) {
            val hovered = isOverRotate(left, top, mouseX, mouseY)
            renderToggle(context, ROTATE, left + ROTATE_X, top + ROTATE_Y, ROTATE_WIDTH, ROTATE_HEIGHT, hovered, rotating)
        }
        renderToggle(context, CONFIRM, left + CONFIRM_X, top + CONFIRM_Y, CONFIRM_WIDTH, CONFIRM_HEIGHT,
            canConfirm && isOverConfirm(left, top, mouseX, mouseY), canConfirm)
        pose.popPose()
    }

    /**
     * Checks if the mouse is over the square.
     */
    fun isOverModel(left: Int, top: Int, mouseX: Int, mouseY: Int): Boolean =
        inside(mouseX, mouseY, left + PREVIEW_X, top + PREVIEW_Y, PREVIEW_SIZE, PREVIEW_SIZE)

    /**
     * Checks if the mouse is over "360°".
     */
    fun isOverRotate(left: Int, top: Int, mouseX: Int, mouseY: Int): Boolean =
        inside(mouseX, mouseY, left + ROTATE_X - HOVER_MARGIN, top + ROTATE_Y - HOVER_MARGIN, ROTATE_WIDTH + HOVER_MARGIN * 2,
            ROTATE_HEIGHT + HOVER_MARGIN * 2)

    /**
     * Checks if the mouse is over the check.
     */
    fun isOverConfirm(left: Int, top: Int, mouseX: Int, mouseY: Int): Boolean =
        inside(mouseX, mouseY, left + CONFIRM_X - HOVER_MARGIN, top + CONFIRM_Y - HOVER_MARGIN, CONFIRM_WIDTH + HOVER_MARGIN * 2,
            CONFIRM_HEIGHT + HOVER_MARGIN * 2)

    /**
     * Moves the model's turn on by the time since the last frame, while "360°" is on.
     */
    private fun turn() {
        val now = System.currentTimeMillis()
        if (rotating) yaw += (now - lastMillis) / MILLIS_PER_RADIAN
        lastMillis = now
    }
}
