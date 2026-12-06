package com.caraca.customs.client.spawnalert

import com.caraca.customs.network.SpawnBeamPayload
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import com.mojang.math.Axis
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.phys.Vec3

/**
 * Draws the beams over the Pokémon highlighted from a spawn alert, in the world render pass right after the entities.
 * Same look as a raid crystal's: a flat column that always faces the camera, with a wider glow at its foot.
 *
 * @author hadouz01
 * @since 1.10.11
 */
object SpawnBeamClient {

    private val BEAM = ResourceLocation.fromNamespaceAndPath("caraca_customs", "textures/entity/spawn_beam.png")
    private val GLOW = ResourceLocation.fromNamespaceAndPath("caraca_customs", "textures/entity/spawn_beam_glow.png")
    private const val RED = 0xFF
    private const val GREEN = 0x55
    private const val BLUE = 0xFF
    private const val ALPHA = 110
    private const val BEAM_RADIUS = 0.5f
    private const val GLOW_RADIUS = 1.0f
    private const val GLOW_HEIGHT = 5.0f
    private const val FOOT_OFFSET = 0.15
    private const val FULL_LIGHT = 15728880

    private var positions: List<Vec3> = emptyList()

    /**
     * Draws the beams after the entities.
     */
    fun register() {
        WorldRenderEvents.AFTER_ENTITIES.register(::render)
    }

    /**
     * Keeps what the server sent.
     *
     * @param payload Beam positions.
     */
    fun update(payload: SpawnBeamPayload) {
        positions = payload.positions
    }

    /**
     * Forgets the beams, on disconnect.
     */
    fun clear() {
        positions = emptyList()
    }

    private fun render(context: WorldRenderContext) {
        if (positions.isEmpty()) return
        val level = context.world() ?: return
        val consumers = context.consumers() ?: return
        val pose = context.matrixStack() ?: return
        val camera = context.camera()
        val cameraPos = camera.position
        for (position in positions.sortedByDescending { it.distanceToSqr(cameraPos) }) {
            pose.pushPose()
            pose.translate(position.x - cameraPos.x, position.y - cameraPos.y + FOOT_OFFSET, position.z - cameraPos.z)
            pose.mulPose(Axis.YP.rotationDegrees(180f - camera.yRot))
            val height = (level.maxBuildHeight - position.y).toFloat()
            quad(pose, consumers.getBuffer(RenderType.beaconBeam(BEAM, true)), BEAM_RADIUS, height)
            quad(pose, consumers.getBuffer(RenderType.beaconBeam(GLOW, true)), GLOW_RADIUS, GLOW_HEIGHT)
            pose.popPose()
        }
    }

    private fun quad(pose: PoseStack, consumer: VertexConsumer, radius: Float, height: Float) {
        val last = pose.last()
        vertex(last, consumer, -radius, 0f, 0f, 1f)
        vertex(last, consumer, radius, 0f, 1f, 1f)
        vertex(last, consumer, radius, height, 1f, 0f)
        vertex(last, consumer, -radius, height, 0f, 0f)
    }

    private fun vertex(pose: PoseStack.Pose, consumer: VertexConsumer, x: Float, y: Float, u: Float, v: Float) {
        consumer.addVertex(pose, x, y, 0f).setColor(RED, GREEN, BLUE, ALPHA).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(FULL_LIGHT).setNormal(pose, 0f, 1f, 0f)
    }
}
