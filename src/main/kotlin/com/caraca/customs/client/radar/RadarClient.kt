package com.caraca.customs.client.radar

import com.caraca.customs.network.RadarClearPayload
import com.caraca.customs.network.RadarSyncPayload
import com.caraca.customs.network.RadarTogglePayload
import com.mojang.blaze3d.vertex.PoseStack
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.client.renderer.blockentity.BeaconRenderer
import net.minecraft.resources.ResourceLocation

/**
 * Client side of the radar: which species the player tracks (for the crosshair icon of the Caracatron) and the beams
 * over the Pokémon the radar found, drawn like a beacon's.
 *
 * @author hadouz01
 * @since 1.10.11
 */
object RadarClient {

    private const val OPAQUE = 0xFF000000.toInt()
    private const val BEAM_RADIUS = 0.2f
    private const val GLOW_RADIUS = 0.25f

    private var tracked: Set<ResourceLocation> = emptySet()
    private var infinite: Set<ResourceLocation> = emptySet()
    private var beams: List<RadarSyncPayload.Beam> = emptyList()

    /**
     * Draws the beams after the entities.
     */
    fun register() {
        WorldRenderEvents.AFTER_ENTITIES.register(::render)
    }

    /**
     * Keeps what the server sent.
     *
     * @param payload Tracked and infinite species and beam positions.
     */
    fun update(payload: RadarSyncPayload) {
        tracked = payload.tracked.toSet()
        infinite = payload.infinite.toSet()
        beams = payload.beams
    }

    /**
     * Forgets everything, on disconnect.
     */
    fun clear() {
        tracked = emptySet()
        infinite = emptySet()
        beams = emptyList()
    }

    /**
     * Whether the radar is tracking a species.
     *
     * @param species Species identifier.
     */
    fun isTracking(species: ResourceLocation): Boolean = species in tracked

    /**
     * Whether the radar of a species is on infinite mode.
     *
     * @param species Species identifier.
     */
    fun isInfinite(species: ResourceLocation): Boolean = species in infinite

    /**
     * Whether the radar is tracking any species.
     */
    fun isTrackingAny(): Boolean = tracked.isNotEmpty()

    /**
     * Asks the server to turn off every radar.
     */
    fun clearAll() {
        ClientPlayNetworking.send(RadarClearPayload)
    }

    /**
     * Asks the server to track or stop tracking a species.
     *
     * @param species Species identifier.
     */
    fun toggle(species: ResourceLocation) {
        ClientPlayNetworking.send(RadarTogglePayload(species))
    }

    private fun render(context: WorldRenderContext) {
        if (beams.isEmpty()) return
        val level = context.world() ?: return
        val consumers = context.consumers() ?: return
        val camera = context.camera().position
        val partialTick = context.tickCounter().getGameTimeDeltaPartialTick(false)
        for (beam in beams) {
            val pose: PoseStack = context.matrixStack() ?: return
            pose.pushPose()
            pose.translate(beam.pos.x - camera.x, beam.pos.y - camera.y, beam.pos.z - camera.z)
            BeaconRenderer.renderBeaconBeam(
                pose, consumers, BeaconRenderer.BEAM_LOCATION, partialTick, 1.0f, level.gameTime,
                0, (level.maxBuildHeight - beam.pos.y).toInt(), beam.color or OPAQUE, BEAM_RADIUS, GLOW_RADIUS
            )
            pose.popPose()
        }
    }
}
