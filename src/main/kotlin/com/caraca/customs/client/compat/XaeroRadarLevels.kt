package com.caraca.customs.client.compat

import com.caraca.customs.config.DynamicConfig
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.Entity
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pokémon levels over their icons on the entity radar of Xaero's Minimap, like "Lv.9". The label copies the altitude
 * one Xaero writes under the icon: same font, size and see-through black box, as far from the icon as
 * `xaeroPokemonLevelDistance` says. Turned on or off with `xaeroPokemonLevel`.
 *
 * Only reached through [com.caraca.customs.mixin.xaero.XaeroRadarLevelMixin], when Xaero's Minimap is installed.
 *
 * @author hadouz01
 * @since 1.10.6
 */
object XaeroRadarLevels {

    private const val ICON_GAP = 11.0
    private const val LABEL_HEIGHT = 10
    private const val TEXT_TOP = 8
    private const val CLOSEST_OVERLAP = 4
    private const val BOX_ALPHA = 90 / 255.0f
    private const val FULL_BRIGHT = 15728880

    /**
     * Writes the level of a Pokémon over its radar icon. Anything else, or the option off, draws nothing.
     *
     * @param entity Entity of the icon.
     * @param poseStack Pose at the icon's center.
     * @param buffers Xaero's buffers for radar labels.
     * @param boxBuilder Xaero's buffer for label boxes.
     * @param labelScale Xaero's label size.
     * @param optionalScale Icon scale where the radar is drawn.
     * @param figureScale Icon size setting.
     */
    @JvmStatic
    fun draw(
        entity: Entity?,
        poseStack: PoseStack,
        buffers: MultiBufferSource.BufferSource?,
        boxBuilder: VertexConsumer?,
        labelScale: Double,
        optionalScale: Double,
        figureScale: Double
    ) {
        if (!DynamicConfig.data.xaeroPokemonLevel || entity !is PokemonEntity || buffers == null || boxBuilder == null) return
        val text = Component.translatable("caraca_customs.xaero.level", entity.pokemon.level).string
        val font = Minecraft.getInstance().font
        val width = font.width(text)
        val scale = labelScale * max(1.0, optionalScale)
        val iconTop = (ICON_GAP * figureScale * optionalScale).roundToInt()
        val overlap = CLOSEST_OVERLAP - DynamicConfig.data.xaeroPokemonLevelDistance

        poseStack.pushPose()
        poseStack.translate(0.0, -iconTop - TEXT_TOP * scale + overlap, 0.0)
        poseStack.scale(scale.toFloat(), scale.toFloat(), 1.0f)
        val matrix = poseStack.last().pose()
        val left = (-width / 2 - 2).toFloat()
        val right = left + width + 3
        boxBuilder.addVertex(matrix, left, (LABEL_HEIGHT - 1).toFloat(), 0.0f).setColor(0.0f, 0.0f, 0.0f, BOX_ALPHA)
        boxBuilder.addVertex(matrix, right, (LABEL_HEIGHT - 1).toFloat(), 0.0f).setColor(0.0f, 0.0f, 0.0f, BOX_ALPHA)
        boxBuilder.addVertex(matrix, right, -1.0f, 0.0f).setColor(0.0f, 0.0f, 0.0f, BOX_ALPHA)
        boxBuilder.addVertex(matrix, left, -1.0f, 0.0f).setColor(0.0f, 0.0f, 0.0f, BOX_ALPHA)
        font.drawInBatch(text, (-width / 2).toFloat(), 0.0f, -1, false, matrix, buffers, Font.DisplayMode.NORMAL, 0, FULL_BRIGHT)
        poseStack.popPose()
    }
}
