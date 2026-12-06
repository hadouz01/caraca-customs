package com.caraca.customs.client.gui.caracatron

import com.cobblemon.mod.common.api.berry.Berry
import com.cobblemon.mod.common.block.BerryBlock
import com.cobblemon.mod.common.client.render.atlas.CobblemonAtlases
import com.cobblemon.mod.common.client.render.models.blockbench.repository.BerryModelRepository
import com.cobblemon.mod.common.client.render.models.blockbench.setPosition
import com.cobblemon.mod.common.util.math.geometry.Axis
import com.mojang.blaze3d.platform.Lighting
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil
import net.minecraft.client.model.geom.ModelPart
import net.minecraft.client.renderer.LightTexture
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.BlockItem
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.BushBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.IntegerProperty
import com.mojang.math.Axis as RotationAxis
import org.joml.Vector3f
import kotlin.math.ceil

/**
 * Growth stages of a plant planted on the ground (crops, bushes, Cobblemon's berries), drawn side by side on the materials
 * page, one block model per age over a faint square.
 *
 * Every square of a plant is as big as its biggest stage, so the plant visibly grows from one square to the next, and
 * berries get their fruits and flowers too. Hovering a stage shows it bigger in a tooltip.
 *
 * @property states One block state per stage, youngest first.
 *
 * @author hadouz01
 * @since 1.7.7
 */
class CaracatronGrowthStages(val states: List<BlockState>) {

    /**
     * Space taken by every stage of the plant together, in block units.
     */
    private val bounds: Projection by lazy { unionOf(states) }

    private val scale: Float by lazy {
        val fit = minOf((CELL - CELL_PADDING * 2) / bounds.width, MAX_ICON_SCALE)
        if (bounds.height * fit + CELL_PADDING * 2 > MAX_CELL_HEIGHT) (MAX_CELL_HEIGHT - CELL_PADDING * 2) / bounds.height else fit
    }

    private val cellHeight: Int by lazy { ceil(bounds.height * scale).toInt() + CELL_PADDING * 2 }

    /**
     * Height of the stages, in font units.
     */
    val heightUnits: Int get() = rows * (cellHeight + GAP) - GAP

    private val perRow: Int get() = (PANEL_UNITS + GAP) / STEP

    private val rows: Int get() = (states.size + perRow - 1) / perRow

    /**
     * Draws every stage, centered on the panel, in the panel's scaled space.
     *
     * @param context Current GUI graphics.
     * @param top Top of the stages, in font units.
     * @param background ARGB color of the squares behind the models.
     */
    fun render(context: GuiGraphics, top: Int, background: Int) {
        states.forEachIndexed { index, state ->
            val x = cellX(index)
            val y = top + cellY(index)
            context.fill(x, y, x + CELL, y + cellHeight, background)
            val centerX = x + CELL / 2.0f - scale * (bounds.minX + bounds.maxX) / 2.0f
            renderModel(context, state, centerX, y + CELL_PADDING - scale * bounds.minY, scale, MODEL_Z)
        }
    }

    /**
     * Finds the stage under a point of the panel.
     *
     * @param x Point x, in font units from the panel's left edge.
     * @param y Point y, in font units from the top of the stages.
     * @return The stage's block state, or `null` when the point isn't over a square.
     */
    fun stateAt(x: Float, y: Float): BlockState? {
        return states.indices.firstOrNull { index ->
            x >= cellX(index) && x < cellX(index) + CELL && y >= cellY(index) && y < cellY(index) + cellHeight
        }?.let(states::get)
    }

    /**
     * Draws a stage bigger, in a tooltip box next to the mouse, kept inside the screen. The box is sized for the plant's
     * biggest stage, up to [PREVIEW_WIDTH] by [PREVIEW_HEIGHT], so every stage shows in the same box, on the same ground
     * line and at the same scale.
     *
     * @param context Current GUI graphics.
     * @param state Stage to show.
     * @param mouseX Mouse x on the screen.
     * @param mouseY Mouse y on the screen.
     * @param screenWidth Screen width.
     * @param screenHeight Screen height.
     */
    fun renderPreview(context: GuiGraphics, state: BlockState, mouseX: Int, mouseY: Int, screenWidth: Int, screenHeight: Int) {
        val maxHeight = PREVIEW_HEIGHT.coerceAtMost(screenHeight - PREVIEW_MARGIN * 2)
        renderFittedPreview(context, state, bounds, PREVIEW_WIDTH, maxHeight, mouseX, mouseY, screenWidth, screenHeight)
    }

    private fun cellX(index: Int): Int {
        val row = index / perRow
        val inRow = minOf(perRow, states.size - row * perRow)
        val left = (PANEL_UNITS - (inRow * STEP - GAP)) / 2
        return left + index % perRow * STEP
    }

    private fun cellY(index: Int): Int = index / perRow * (cellHeight + GAP)

    companion object {
        /**
         * Size of a stage's square, in font units.
         */
        const val CELL = 28

        private const val STEP = 32
        private const val GAP = STEP - CELL
        private const val PANEL_UNITS = 252

        /**
         * Room left around the models in a stage square, and the tallest a square gets, in font units.
         */
        private const val CELL_PADDING = 2
        private const val MAX_CELL_HEIGHT = 48.0f
        private const val MODEL_Z = 150.0f
        private const val TILT = 30.0f
        private const val TURN = 225.0f
        private const val AGE = "age"
        private const val PREVIEW_WIDTH = 125
        private const val PREVIEW_HEIGHT = 175
        private const val PREVIEW_PADDING = 4
        private const val BLOCK_PREVIEW_SIZE = 48

        /**
         * Biggest scale of a block icon, so tiny models don't blow up, and its tallest height, in font units.
         */
        private const val MAX_ICON_SCALE = 32.0f
        private const val MAX_ICON_HEIGHT = 40.0f

        private val CUBE_CORNERS = listOf(0.0f, 1.0f).flatMap { x ->
            listOf(0.0f, 1.0f).flatMap { y -> listOf(0.0f, 1.0f).map { z -> Vector3f(x, y, z) } }
        }
        private const val PREVIEW_OFFSET = 12
        private const val PREVIEW_MARGIN = 4
        private const val TOOLTIP_Z = 400
        private const val PREVIEW_Z = 600.0f

        /**
         * Draws a block like an item icon, the same way as the stages, berry fruits and flowers included. Its model is
         * measured ([projectionOf]) and fitted to the column's width, then centered on the area's height.
         *
         * @param context Current GUI graphics.
         * @param state Block state to draw.
         * @param x Left edge of the icon column, in the current pose's units.
         * @param top Top edge of the icon's area.
         * @param width Width of the icon column.
         * @param area Height of the icon's area, at least [iconHeight].
         */
        fun renderIcon(context: GuiGraphics, state: BlockState, x: Int, top: Int, width: Int, area: Int) {
            val projection = projectionOf(state)
            val scale = iconScale(projection, width)
            val iconTop = top + (area - projection.height * scale) / 2.0f
            val centerX = x + width / 2.0f - scale * (projection.minX + projection.maxX) / 2.0f
            renderModel(context, state, centerX, iconTop - scale * projection.minY, scale, MODEL_Z)
        }

        /**
         * Draws several blocks stacked at one spot as a single icon fitted to a square, the same way as [renderIcon], like
         * Cobblemon's campfire with a pot on it.
         *
         * @param context Current GUI graphics.
         * @param parts Block states and how high each one sits, in blocks.
         * @param x Left edge of the square.
         * @param top Top edge of the square.
         * @param size Side of the square.
         * @param z Depth to draw at.
         */
        fun renderStacked(context: GuiGraphics, parts: List<Pair<BlockState, Float>>, x: Int, top: Int, size: Int, z: Float) {
            val measure = PoseStack()
            turn(measure, 1.0f)
            val recorder = BoundsRecorder()
            drawParts(measure, recorder, parts)
            val projection = Projection(recorder.minX, recorder.maxX, recorder.minY, recorder.maxY)
            val scale = minOf(size / projection.width, size / projection.height)
            val centerX = x + size / 2.0f - scale * (projection.minX + projection.maxX) / 2.0f
            val baseY = top + (size - projection.height * scale) / 2.0f - scale * projection.minY

            val pose = context.pose()
            pose.pushPose()
            pose.translate(centerX, baseY, z)
            turn(pose, scale)
            Lighting.setupFor3DItems()
            drawParts(pose, context.bufferSource(), parts)
            context.flush()
            pose.popPose()
        }

        private fun drawParts(pose: PoseStack, buffers: MultiBufferSource, parts: List<Pair<BlockState, Float>>) {
            parts.forEach { (state, height) ->
                pose.pushPose()
                pose.translate(0.0f, height, 0.0f)
                drawModel(pose, buffers, state)
                pose.popPose()
            }
        }

        /**
         * Gets the height a block icon takes once fitted to a width ([renderIcon]).
         *
         * @param state Block state to draw.
         * @param width Width of the icon column.
         * @return The height, in the same units, rounded up.
         */
        fun iconHeight(state: BlockState, width: Int): Int {
            val projection = projectionOf(state)
            return ceil(projection.height * iconScale(projection, width)).toInt()
        }

        /**
         * Forgets the measured block models, so models changed by a resource pack are measured again.
         */
        fun clear() {
            projections.clear()
        }

        /**
         * Scale fitting a block's model to a width, without growing tiny models past [MAX_ICON_SCALE] or letting tall ones
         * pass [MAX_ICON_HEIGHT].
         */
        private fun iconScale(projection: Projection, width: Int): Float {
            val scale = minOf(width / projection.width, MAX_ICON_SCALE)
            return if (projection.height * scale > MAX_ICON_HEIGHT) MAX_ICON_HEIGHT / projection.height else scale
        }

        /**
         * Draws a block bigger, in a tooltip box next to the mouse, up to [BLOCK_PREVIEW_SIZE] on each side. The box is
         * sized for the biggest growth stage of the block's plant, so it's the same for every stage.
         *
         * @param context Current GUI graphics.
         * @param state Block state to show.
         * @param mouseX Mouse x on the screen.
         * @param mouseY Mouse y on the screen.
         * @param screenWidth Screen width.
         * @param screenHeight Screen height.
         */
        fun renderBlockPreview(context: GuiGraphics, state: BlockState, mouseX: Int, mouseY: Int, screenWidth: Int, screenHeight: Int) {
            val bounds = unionOf(plantStatesOf(state))
            renderFittedPreview(context, state, bounds, BLOCK_PREVIEW_SIZE, BLOCK_PREVIEW_SIZE, mouseX, mouseY, screenWidth, screenHeight)
        }

        /**
         * Draws a block in a tooltip box fitted to a space, at most a set size: the space is scaled to fit with
         * [PREVIEW_PADDING] around it, the box shrinks to its shape, and the block sits on the space's ground line.
         *
         * @param bounds Space to fit, in block units, the block's own or its whole plant's.
         */
        private fun renderFittedPreview(
            context: GuiGraphics,
            state: BlockState,
            bounds: Projection,
            maxWidth: Int,
            maxHeight: Int,
            mouseX: Int,
            mouseY: Int,
            screenWidth: Int,
            screenHeight: Int
        ) {
            val scale = minOf((maxWidth - PREVIEW_PADDING * 2) / bounds.width, (maxHeight - PREVIEW_PADDING * 2) / bounds.height)
            val width = ceil(bounds.width * scale).toInt() + PREVIEW_PADDING * 2
            val height = ceil(bounds.height * scale).toInt() + PREVIEW_PADDING * 2
            val centerX = width / 2.0f - scale * (bounds.minX + bounds.maxX) / 2.0f
            val baseY = PREVIEW_PADDING - scale * bounds.minY
            renderPreviewBox(context, state, mouseX, mouseY, screenWidth, screenHeight, width, height, scale, centerX, baseY)
        }

        /**
         * Every age of a block's plant, the other properties kept, or the block alone when it doesn't grow.
         */
        private fun plantStatesOf(state: BlockState): List<BlockState> {
            val age = state.block.stateDefinition.properties.firstOrNull { it.name == AGE } as? IntegerProperty ?: return listOf(state)
            return age.possibleValues.sorted().map { state.setValue(age, it) }
        }

        /**
         * Space taken by several block states drawn at the same spot, in block units.
         */
        private fun unionOf(states: List<BlockState>): Projection {
            val projections = states.map(::projectionOf)
            return Projection(
                projections.minOf { it.minX },
                projections.maxOf { it.maxX },
                projections.minOf { it.minY },
                projections.maxOf { it.maxY }
            )
        }

        /**
         * Draws a tooltip box next to the mouse, kept inside the screen, with a block in it; anything past the box is cut
         * at its edges.
         *
         * @param centerX Block's center, from the box's left edge.
         * @param baseY Block's base point, from the box's top edge.
         */
        private fun renderPreviewBox(
            context: GuiGraphics,
            state: BlockState,
            mouseX: Int,
            mouseY: Int,
            screenWidth: Int,
            screenHeight: Int,
            width: Int,
            height: Int,
            scale: Float,
            centerX: Float,
            baseY: Float
        ) {
            val x = (mouseX + PREVIEW_OFFSET).takeIf { it + width + PREVIEW_MARGIN <= screenWidth } ?: (mouseX - PREVIEW_OFFSET - width)
            val y = (mouseY - PREVIEW_OFFSET).coerceIn(PREVIEW_MARGIN, screenHeight - height - PREVIEW_MARGIN)

            TooltipRenderUtil.renderTooltipBackground(context, x, y, width, height, TOOLTIP_Z)
            context.enableScissor(x, y, x + width, y + height)
            renderModel(context, state, x + centerX, y + baseY, scale, PREVIEW_Z)
            context.disableScissor()
        }

        /**
         * Where a block's model reaches once turned and tilted like on the panel, in block units on the screen (y going
         * down), from the point it's drawn around.
         */
        private class Projection(val minX: Float, val maxX: Float, val minY: Float, val maxY: Float) {
            val width: Float get() = maxX - minX
            val height: Float get() = maxY - minY
        }

        private val projections = HashMap<BlockState, Projection>()

        /**
         * Measures a block by drawing it, berry fruits and flowers included, into [BoundsRecorder] at scale 1, so the
         * space found is always the space it's drawn in, and the transparent part of its texture box doesn't count. A
         * block that draws nothing counts as a whole block.
         */
        private fun projectionOf(state: BlockState): Projection = projections.getOrPut(state) {
            val pose = PoseStack()
            turn(pose, 1.0f)
            val recorder = BoundsRecorder()
            drawModel(pose, recorder, state)
            if (recorder.isEmpty) CUBE_CORNERS.forEach { recorder.record(pose.last().pose().transformPosition(Vector3f(it))) }
            Projection(recorder.minX, recorder.maxX, recorder.minY, recorder.maxY)
        }

        private fun renderModel(context: GuiGraphics, state: BlockState, centerX: Float, baseY: Float, scale: Float, z: Float) {
            val pose = context.pose()
            pose.pushPose()
            pose.translate(centerX, baseY, z)
            turn(pose, scale)

            Lighting.setupFor3DItems()
            drawModel(pose, context.bufferSource(), state)
            context.flush()
            pose.popPose()
        }

        /**
         * Scales a pose for the GUI (y going down) and turns and tilts it like the inventory's block items, around the
         * block's bottom center.
         */
        private fun turn(pose: PoseStack, scale: Float) {
            pose.scale(scale, -scale, scale)
            pose.mulPose(RotationAxis.XP.rotationDegrees(TILT))
            pose.mulPose(RotationAxis.YP.rotationDegrees(TURN))
            pose.translate(-0.5f, 0.0f, -0.5f)
        }

        /**
         * Draws a block's model and, for berries, the fruits and flowers Cobblemon's renderer adds to it.
         */
        private fun drawModel(pose: PoseStack, buffers: MultiBufferSource, state: BlockState) {
            Minecraft.getInstance().blockRenderer.renderSingleBlock(state, pose, buffers, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY)
            (state.block as? BerryBlock)?.berry()?.let { renderBerryParts(it, state.getValue(BerryBlock.AGE), pose, buffers) }
        }

        /**
         * Takes the vertices of a model drawn into it and keeps how far they reach on the screen, drawing nothing.
         */
        private class BoundsRecorder : MultiBufferSource, VertexConsumer {
            var minX = Float.MAX_VALUE
            var maxX = -Float.MAX_VALUE
            var minY = Float.MAX_VALUE
            var maxY = -Float.MAX_VALUE
            val isEmpty: Boolean get() = minX > maxX

            fun record(position: Vector3f) {
                addVertex(position.x, position.y, position.z)
            }

            override fun getBuffer(renderType: RenderType): VertexConsumer = this

            override fun addVertex(x: Float, y: Float, z: Float): VertexConsumer {
                minX = minOf(minX, x)
                maxX = maxOf(maxX, x)
                minY = minOf(minY, y)
                maxY = maxOf(maxY, y)
                return this
            }

            override fun setColor(red: Int, green: Int, blue: Int, alpha: Int): VertexConsumer = this
            override fun setUv(u: Float, v: Float): VertexConsumer = this
            override fun setUv1(u: Int, v: Int): VertexConsumer = this
            override fun setUv2(u: Int, v: Int): VertexConsumer = this
            override fun setNormal(x: Float, y: Float, z: Float): VertexConsumer = this
        }

        /**
         * Draws what Cobblemon's berry renderer adds to the block model: the sprouting fruit at the first stage, flowers and
         * fruits on every growth point at the last two.
         */
        private fun renderBerryParts(berry: Berry, age: Int, pose: PoseStack, buffers: MultiBufferSource) {
            val buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(CobblemonAtlases.BERRY_SPRITE_ATLAS.textureAtlas.location()))
            forEachBerryPart(berry, age) { model -> model.render(pose, buffer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY) }
        }

        /**
         * Places each fruit or flower Cobblemon's berry renderer adds at an age, the same way for drawing and measuring.
         *
         * @param action Called with each part, already placed.
         */
        private fun forEachBerryPart(berry: Berry, age: Int, action: (ModelPart) -> Unit) {
            when {
                age == 0 -> {
                    val model = BerryModelRepository.modelOf(berry.fruitModelIdentifier) ?: return
                    val positioning = berry.stageOnePositioning
                    place(model, positioning.position.x, positioning.position.y, positioning.position.z, positioning.rotation.x, positioning.rotation.y, positioning.rotation.z)
                    action(model)
                }
                age > BerryBlock.MATURE_AGE -> {
                    val identifier = if (age == BerryBlock.FLOWER_AGE) berry.flowerModelIdentifier else berry.fruitModelIdentifier
                    val model = BerryModelRepository.modelOf(identifier) ?: return
                    berry.growthPoints.forEach { point ->
                        place(model, point.position.x, point.position.y, point.position.z, point.rotation.x, point.rotation.y, point.rotation.z)
                        action(model)
                    }
                }
            }
        }

        private fun place(model: ModelPart, x: Double, y: Double, z: Double, rotX: Double, rotY: Double, rotZ: Double) {
            model.setRotation(Math.toRadians(180.0 - rotX).toFloat(), Math.toRadians(180.0 + rotY).toFloat(), Math.toRadians(rotZ).toFloat())
            model.setPosition(Axis.X_AXIS.ordinal, x.toFloat())
            model.setPosition(Axis.Y_AXIS.ordinal, y.toFloat())
            model.setPosition(Axis.Z_AXIS.ordinal, z.toFloat())
        }

        /**
         * Finds the growth stages of an item: the plant it places, or the first plant among the blocks dropping it. Only
         * plants planted on the ground with an age count (crops, bushes and berries).
         *
         * @param item Item shown on the materials page.
         * @param blocks Blocks that are, or drop, the item.
         * @return The stages, or `null` when the item isn't a plant.
         */
        fun of(item: ResourceLocation, blocks: List<ResourceLocation>): CaracatronGrowthStages? {
            val own = (BuiltInRegistries.ITEM.get(item) as? BlockItem)?.block
            val candidates = listOfNotNull(own) + blocks.map(BuiltInRegistries.BLOCK::get)
            return candidates.firstNotNullOfOrNull(::stagesOf)
        }

        private fun stagesOf(block: Block): CaracatronGrowthStages? {
            if (block !is BushBlock && block !is BerryBlock) return null
            val age = block.stateDefinition.properties.firstOrNull { it.name == AGE } as? IntegerProperty ?: return null
            val states = age.possibleValues.sorted().map { block.defaultBlockState().setValue(age, it) }
            return if (states.size > 1) CaracatronGrowthStages(states) else null
        }
    }
}
