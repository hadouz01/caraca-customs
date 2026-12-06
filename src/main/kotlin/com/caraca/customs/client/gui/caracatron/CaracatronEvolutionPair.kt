package com.caraca.customs.client.gui.caracatron

import com.cobblemon.mod.common.CobblemonItems
import com.cobblemon.mod.common.api.gui.blitk
import com.cobblemon.mod.common.api.pokedex.entry.DexEntries
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies
import com.cobblemon.mod.common.client.gui.drawProfilePokemon
import com.cobblemon.mod.common.client.render.drawScaledText
import com.cobblemon.mod.common.client.render.models.blockbench.FloatingState
import com.cobblemon.mod.common.pokemon.RenderablePokemon
import com.cobblemon.mod.common.util.math.fromEulerXYZDegrees
import com.mojang.blaze3d.systems.RenderSystem
import net.minecraft.Util
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import org.joml.Quaternionf
import org.joml.Vector3f
import kotlin.math.ceil
import kotlin.math.floor

/**
 * One evolution of the evolution tree tab, laid out like Cobblemon's Pokédex tree: the species before and after it in
 * the Caracatron's own slots, with their models, dex numbers and caught icons, joined by a line with a small slot in the
 * middle showing what the evolution needs, the same icons the Pokédex uses (Rare Candy for levels, Link Cable for trades
 * and so on), going round once a second when there's more than one. Hovering a slot names the species, clicking selects
 * it, and hovering the middle slot lists the Pokédex's own requirement texts.
 *
 * @param from Species that evolves.
 * @param fromForm Form that evolves, empty for the standard one.
 * @param to Species it turns into.
 * @param toForm Form it turns into, empty for the standard one.
 * @param selected Species selected on the list, drawn with the selected slot look.
 * @param width Width of the panel, in font units.
 *
 * @author hadouz01
 * @since 1.10.3
 */
class CaracatronEvolutionPair(
    val from: ResourceLocation,
    val fromForm: String,
    val to: ResourceLocation,
    val toForm: String,
    private val selected: ResourceLocation,
    width: Int
) {

    /**
     * Textures and colors the slots take from the screen color.
     *
     * @property slot Slot texture, the screen color's `general_slot`.
     * @property slotSelect Selected (top half) and hovered (bottom half) slot looks.
     * @property caughtIcon Small caught icon, the yellow topped Poké Ball on top and the red one below.
     * @property caughtHalf Half of [caughtIcon] a species shows, `null` when nobody caught it.
     * @property numberColor Color of the dex numbers.
     * @property numberShadow Whether the dex numbers have a shadow.
     */
    class Look(
        val slot: ResourceLocation,
        val slotSelect: ResourceLocation,
        val caughtIcon: ResourceLocation,
        val caughtHalf: (ResourceLocation) -> Int?,
        val numberColor: Int,
        val numberShadow: Boolean
    )

    /**
     * What's under the mouse on the row: a species slot or the requirement slot.
     */
    sealed class Hover {
        /**
         * @property species Species of the hovered slot.
         * @property form Form of the hovered slot, empty for the usual one.
         */
        data class Species(val species: ResourceLocation, val form: String) : Hover()

        /**
         * The requirement slot in the middle.
         */
        data object Requirements : Hover()
    }

    companion object {
        /**
         * Height of the row, in font units.
         */
        const val HEIGHT_UNITS = 52

        private const val SLOT = 25
        private const val SLOT_UNITS = 50
        private const val ICON_SLOT = 12
        private const val ICON_SLOT_UNITS = 24
        private const val GAP_UNITS = 14
        private const val ITEM_UNITS = 16
        private const val LINE_COLOR = 0xFF1D6B85.toInt()
        private const val TEXT_Z = 100.0
        private const val GUI_SCALE = 2.0f
        private const val HALF = 0.5f
        private const val NUMBER_X = 2.0
        private const val NUMBER_Y = 2.5
        private const val CAUGHT_X = 18.0f
        private const val CAUGHT_Y = 1.5f
        private const val CAUGHT_SIZE = 11
        private const val MODEL_SCALE = 2.5f
        private const val PROFILE_SCALE = 4.5f
        private const val ICON_CYCLE_MILLIS = 1000L
        private const val NORMAL_FORM = "normal"
        private val ROTATION = Vector3f(13.0f, 35.0f, 0.0f)
    }

    private val fromX = (width - SLOT_UNITS * 2 - GAP_UNITS * 2 - ICON_SLOT_UNITS) / 2
    private val iconX = fromX + SLOT_UNITS + GAP_UNITS
    private val toX = iconX + ICON_SLOT_UNITS + GAP_UNITS
    private val iconY = (SLOT_UNITS - ICON_SLOT_UNITS) / 2

    private val fromModel by lazy { renderableOf(from, fromForm) }
    private val toModel by lazy { renderableOf(to, toForm) }

    /**
     * Cobblemon's displays of this evolution, synced to every client for the Pokédex tree.
     */
    private val displays by lazy {
        val sameSpecies = DexEntries.evolutionDisplays.filter { it.fromSpecies == from && it.toSpecies == to }
        sameSpecies.filter { formMatches(it.fromForm, fromForm) && formMatches(it.toForm, toForm) }.ifEmpty { sameSpecies }
    }

    private val icons: List<ItemStack> by lazy {
        displays.flatMap { display -> display.requirements.map { it.icon } }.distinct().map(Item::getDefaultInstance)
            .ifEmpty { listOf(CobblemonItems.RARE_CANDY.defaultInstance) }
    }

    /**
     * Requirement texts of the Pokédex for this evolution, one per line, shown over the middle slot.
     */
    val requirementTooltip: List<Component> by lazy {
        displays.flatMap { display -> display.requirements.map { it.tooltip } }.distinctBy { it.string }
    }

    /**
     * Draws both slots, the line and the requirement slot.
     *
     * @param context Current GUI graphics, scaled to font units.
     * @param top Top of the row, in font units.
     * @param look Textures and colors of the screen color.
     * @param hovered What's under the mouse on this row, if anything.
     */
    fun render(context: GuiGraphics, top: Int, look: Look, hovered: Hover?) {
        val lineY = top + SLOT_UNITS / 2
        context.fill(fromX + SLOT_UNITS, lineY - 1, iconX, lineY + 1, LINE_COLOR)
        context.fill(iconX + ICON_SLOT_UNITS, lineY - 1, toX, lineY + 1, LINE_COLOR)
        renderIconSlot(context, top + iconY, look, hovered == Hover.Requirements)
        renderSlot(context, fromX, top, from, fromForm, fromModel, look, hovered)
        renderSlot(context, toX, top, to, toForm, toModel, look, hovered)
    }

    /**
     * Finds what's under a point of the row.
     *
     * @param x Point x, in font units from the panel's left edge.
     * @param y Point y, in font units from the top of the row.
     */
    fun hoverAt(x: Float, y: Float): Hover? {
        if (y < 0 || y >= SLOT_UNITS) return null
        return when {
            x >= fromX && x < fromX + SLOT_UNITS -> Hover.Species(from, fromForm)
            x >= toX && x < toX + SLOT_UNITS -> Hover.Species(to, toForm)
            x >= iconX && x < iconX + ICON_SLOT_UNITS && y >= iconY && y < iconY + ICON_SLOT_UNITS -> Hover.Requirements
            else -> null
        }
    }

    /**
     * Name of a species of the row, with its form when it isn't the standard one.
     *
     * @param species [from] or [to].
     */
    fun nameOf(species: ResourceLocation): Component {
        val form = if (species == from) fromForm else toForm
        val name: MutableComponent = PokemonSpecies.getByIdentifier(species)?.translatedName?.copy()
            ?: Component.literal(CaracatronSpawnText.readable(species.path))
        return if (form.isBlank()) name else name.append(" ($form)")
    }

    private fun renderIconSlot(context: GuiGraphics, y: Int, look: Look, hovered: Boolean) {
        val pose = context.pose()
        pose.pushPose()
        pose.translate(iconX.toFloat(), y.toFloat(), 0.0f)
        pose.scale(GUI_SCALE, GUI_SCALE, 1.0f)
        blitk(matrixStack = pose, texture = look.slot, x = 0, y = 0, width = ICON_SLOT, height = ICON_SLOT)
        if (hovered) blitk(matrixStack = pose, texture = look.slotSelect, x = 0, y = 0, width = ICON_SLOT, height = ICON_SLOT, vOffset = ICON_SLOT, textureHeight = ICON_SLOT * 2)
        pose.popPose()
        val icon = icons[((Util.getMillis() / ICON_CYCLE_MILLIS) % icons.size).toInt()]
        val offset = (ICON_SLOT_UNITS - ITEM_UNITS) / 2
        context.renderItem(icon, iconX + offset, y + offset)
    }

    /**
     * Draws a slot like the list's, in GUI pixels: the slot, the model clipped to it on screen wherever the panel scrolled
     * it, the dex number and the caught icon.
     */
    private fun renderSlot(
        context: GuiGraphics,
        x: Int,
        y: Int,
        species: ResourceLocation,
        form: String,
        model: RenderablePokemon?,
        look: Look,
        hovered: Hover?
    ) {
        val pose = context.pose()
        pose.pushPose()
        pose.translate(x.toFloat(), y.toFloat(), 0.0f)
        pose.scale(GUI_SCALE, GUI_SCALE, 1.0f)

        blitk(matrixStack = pose, texture = look.slot, x = 0, y = 0, width = SLOT, height = SLOT)
        val state = when {
            species == selected -> 0
            hovered == Hover.Species(species, form) -> SLOT
            else -> -1
        }
        if (state >= 0) {
            blitk(matrixStack = pose, texture = look.slotSelect, x = 0, y = 0, width = SLOT, height = SLOT, vOffset = state, textureHeight = SLOT * 2)
        }

        if (model != null) {
            val matrix = pose.last().pose()
            val min = matrix.transformPosition(Vector3f(1.0f, 1.0f, 0.0f))
            val max = matrix.transformPosition(Vector3f(SLOT - 1.0f, SLOT - 2.0f, 0.0f))
            context.enableScissor(floor(min.x).toInt(), floor(min.y).toInt(), ceil(max.x).toInt(), ceil(max.y).toInt())
            pose.pushPose()
            pose.translate(SLOT / 2.0, 1.0, 0.0)
            pose.scale(MODEL_SCALE, MODEL_SCALE, 1.0f)
            drawProfilePokemon(
                renderablePokemon = model,
                matrixStack = pose,
                rotation = Quaternionf().fromEulerXYZDegrees(ROTATION),
                state = FloatingState().also { it.currentAspects = model.aspects },
                partialTicks = 0.0f,
                scale = PROFILE_SCALE
            )
            pose.popPose()
            context.disableScissor()
            RenderSystem.enableBlend()
        }

        pose.pushPose()
        pose.translate(0.0, 0.0, TEXT_Z)
        PokemonSpecies.getByIdentifier(species)?.nationalPokedexNumber?.toString()?.padStart(4, '0')?.let { number ->
            drawScaledText(
                context = context, text = Component.literal(number), x = NUMBER_X, y = NUMBER_Y, scale = HALF,
                colour = look.numberColor, shadow = look.numberShadow
            )
        }
        look.caughtHalf(species)?.let { half ->
            blitk(
                matrixStack = pose, texture = look.caughtIcon, x = CAUGHT_X / HALF, y = CAUGHT_Y / HALF, width = CAUGHT_SIZE,
                height = CAUGHT_SIZE, vOffset = half * CAUGHT_SIZE, textureHeight = CAUGHT_SIZE * 2, scale = HALF
            )
        }
        pose.popPose()
        pose.popPose()
    }

    private fun formMatches(display: String, form: String): Boolean =
        if (form.isBlank()) display.equals(NORMAL_FORM, ignoreCase = true) else display.equals(form, ignoreCase = true)

    private fun renderableOf(id: ResourceLocation, form: String): RenderablePokemon? {
        val species = PokemonSpecies.getByIdentifier(id) ?: return null
        val aspects = species.forms.firstOrNull { form.isNotBlank() && it.name.equals(form, ignoreCase = true) }?.aspects
            ?: species.standardForm.aspects
        return RenderablePokemon(species, aspects.toSet())
    }
}
