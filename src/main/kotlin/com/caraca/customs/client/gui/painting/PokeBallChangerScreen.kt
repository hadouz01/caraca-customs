package com.caraca.customs.client.gui.painting

import com.caraca.CaracaCustoms
import com.caraca.customs.network.PokeBallChangePayload
import com.caraca.customs.network.PokeBallChangerTargetsPayload
import com.caraca.customs.painting.BallPaint
import com.caraca.customs.painting.BallPainting
import com.caraca.customs.painting.PokeBallChangerMenu
import com.cobblemon.mod.common.api.pokeball.PokeBalls
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies
import com.cobblemon.mod.common.client.CobblemonResources
import com.cobblemon.mod.common.client.gui.drawProfilePokemon
import com.cobblemon.mod.common.client.gui.pc.FilterWidget
import com.cobblemon.mod.common.client.render.drawScaledText
import com.cobblemon.mod.common.client.render.gui.PCBoxWallpaperRepository
import com.cobblemon.mod.common.client.render.models.blockbench.FloatingState
import com.cobblemon.mod.common.item.PokeBallItem
import com.cobblemon.mod.common.pokemon.RenderablePokemon
import com.cobblemon.mod.common.util.cobblemonResource
import com.cobblemon.mod.common.util.math.fromEulerXYZDegrees
import com.mojang.blaze3d.systems.RenderSystem
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.item.ItemStack
import org.joml.Quaternionf
import org.joml.Vector3f
import org.lwjgl.glfw.GLFW
import java.util.UUID

/**
 * Screen of the Poké Ball Changer, after `example_changer.png`: on the left the player's PC as Cobblemon draws it (the
 * box with its arrows and filter, and the party panel), where a Pokémon is picked by clicking it; on the right the new
 * ball turning in the square, the check that confirms, the Pokémon's ball now, the slot for the new one and the
 * player's inventory. The PC part uses Cobblemon's own textures; the changer panel is always
 * Cerulean, whatever the player's Caracatron color.
 *
 * @param menu The changer's menu.
 * @param inventory Player's inventory.
 * @param title Screen title.
 *
 * @author hadouz01
 * @since 1.9.0
 */
class PokeBallChangerScreen(menu: PokeBallChangerMenu, inventory: Inventory, title: Component) :
    AbstractContainerScreen<PokeBallChangerMenu>(menu, inventory, title) {

    companion object {
        private val PANEL = CaracaCustoms.id("textures/gui/poke_ball_changer/changer.png")
        private val PC_BASE = cobblemonResource("textures/gui/pc/pc_base.png")
        private val SPACER_TOP = cobblemonResource("textures/gui/pc/pc_spacer_top.png")
        private val SPACER_BOTTOM = cobblemonResource("textures/gui/pc/pc_spacer_bottom.png")
        private val SPACER_RIGHT = cobblemonResource("textures/gui/pc/pc_spacer_right.png")
        private val PARTY_PANEL = cobblemonResource("textures/gui/pc/party_panel.png")
        private val SCREEN_GRID = cobblemonResource("textures/gui/pc/pc_screen_grid.png")
        private val SCREEN_OVERLAY = cobblemonResource("textures/gui/pc/pc_screen_overlay.png")
        private val ARROW_NEXT = cobblemonResource("textures/gui/pc/pc_arrow_next.png")
        private val ARROW_PREVIOUS = cobblemonResource("textures/gui/pc/pc_arrow_previous.png")
        private val POINTER = cobblemonResource("textures/gui/pc/pc_pointer.png")
        private val GENDER_MALE = cobblemonResource("textures/gui/pc/gender_icon_male.png")
        private val GENDER_FEMALE = cobblemonResource("textures/gui/pc/gender_icon_female.png")

        /**
         * Left of Cobblemon's PC base drawn here; every PC position below is Cobblemon's minus this.
         */
        private const val PC_CROP = 76
        private const val PC_WIDTH = 273
        private const val PC_TEXTURE_WIDTH = 349
        private const val PC_HEIGHT = 205
        private const val STORAGE_X = 9
        private const val STORAGE_Y = 27
        private const val STORAGE_WIDTH = 174
        private const val STORAGE_HEIGHT = 155
        private const val GRID_X = 16
        private const val GRID_Y = 38
        private const val GRID_WIDTH = 160
        private const val GRID_HEIGHT = 133
        private const val SLOT_SIZE = 25
        private const val SLOT_STEP = 27
        private const val BOX_COLUMNS = 6
        private const val BOX_ROWS = 5
        private const val PARTY_PANEL_X = 191
        private const val PARTY_PANEL_Y = 8
        private const val PARTY_PANEL_WIDTH = 82
        private const val PARTY_PANEL_HEIGHT = 169
        private const val PARTY_LABEL_X = 222.0
        private const val PARTY_LABEL_Y = 11.5
        private const val PARTY_X = 202
        private const val PARTY_Y = 35
        private const val PARTY_STEP = 31
        private const val PARTY_ODD_DROP = 8
        private const val ARROW_PREVIOUS_X = 41
        private const val ARROW_NEXT_X = 144
        private const val ARROW_Y = 16
        private const val ARROW_TEXTURE = 14
        private const val BOX_TITLE_X = 96.0
        private const val BOX_TITLE_Y = 15.0
        private const val FILTER_X = 50
        private const val FILTER_Y = 183
        private const val SPACER_X = 10.5f
        private const val SPACER_TOP_Y = 13f
        private const val SPACER_BOTTOM_Y = 189f
        private const val SPACER_WIDTH = 342
        private const val SPACER_HEIGHT = 14
        private const val SPACER_RIGHT_X = 199.5f
        private const val SPACER_RIGHT_Y = 184f
        private const val SPACER_RIGHT_WIDTH = 64
        private const val SPACER_RIGHT_HEIGHT = 24
        private const val HALF = 0.5f

        private const val PANEL_WIDTH = 81
        private const val PANEL_HEIGHT = 91
        private const val BALL_X = 40f
        private const val BALL_Y = 33f
        private const val BALL_SCALE = 55f
        private const val CHECK_X = 60
        private const val CHECK_Y = 47
        private const val CURRENT_X = 13
        private const val CURRENT_Y = 67
        private const val ITEM_SIZE = 16

        private const val MODEL_SCALE = 2.5f
        private const val MODEL_SIZE = 4.5f
        private val MODEL_ROTATION = Vector3f(13f, 35f, 0f)
        private const val GENDER_X = 21
        private const val GENDER_WIDTH = 6
        private const val GENDER_HEIGHT = 8
        private const val POINTER_WIDTH = 11
        private const val POINTER_HEIGHT = 8
        private const val SELECTED_COLOR = 0xFFFFE14A.toInt()
        private const val HOVER_COLOR = 0x40FFFFFF
        private const val OVERLAY_Z = 100f
        private const val PARTY_BOX = -1
        private const val PARTY_SIZE = 6
    }

    /**
     * One slot shown: where it is and the Pokémon in it.
     */
    private data class Spot(val x: Int, val y: Int, val target: PokeBallChangerTargetsPayload.Target?)

    private val preview = PaintingPreview()
    private var targets: List<PokeBallChangerTargetsPayload.Target> = emptyList()
    private var boxes = 1
    private var box = 0
    private var selected: UUID? = null
    private lateinit var filter: FilterWidget

    init {
        imageWidth = PokeBallChangerMenu.SCREEN_WIDTH
        imageHeight = PokeBallChangerMenu.SCREEN_HEIGHT
    }

    override fun init() {
        super.init()
        filter = FilterWidget(leftPos + FILTER_X, topPos + FILTER_Y, update = {})
        addRenderableWidget(filter)
    }

    /**
     * Takes the server's list, keeping the picked Pokémon picked.
     *
     * @param received Pokémon that can be changed.
     * @param boxCount Number of boxes in the PC.
     */
    fun receive(received: List<PokeBallChangerTargetsPayload.Target>, boxCount: Int) {
        targets = received
        boxes = boxCount.coerceAtLeast(1)
        box = box.coerceIn(0, boxes - 1)
        if (targets.none { it.id == selected }) selected = null
    }

    override fun renderBg(context: GuiGraphics, delta: Float, mouseX: Int, mouseY: Int) {
        RenderSystem.enableBlend()
        RenderSystem.defaultBlendFunc()
        context.blit(PC_BASE, leftPos, topPos, PC_CROP.toFloat(), 0f, PC_WIDTH, PC_HEIGHT, PC_TEXTURE_WIDTH, PC_HEIGHT)
        halfBlit(context, SPACER_TOP, SPACER_X, SPACER_TOP_Y, SPACER_WIDTH, SPACER_HEIGHT)
        halfBlit(context, SPACER_BOTTOM, SPACER_X, SPACER_BOTTOM_Y, SPACER_WIDTH, SPACER_HEIGHT)
        halfBlit(context, SPACER_RIGHT, SPACER_RIGHT_X, SPACER_RIGHT_Y, SPACER_RIGHT_WIDTH, SPACER_RIGHT_HEIGHT)
        fullBlit(context, PCBoxWallpaperRepository.defaultWallpaper, STORAGE_X, STORAGE_Y, STORAGE_WIDTH, STORAGE_HEIGHT)
        fullBlit(context, SCREEN_GRID, GRID_X, GRID_Y, GRID_WIDTH, GRID_HEIGHT)
        fullBlit(context, SCREEN_OVERLAY, STORAGE_X, STORAGE_Y, STORAGE_WIDTH, STORAGE_HEIGHT)
        fullBlit(context, PARTY_PANEL, PARTY_PANEL_X, PARTY_PANEL_Y, PARTY_PANEL_WIDTH, PARTY_PANEL_HEIGHT)
        drawScaledText(context, CobblemonResources.DEFAULT_LARGE, Component.translatable("cobblemon.ui.party").withStyle(ChatFormatting.BOLD),
            leftPos + PARTY_LABEL_X, topPos + PARTY_LABEL_Y, centered = true, shadow = true)
        drawScaledText(context, CobblemonResources.DEFAULT_LARGE,
            Component.translatable("cobblemon.ui.pc.box.title", box + 1).withStyle(ChatFormatting.BOLD),
            leftPos + BOX_TITLE_X, topPos + BOX_TITLE_Y, centered = true, shadow = true)
        renderArrow(context, ARROW_PREVIOUS, ARROW_PREVIOUS_X, mouseX, mouseY)
        renderArrow(context, ARROW_NEXT, ARROW_NEXT_X, mouseX, mouseY)

        val panelX = leftPos + PokeBallChangerMenu.PANEL_X
        val panelY = topPos + PokeBallChangerMenu.PANEL_Y
        PaintingPreview.blit(context, PANEL, panelX, panelY, PANEL_WIDTH, PANEL_HEIGHT)
        PaintingPreview.renderInventory(context, leftPos, topPos, PokeBallChangerMenu.INVENTORY_TOP, PokeBallChangerMenu.INVENTORY_LEFT)
    }

    override fun renderLabels(context: GuiGraphics, mouseX: Int, mouseY: Int) = Unit

    override fun render(context: GuiGraphics, mouseX: Int, mouseY: Int, delta: Float) {
        super.render(context, mouseX, mouseY, delta)
        spots().forEach { renderSlot(context, it, mouseX, mouseY) }

        val panelX = leftPos + PokeBallChangerMenu.PANEL_X
        val panelY = topPos + PokeBallChangerMenu.PANEL_Y
        if (menu.ball.item is PokeBallItem) preview.renderModelAt(context, panelX + BALL_X, panelY + BALL_Y, BALL_SCALE, menu.ball)
        selectedTarget()?.let { context.renderItem(ballOf(it), panelX + CURRENT_X, panelY + CURRENT_Y) }
        PaintingPreview.renderToggle(context, PaintingPreview.CONFIRM, panelX + CHECK_X, panelY + CHECK_Y, PaintingPreview.CONFIRM_WIDTH,
            PaintingPreview.CONFIRM_HEIGHT, canChange() && isOverCheck(mouseX, mouseY), canChange())
        renderTooltips(context, mouseX, mouseY)
    }

    override fun mouseClicked(mouseX: Double, mouseY: Double, button: Int): Boolean {
        val x = mouseX.toInt()
        val y = mouseY.toInt()
        hoveredSpot(x, y)?.let {
            selected = it.target?.id
            PaintingPreview.click()
            return true
        }
        when {
            isOverArrow(ARROW_PREVIOUS_X, x, y) -> box = Math.floorMod(box - 1, boxes)
            isOverArrow(ARROW_NEXT_X, x, y) -> box = Math.floorMod(box + 1, boxes)
            isOverCheck(x, y) -> {
                val target = selectedTarget()
                if (target == null || !canChange()) return true
                ClientPlayNetworking.send(PokeBallChangePayload(target.id))
            }
            else -> return super.mouseClicked(mouseX, mouseY, button)
        }
        PaintingPreview.click()
        return true
    }

    /**
     * Lets the filter take every key while it's being typed in, so letters like the inventory key don't close the screen.
     */
    override fun keyPressed(key: Int, scanCode: Int, modifiers: Int): Boolean {
        if (filter.isFocused && key != GLFW.GLFW_KEY_ESCAPE) {
            filter.keyPressed(key, scanCode, modifiers)
            return true
        }
        return super.keyPressed(key, scanCode, modifiers)
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
        if (PaintingPreview.inside(mouseX.toInt(), mouseY.toInt(), leftPos + STORAGE_X, topPos + STORAGE_Y, STORAGE_WIDTH, STORAGE_HEIGHT)) {
            box = Math.floorMod(box - scrollY.toInt(), boxes)
            return true
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY)
    }

    /**
     * Every slot shown: the 30 of the current box, then the 6 of the party.
     */
    private fun spots(): List<Spot> {
        val byPlace = targets.associateBy { it.box to it.slot }
        val boxSpots = (0 until BOX_COLUMNS * BOX_ROWS).map { index ->
            Spot(leftPos + GRID_X + index % BOX_COLUMNS * SLOT_STEP, topPos + GRID_Y + index / BOX_COLUMNS * SLOT_STEP, byPlace[box to index])
        }
        val partySpots = (0 until PARTY_SIZE).map { index ->
            val odd = index % 2 == 1
            val x = PARTY_X + if (odd) PARTY_STEP else 0
            val y = PARTY_Y + index / 2 * PARTY_STEP + if (odd) PARTY_ODD_DROP else 0
            Spot(leftPos + x, topPos + y, byPlace[PARTY_BOX to index])
        }
        return boxSpots + partySpots
    }

    /**
     * Slot under the mouse holding a Pokémon the filter shows.
     */
    private fun hoveredSpot(mouseX: Int, mouseY: Int): Spot? = spots().firstOrNull { spot ->
        spot.target != null && matches(spot.target) && PaintingPreview.inside(mouseX, mouseY, spot.x, spot.y, SLOT_SIZE, SLOT_SIZE)
    }

    /**
     * Draws a slot like Cobblemon's PC: a light box behind the Pokémon while hovered, the Pokémon, its level and gender,
     * and a yellow frame and pointer on the picked one. Pokémon the filter leaves out aren't drawn. Drawing a model turns
     * blending off, so it's turned back on right after, or the PC's see-through parts would turn black.
     */
    private fun renderSlot(context: GuiGraphics, spot: Spot, mouseX: Int, mouseY: Int) {
        val target = spot.target ?: return
        if (!matches(target)) return
        val species = PokemonSpecies.getByIdentifier(target.species) ?: return
        val x = spot.x
        val y = spot.y
        val pose = context.pose()
        if (PaintingPreview.inside(mouseX, mouseY, x, y, SLOT_SIZE, SLOT_SIZE)) context.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, HOVER_COLOR)
        context.enableScissor(x - 2, y + 2, x + SLOT_SIZE + 4, y + SLOT_SIZE + 4)
        pose.pushPose()
        pose.translate(x + SLOT_SIZE / 2.0, y + 1.0, 0.0)
        pose.scale(MODEL_SCALE, MODEL_SCALE, 1f)
        drawProfilePokemon(
            renderablePokemon = RenderablePokemon(species, target.aspects),
            matrixStack = pose,
            rotation = Quaternionf().fromEulerXYZDegrees(MODEL_ROTATION),
            state = FloatingState().also { it.currentAspects = target.aspects },
            partialTicks = 0f,
            scale = MODEL_SIZE
        )
        pose.popPose()
        context.disableScissor()
        RenderSystem.enableBlend()
        RenderSystem.defaultBlendFunc()

        pose.pushPose()
        pose.translate(0f, 0f, OVERLAY_Z)
        val level = Component.translatable("cobblemon.ui.lv.number", target.level)
        drawScaledText(context, text = level, x = x + 1, y = y + 1, shadow = true, scale = HALF)
        val gender = when (target.gender) {
            "male" -> GENDER_MALE
            "female" -> GENDER_FEMALE
            else -> null
        }
        gender?.let { halfBlit(context, it, (x - leftPos + GENDER_X).toFloat(), (y - topPos + 1).toFloat(), GENDER_WIDTH, GENDER_HEIGHT) }
        if (target.id == selected) {
            context.renderOutline(x - 1, y - 1, SLOT_SIZE + 2, SLOT_SIZE + 2, SELECTED_COLOR)
            context.blit(POINTER, x + (SLOT_SIZE - POINTER_WIDTH) / 2, y - POINTER_HEIGHT + 2, 0f, 0f, POINTER_WIDTH, POINTER_HEIGHT,
                POINTER_WIDTH, POINTER_HEIGHT)
        }
        pose.popPose()
    }

    private fun renderTooltips(context: GuiGraphics, mouseX: Int, mouseY: Int) {
        val hovered = hoveredSpot(mouseX, mouseY)?.target
        val target = selectedTarget()
        val panelX = leftPos + PokeBallChangerMenu.PANEL_X
        val panelY = topPos + PokeBallChangerMenu.PANEL_Y
        when {
            hovered != null -> context.renderComponentTooltip(font, tooltipOf(hovered), mouseX, mouseY)
            isOverCheck(mouseX, mouseY) -> {
                val key = when {
                    target == null -> "text.caraca_customs.changer.pick"
                    !canChange() -> "text.caraca_customs.changer.need_ball"
                    else -> "text.caraca_customs.changer.confirm"
                }
                context.renderTooltip(font, Component.translatable(key), mouseX, mouseY)
            }
            target != null && PaintingPreview.inside(mouseX, mouseY, panelX + CURRENT_X, panelY + CURRENT_Y, ITEM_SIZE, ITEM_SIZE) ->
                context.renderTooltip(font, ballOf(target), mouseX, mouseY)
            else -> renderTooltip(context, mouseX, mouseY)
        }
    }

    private fun renderArrow(context: GuiGraphics, texture: ResourceLocation, x: Int, mouseX: Int, mouseY: Int) {
        val v = if (isOverArrow(x, mouseX, mouseY)) ARROW_TEXTURE.toFloat() else 0f
        val pose = context.pose()
        pose.pushPose()
        pose.translate((leftPos + x).toFloat(), (topPos + ARROW_Y).toFloat(), 0f)
        pose.scale(HALF, HALF, 1f)
        context.blit(texture, 0, 0, 0f, v, ARROW_TEXTURE, ARROW_TEXTURE, ARROW_TEXTURE, ARROW_TEXTURE * 2)
        pose.popPose()
    }

    /**
     * Draws a texture at half size, like Cobblemon's PC does with its small parts.
     */
    private fun halfBlit(context: GuiGraphics, texture: ResourceLocation, x: Float, y: Float, width: Int, height: Int) {
        val pose = context.pose()
        pose.pushPose()
        pose.translate(leftPos + x, topPos + y, 0f)
        pose.scale(HALF, HALF, 1f)
        context.blit(texture, 0, 0, 0f, 0f, width, height, width, height)
        pose.popPose()
    }

    private fun fullBlit(context: GuiGraphics, texture: ResourceLocation, x: Int, y: Int, width: Int, height: Int) {
        context.blit(texture, leftPos + x, topPos + y, 0f, 0f, width, height, width, height)
    }

    private fun matches(target: PokeBallChangerTargetsPayload.Target): Boolean {
        val query = filter.value.trim().lowercase()
        if (query.isEmpty()) return true
        return target.name.string.lowercase().contains(query) || target.species.path.contains(query)
    }

    private fun selectedTarget(): PokeBallChangerTargetsPayload.Target? = targets.firstOrNull { it.id == selected }

    private fun canChange(): Boolean = selected != null && menu.ball.item is PokeBallItem

    private fun isOverArrow(x: Int, mouseX: Int, mouseY: Int): Boolean =
        PaintingPreview.inside(mouseX, mouseY, leftPos + x - 1, topPos + ARROW_Y - 1, ARROW_TEXTURE / 2 + 2, ARROW_TEXTURE / 2 + 2)

    private fun isOverCheck(mouseX: Int, mouseY: Int): Boolean = PaintingPreview.inside(mouseX, mouseY,
        leftPos + PokeBallChangerMenu.PANEL_X + CHECK_X - 1, topPos + PokeBallChangerMenu.PANEL_Y + CHECK_Y - 1,
        PaintingPreview.CONFIRM_WIDTH + 2, PaintingPreview.CONFIRM_HEIGHT + 2)

    private fun tooltipOf(target: PokeBallChangerTargetsPayload.Target): List<Component> {
        val place = if (target.box == PARTY_BOX) Component.translatable("text.caraca_customs.changer.party")
        else Component.translatable("text.caraca_customs.changer.box_slot", target.box + 1, target.slot + 1)
        return listOf(
            target.name.copy().withStyle(ChatFormatting.BOLD),
            Component.translatable("text.caraca_customs.changer.level", target.level).withStyle(ChatFormatting.GRAY),
            place.copy().withStyle(ChatFormatting.GRAY),
            ballOf(target).hoverName.copy().withStyle(ChatFormatting.GRAY)
        )
    }

    /**
     * The ball a Pokémon is in, with its paint when it's a Colourful Ball.
     */
    private fun ballOf(target: PokeBallChangerTargetsPayload.Target): ItemStack {
        val ball = PokeBalls.getPokeBall(target.ball) ?: return ItemStack.EMPTY
        val stack = ItemStack(ball.item())
        if (BallPainting.isColourful(ball)) BallPaint.fromAspects(target.aspects)?.let { stack.set(BallPainting.PAINT, it) }
        return stack
    }
}
