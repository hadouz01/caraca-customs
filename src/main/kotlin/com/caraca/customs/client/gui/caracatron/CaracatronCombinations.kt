package com.caraca.customs.client.gui.caracatron

import com.cobblemon.mod.common.CobblemonBlocks
import com.cobblemon.mod.common.CobblemonItems
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.state.BlockState

/**
 * Things made by putting one item on another, like Cobblemon's Campfire Pot (a pot on a campfire). Their names on the
 * info panel carry [INSERTION] and the recipe type, and hovering them shows "item + item = the two together".
 *
 * @author hadouz01
 * @since 1.7.11
 */
object CaracatronCombinations {

    /**
     * Start of the style insertion of a combination's name, followed by the recipe type it's the station of.
     */
    const val INSERTION = "combination:"

    private const val CAMPFIRE_POT_HEIGHT = 0.4375f
    private const val ITEM_SIZE = 16
    private const val MODEL_SIZE = 24
    private const val SIGN_WIDTH = 12
    private const val OFFSET = 12
    private const val MARGIN = 4
    private const val TOOLTIP_Z = 400
    private const val CONTENT_Z = 400.0f
    private const val MODEL_Z = 600.0f

    /**
     * Two items and the blocks they make together, with how high each block sits, in blocks.
     */
    class Combination(val first: Item, val second: Item, val parts: List<Pair<BlockState, Float>>)

    private val campfirePot by lazy {
        Combination(
            CobblemonItems.CAMPFIRE_POT_RED,
            Items.CAMPFIRE,
            listOf(
                CobblemonBlocks.CAMPFIRE.defaultBlockState() to 0.0f,
                CobblemonBlocks.RED_CAMPFIRE_POT.defaultBlockState() to CAMPFIRE_POT_HEIGHT
            )
        )
    }

    /**
     * Gets the combination a recipe type is made at, if it's one.
     *
     * @param recipeType Recipe type id, like `cobblemon:cooking_pot`.
     */
    fun of(recipeType: String): Combination? = when (recipeType) {
        "cobblemon:cooking_pot", "cobblemon:cooking_pot_shapeless" -> campfirePot
        else -> null
    }

    /**
     * Gets the combination a style insertion points at.
     *
     * @param insertion Insertion under the mouse.
     */
    fun fromInsertion(insertion: String): Combination? {
        if (!insertion.startsWith(INSERTION)) return null
        return of(insertion.removePrefix(INSERTION))
    }

    /**
     * Draws the tooltip next to the mouse, kept inside the screen: the first item, "+", the second item, "=", and the
     * blocks they make together.
     *
     * @param context Current GUI graphics.
     * @param font Font of the signs.
     * @param combination Combination to show.
     * @param mouseX Mouse x on the screen.
     * @param mouseY Mouse y on the screen.
     * @param screenWidth Screen width.
     * @param screenHeight Screen height.
     */
    fun renderTooltip(
        context: GuiGraphics,
        font: Font,
        combination: Combination,
        mouseX: Int,
        mouseY: Int,
        screenWidth: Int,
        screenHeight: Int
    ) {
        val width = ITEM_SIZE * 2 + SIGN_WIDTH * 2 + MODEL_SIZE
        val height = MODEL_SIZE
        val x = (mouseX + OFFSET).takeIf { it + width + MARGIN <= screenWidth } ?: (mouseX - OFFSET - width)
        val y = (mouseY - OFFSET).coerceIn(MARGIN, screenHeight - height - MARGIN)
        val itemY = y + (MODEL_SIZE - ITEM_SIZE) / 2
        val signY = y + (MODEL_SIZE - font.lineHeight) / 2 + 1

        TooltipRenderUtil.renderTooltipBackground(context, x, y, width, height, TOOLTIP_Z)
        val pose = context.pose()
        pose.pushPose()
        pose.translate(0.0f, 0.0f, CONTENT_Z)
        var cursor = x
        context.renderItem(ItemStack(combination.first), cursor, itemY)
        cursor += ITEM_SIZE
        context.drawCenteredString(font, "+", cursor + SIGN_WIDTH / 2, signY, CaracatronTextColors.LIGHT)
        cursor += SIGN_WIDTH
        context.renderItem(ItemStack(combination.second), cursor, itemY)
        cursor += ITEM_SIZE
        context.drawCenteredString(font, "=", cursor + SIGN_WIDTH / 2, signY, CaracatronTextColors.LIGHT)
        cursor += SIGN_WIDTH
        pose.popPose()
        CaracatronGrowthStages.renderStacked(context, combination.parts, cursor, y, MODEL_SIZE, MODEL_Z)
    }
}
