package com.caraca.customs.chatter.client

import com.caraca.customs.chatter.ChatterBubblePayload
import com.caraca.customs.config.DynamicConfig
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.Util
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.renderer.LightTexture
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.util.FormattedCharSequence
import org.joml.Matrix4f

/**
 * Speech bubbles over talking Pokémon: a dark gray box with a faint light border, the same text as the chat line and a
 * little pointer under it, facing the camera at half the text size of a vanilla name tag, shown for
 * [com.caraca.customs.config.ConfigData.chatterBubbleSeconds]. A Pokémon that talks again replaces its bubble.
 *
 * @author hadouz01
 * @since 1.8.0
 */
object ChatterBubbles {

    private const val MAX_WIDTH = 170
    private const val PADDING = 3
    private const val POINTER = 4
    private const val SCALE = 0.0125f
    private const val HEIGHT_ABOVE = 0.55
    private const val MAX_DISTANCE = 40.0
    private const val BACKGROUND = 0xB02A2D31.toInt()
    private const val OUTLINE = 0x50FFFFFF
    private const val TEXT_COLOR = 0xFFFFFFFF.toInt()
    private const val MILLIS_PER_SECOND = 1000L

    private data class Bubble(val lines: List<FormattedCharSequence>, val width: Int, val until: Long)

    private val bubbles = HashMap<Int, Bubble>()

    /**
     * Starts listening to bubbles from the server and drawing them after the entities.
     */
    fun register() {
        ClientPlayNetworking.registerGlobalReceiver(ChatterBubblePayload.TYPE) { payload, context ->
            context.client().execute { show(payload) }
        }
        WorldRenderEvents.AFTER_ENTITIES.register(::render)
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ -> bubbles.clear() }
    }

    private fun show(payload: ChatterBubblePayload) {
        val font = Minecraft.getInstance().font
        val lines = font.split(payload.message, MAX_WIDTH)
        if (lines.isEmpty()) return
        val until = Util.getMillis() + DynamicConfig.data.chatterBubbleSeconds * MILLIS_PER_SECOND
        bubbles[payload.entityId] = Bubble(lines, lines.maxOf(font::width), until)
    }

    private fun render(context: WorldRenderContext) {
        if (bubbles.isEmpty()) return
        val minecraft = Minecraft.getInstance()
        val level = minecraft.level ?: return
        val pose = context.matrixStack() ?: return
        val now = Util.getMillis()
        bubbles.entries.removeIf { (id, bubble) -> bubble.until <= now || level.getEntity(id) == null }

        val camera = context.camera().position
        val partialTick = context.tickCounter().getGameTimeDeltaPartialTick(true)
        val buffers = minecraft.renderBuffers().bufferSource()
        bubbles.forEach { (id, bubble) ->
            val entity = level.getEntity(id) ?: return@forEach
            val position = entity.getPosition(partialTick).add(0.0, entity.bbHeight + HEIGHT_ABOVE, 0.0)
            if (position.distanceToSqr(camera) > MAX_DISTANCE * MAX_DISTANCE) return@forEach
            pose.pushPose()
            pose.translate(position.x - camera.x, position.y - camera.y, position.z - camera.z)
            pose.mulPose(context.camera().rotation())
            pose.scale(SCALE, -SCALE, SCALE)
            draw(pose, buffers, minecraft.font, bubble)
            pose.popPose()
        }
        buffers.endBatch()
    }

    /**
     * Draws a bubble with its pointer's tip at the pose's origin and the box above it.
     */
    private fun draw(pose: PoseStack, buffers: MultiBufferSource, font: Font, bubble: Bubble) {
        val matrix = pose.last().pose()
        val bottom = -POINTER.toFloat()
        val top = bottom - bubble.lines.size * font.lineHeight - PADDING * 2 + 1
        val left = -bubble.width / 2f - PADDING
        val right = bubble.width / 2f + PADDING

        val background = buffers.getBuffer(RenderType.textBackground())
        quad(background, matrix, left, top, right, bottom, BACKGROUND)
        triangle(background, matrix, -POINTER.toFloat(), bottom, POINTER.toFloat(), bottom, 0f, 0f)
        quad(background, matrix, left - 1, top - 1, right + 1, top, OUTLINE)
        quad(background, matrix, left - 1, bottom, right + 1, bottom + 1, OUTLINE)
        quad(background, matrix, left - 1, top, left, bottom, OUTLINE)
        quad(background, matrix, right, top, right + 1, bottom, OUTLINE)

        bubble.lines.forEachIndexed { index, line ->
            val y = top + PADDING + index * font.lineHeight
            font.drawInBatch(line, -bubble.width / 2f, y, TEXT_COLOR, false, matrix, buffers, Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT)
        }
    }

    private fun quad(consumer: VertexConsumer, matrix: Matrix4f, left: Float, top: Float, right: Float, bottom: Float, color: Int) {
        shape(consumer, matrix, floatArrayOf(left, top, left, bottom, right, bottom, right, top), color)
    }

    private fun triangle(consumer: VertexConsumer, matrix: Matrix4f, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
        shape(consumer, matrix, floatArrayOf(x1, y1, x3, y3, x2, y2, x2, y2), BACKGROUND)
    }

    /**
     * Adds a four point shape facing both ways, so it shows whatever the culling of the render type.
     */
    private fun shape(consumer: VertexConsumer, matrix: Matrix4f, points: FloatArray, color: Int) {
        val order = intArrayOf(0, 1, 2, 3, 3, 2, 1, 0)
        order.forEach { index ->
            consumer.addVertex(matrix, points[index * 2], points[index * 2 + 1], 0f).setColor(color).setLight(LightTexture.FULL_BRIGHT)
        }
    }
}
