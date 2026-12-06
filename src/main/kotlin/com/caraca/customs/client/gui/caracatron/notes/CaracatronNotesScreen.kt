package com.caraca.customs.client.gui.caracatron.notes

import com.caraca.customs.caracatron.notes.CaracatronNote
import com.caraca.customs.client.gui.caracatron.CaracatronColors
import com.caraca.customs.client.gui.caracatron.CaracatronDashes
import com.caraca.customs.client.gui.caracatron.CaracatronDrawer
import com.caraca.customs.client.gui.caracatron.CaracatronFilterSelect
import com.caraca.customs.client.gui.caracatron.CaracatronNavigation
import com.caraca.customs.client.gui.caracatron.CaracatronPage
import com.caraca.customs.client.gui.caracatron.CaracatronPages
import com.caraca.customs.client.gui.caracatron.CaracatronScreen
import com.caraca.customs.client.gui.caracatron.CaracatronScrollBar
import com.caraca.customs.client.gui.caracatron.CaracatronSearchBox
import com.caraca.customs.client.gui.caracatron.CaracatronState
import com.caraca.customs.client.gui.caracatron.CaracatronTextColors
import com.caraca.customs.client.gui.caracatron.wiki.edit.CaracatronTextArea
import com.caraca.customs.network.CaracatronNotesDeletePayload
import com.caraca.customs.network.CaracatronNotesSavePayload
import com.cobblemon.mod.common.api.gui.blitk
import com.cobblemon.mod.common.client.CobblemonResources
import com.cobblemon.mod.common.client.render.drawScaledText
import com.mojang.blaze3d.systems.RenderSystem
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.ConfirmScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import net.minecraft.network.chat.Style
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.ItemStack
import org.lwjgl.glfw.GLFW
import org.lwjgl.opengl.GL11

/**
 * Notes page of the Caracatron, laid out like the Wiki: notes listed on the left (feather icon, name, edit and delete
 * buttons, with search and order), the open note on the right under a bar with its name. The notes are shared by every
 * player of the world ([CaracatronNotesWorld]).
 *
 * Writing `\` followed by an item's name or id suggests items like a search, and the one picked is written as
 * `\namespace:item`, which the note shows as the item's icon and its name in the player's language
 * ([CaracatronNotesText]).
 *
 * @param caracatron Caracatron screen the player opened, the one the navigation goes back to.
 *
 * @author hadouz01
 * @since 1.10.10
 */
class CaracatronNotesScreen(private val caracatron: CaracatronScreen) : Screen(Component.translatable("$KEY.title")) {

    companion object {
        private const val KEY = "text.caraca_customs.caracatron.notes"

        private const val BASE_WIDTH = 345
        private const val BASE_HEIGHT = 207
        private const val SCALE = 0.5f

        private const val BAR_X = 24
        private const val BAR_WIDTH = 139
        private const val BAR_HEIGHT = 11
        private const val SEARCH_BAR_Y = 28
        private const val FILTER_BAR_Y = 180

        private const val LIST_X = 24
        private const val LIST_TOP = 39
        private const val LIST_BOTTOM = 180
        private const val LIST_RIGHT = 158
        private const val ROW_WIDTH = 133
        private const val ROW_HEIGHT = 12
        private const val ROW_STEP = 13
        private const val ROW_TOP_PADDING = 2
        private const val ROW_ICON_X = 3
        private const val ROW_NAME_X = 14
        private const val ROW_NAME_Y = 2
        private const val ROW_NAME_RIGHT = 110
        private const val ROW_EDIT_X = 112
        private const val ROW_DELETE_X = 122
        private const val ROW_BUTTON_WIDTH = 9
        private const val ADD_ROW_ALPHA = 0xB0000000.toInt()
        private const val SELECTED_ROW_COLOR = 0x30FFFFFF

        private const val PANEL_X = 182
        private const val NOTE_BAR_Y = 28
        private const val NOTE_BAR_HEIGHT = 15
        private const val PANEL_Y = 43
        private const val PANEL_WIDTH = 139
        private const val PANEL_HEIGHT = 148
        private const val BAR_NOTES_X = 185
        private const val BAR_FEATHER_X = 196
        private const val BAR_ICON_Y = 32
        private const val BAR_NAME_CENTER_X = 266
        private const val BAR_NAME_Y = 31
        private const val BAR_NAME_WIDTH = 104
        private const val BAR_NAME_HEIGHT = 11

        private const val TEXT_X = 186
        private const val TEXT_TOP = 47
        private const val TEXT_WIDTH = 126
        private const val VIEW_TOP = 45
        private const val VIEW_BOTTOM = 176

        private const val TITLE_AREA_X = 202
        private const val TITLE_AREA_Y = 30
        private const val TITLE_AREA_WIDTH = 114
        private const val TITLE_AREA_HEIGHT = 12
        private const val BODY_AREA_X = 184
        private const val BODY_AREA_Y = 45
        private const val BODY_AREA_WIDTH = 133
        private const val BODY_AREA_HEIGHT = 130

        private const val BUTTON_Y = 178
        private const val BUTTON_WIDTH = 62
        private const val BUTTON_HEIGHT = 11
        private const val SAVE_X = 188
        private const val CANCEL_X = 252

        private const val SUGGEST_ROW = 10
        private const val SUGGEST_Z = 400.0f
        private const val SUGGEST_COLOR = 0xF0141E21.toInt()
        private const val SUGGEST_BORDER = 0xFF606B6E.toInt()
        private const val SUGGEST_SELECTED = 0x50FFFFFF
        private const val BUTTON_COLOR = 0xC0141E21.toInt()
        private const val BUTTON_BORDER = 0xFF606B6E.toInt()
        private const val BUTTON_HOVER_BORDER = 0xFFFFFFFF.toInt()

        private const val ARROW_WIDTH = 12
        private const val ARROW_HEIGHT = 6
        private const val FILTER_ARROW_X = 153
        private const val FILTER_UP_Y = 181
        private const val FILTER_DOWN_Y = 186
        private const val DIMMED_ALPHA = 0.35f
        private const val ELLIPSIS = "..."
    }

    /**
     * How the list is ordered.
     */
    private enum class Order(private val key: String) {
        ALL("all"),
        BY_NAME("by_name");

        fun label(): Component = Component.translatable("$KEY.order.$key")
    }

    private val navigation = CaracatronNavigation(CaracatronPage.NOTES) { CaracatronPages.open(it, caracatron) }
    private val colorSelect get() = caracatron.colorSelect
    private val sidePanel get() = caracatron.sidePanel
    private val folder: String get() = caracatron.folder
    private val textColors: CaracatronTextColors get() = CaracatronTextColors.of(folder)

    private val filterSelect = CaracatronFilterSelect<Order>({ it.label() }) { picked ->
        order = picked
        updateList()
    }

    private val listScroll = CaracatronScrollBar(159, 42, 177, 4, 4, 16)
    private val contentScroll = CaracatronScrollBar(315, 47, 174, 3, 1, 12)

    private val titleArea = CaracatronTextArea(TITLE_AREA_X, TITLE_AREA_Y, TITLE_AREA_WIDTH, TITLE_AREA_HEIGHT, singleLine = true, placeholder = Component.translatable("$KEY.title_hint")) {}
    private val bodyArea = CaracatronTextArea(BODY_AREA_X, BODY_AREA_Y, BODY_AREA_WIDTH, BODY_AREA_HEIGHT, singleLine = false, placeholder = Component.translatable("$KEY.body_hint")) {}

    private var order = Order.ALL
    private var listed: List<CaracatronNote> = emptyList()
    private var selectedId: String? = null
    private var search = ""
    private var editing = false
    private var editedId = ""
    private var awaitingNew = false
    private var knownIds: Set<String> = emptySet()
    private val stacks = mutableMapOf<ResourceLocation, ItemStack>()

    private var layoutText: String? = null
    private var layout: CaracatronNotesText.Layout = CaracatronNotesText.Layout(emptyList(), 0)

    private var typedBefore: String? = null
    private var suggestions: CaracatronNotesText.Suggestions? = null
    private var suggestIndex = 0
    private var dismissed = false

    private lateinit var searchBox: CaracatronSearchBox

    private val left: Int get() = (width - BASE_WIDTH) / 2
    private val top: Int get() = (height - BASE_HEIGHT) / 2

    private val selected: CaracatronNote? get() = CaracatronNotesWorld.notes.firstOrNull { it.id == selectedId }

    override fun init() {
        CaracatronNotesWorld.onChange = ::notesChanged
        searchBox = CaracatronSearchBox(left + 37, top + 29, 112, 10, Component.translatable("$KEY.search")).apply {
            value = search
            setResponder {
                search = it
                updateList()
            }
        }
        addRenderableWidget(searchBox)
        searchBox.visible = !editing
        updateList()
        if (selected == null) selectedId = listed.firstOrNull()?.id
    }

    override fun isPauseScreen(): Boolean = false

    override fun renderBlurredBackground(delta: Float) {}

    override fun renderMenuBackground(context: GuiGraphics) {}

    override fun renderBackground(context: GuiGraphics, mouseX: Int, mouseY: Int, delta: Float) {
        val pose = context.pose()
        blitk(matrixStack = pose, texture = CaracatronPages.FRAME, x = left, y = top, width = BASE_WIDTH, height = BASE_HEIGHT)
        sidePanel.render(context, left, top, (mouseX - left).toDouble(), (mouseY - top).toDouble())
        blitk(matrixStack = pose, texture = part("caracatron_screen"), x = left, y = top, width = BASE_WIDTH, height = BASE_HEIGHT)
        blitk(matrixStack = pose, texture = part("caracatron_screen_bar_search"), x = left + BAR_X, y = top + SEARCH_BAR_Y, width = BAR_WIDTH, height = BAR_HEIGHT)
        blitk(matrixStack = pose, texture = part("caracatron_screen_bar_category"), x = left + BAR_X, y = top + FILTER_BAR_Y, width = BAR_WIDTH, height = BAR_HEIGHT)
        blitk(matrixStack = pose, texture = part("wiki/wiki_bar"), x = left + PANEL_X, y = top + NOTE_BAR_Y, width = PANEL_WIDTH, height = NOTE_BAR_HEIGHT)
        blitk(matrixStack = pose, texture = part("wiki/wiki_panel"), x = left + PANEL_X, y = top + PANEL_Y, width = PANEL_WIDTH, height = PANEL_HEIGHT)
    }

    override fun render(context: GuiGraphics, mouseX: Int, mouseY: Int, delta: Float) {
        searchBox.screenColors = textColors
        super.render(context, mouseX, mouseY, delta)
        val x = (mouseX - left).toDouble()
        val y = (mouseY - top).toDouble()

        caracatron.renderHeader(context, left, top)
        renderSearchAndFilter(context)
        renderList(context, x, y)
        if (editing) renderEditor(context, x, y) else renderNote(context, x, y)
        navigation.render(context, left, top, x, y)
        if (filterSelect.isOpen) {
            context.flush()
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX)
        }
        filterSelect.render(context, left, top, x, y, order, part("scrollbar_track"))
        colorSelect.render(context, left, top, x, y, CaracatronPage.NOTES.label(), CaracatronPage.NOTES)
        renderTooltips(context, mouseX, mouseY, x, y)
    }

    private fun renderSearchAndFilter(context: GuiGraphics) {
        icon(context, CaracatronColors.icon("search_icon"), 27.0f, 30.0f)
        icon(context, CaracatronColors.icon("category_icon"), 27.0f, 182.0f)
        CaracatronTextColors.drawHeaderText(context, order.label().copy().withStyle(ChatFormatting.BOLD), left + 37, top + 181, font = CobblemonResources.DEFAULT_LARGE)
        arrow(context, FILTER_ARROW_X.toFloat(), FILTER_UP_Y.toFloat(), pointingUp = true, alpha = if (order.ordinal > 0) 1.0f else DIMMED_ALPHA)
        arrow(context, FILTER_ARROW_X.toFloat(), FILTER_DOWN_Y.toFloat(), pointingUp = false, alpha = if (order.ordinal < Order.entries.lastIndex) 1.0f else DIMMED_ALPHA)
    }

    private fun renderList(context: GuiGraphics, mouseX: Double, mouseY: Double) {
        val hovered = rowAt(mouseX, mouseY)
        val button = buttonAt(mouseX, mouseY)
        if (listed.isEmpty()) {
            textColors.drawScreenText(
                context,
                Component.translatable(if (CaracatronNotesWorld.notes.isEmpty()) "$KEY.none" else "$KEY.empty"),
                left + (LIST_X + LIST_RIGHT) / 2.0,
                top + rowTop(0) + ROW_HEIGHT / 2.0 + 14,
                scale = SCALE,
                centered = true
            )
        }

        context.enableScissor(left + LIST_X, top + LIST_TOP, left + LIST_RIGHT, top + LIST_BOTTOM)
        listed.forEachIndexed { index, note ->
            val rowX = left + LIST_X
            val rowY = top + rowTop(index)
            if (rowY + ROW_HEIGHT < top + LIST_TOP || rowY > top + LIST_BOTTOM) return@forEachIndexed
            renderRow(context, note, rowX, rowY, index == hovered && button == 0, if (index == hovered) button else 0)
        }
        renderAddRow(context, mouseX, mouseY)
        context.disableScissor()

        listScroll.resize((listed.size + 1) * ROW_STEP + ROW_TOP_PADDING, LIST_BOTTOM - LIST_TOP)
        listScroll.render(context, left, top, CaracatronColors.icon("scrollbar_slide"), part("scrollbar_track"))
    }

    /**
     * Draws a note's row: the feather, the name cut before the buttons, and the edit and delete buttons, each with a
     * hover box.
     *
     * @param pressed Button under the mouse, `1` for edit and `2` for delete.
     */
    private fun renderRow(context: GuiGraphics, note: CaracatronNote, rowX: Int, rowY: Int, hovered: Boolean, pressed: Int) {
        blitk(matrixStack = context.pose(), texture = part("wiki/wiki_row_tier"), x = rowX, y = rowY, width = ROW_WIDTH, height = ROW_HEIGHT)
        if (note.id == selectedId) context.fill(rowX, rowY, rowX + ROW_WIDTH, rowY + ROW_HEIGHT, SELECTED_ROW_COLOR)
        if (hovered) context.fill(rowX, rowY, rowX + ROW_WIDTH, rowY + ROW_HEIGHT, CaracatronDrawer.HOVER_COLOR)
        val tint = textColors.title
        tinted(context, CaracatronColors.icon("feather"), rowX + ROW_ICON_X.toFloat(), rowY + 2.5f, 15, 15, CaracatronTextColors.LIGHT)
        context.enableScissor(rowX + ROW_NAME_X, rowY, rowX + ROW_NAME_RIGHT, rowY + ROW_HEIGHT)
        drawScaledText(
            context = context,
            font = CobblemonResources.DEFAULT_LARGE,
            text = fit(note.title, ROW_NAME_RIGHT - ROW_NAME_X),
            x = rowX + ROW_NAME_X,
            y = rowY + ROW_NAME_Y,
            colour = tint
        )
        context.disableScissor()
        if (pressed == 1) context.fill(rowX + ROW_EDIT_X - 1, rowY + 1, rowX + ROW_EDIT_X + ROW_BUTTON_WIDTH - 1, rowY + 11, CaracatronDrawer.HOVER_COLOR)
        if (pressed == 2) context.fill(rowX + ROW_DELETE_X - 1, rowY + 1, rowX + ROW_DELETE_X + ROW_BUTTON_WIDTH, rowY + 11, CaracatronDrawer.HOVER_COLOR)
        tinted(context, CaracatronColors.icon("wiki/edit_icon"), rowX + ROW_EDIT_X.toFloat(), rowY + 2.5f, 14, 14, CaracatronTextColors.LIGHT)
        tinted(context, CaracatronColors.icon("delete"), rowX + ROW_DELETE_X + 1.0f, rowY + 3.5f, 10, 10, CaracatronTextColors.LIGHT)
    }

    private fun renderAddRow(context: GuiGraphics, mouseX: Double, mouseY: Double) {
        val rowX = left + LIST_X
        val rowY = top + rowTop(listed.size)
        if (rowY + ROW_HEIGHT < top + LIST_TOP || rowY > top + LIST_BOTTOM) return
        if (isOverAddRow(mouseX, mouseY)) context.fill(rowX, rowY, rowX + ROW_WIDTH, rowY + ROW_HEIGHT, CaracatronDrawer.HOVER_COLOR)
        CaracatronDashes.outline(context, rowX, rowY, ROW_WIDTH, ROW_HEIGHT, ADD_ROW_ALPHA or (textColors.title and 0xFFFFFF))
        drawScaledText(
            context = context,
            font = CobblemonResources.DEFAULT_LARGE,
            text = Component.translatable("$KEY.add"),
            x = rowX + ROW_WIDTH / 2,
            y = rowY + ROW_NAME_Y,
            colour = textColors.title,
            centered = true
        )
    }

    private fun renderNote(context: GuiGraphics, mouseX: Double, mouseY: Double) {
        val note = selected
        if (note == null) {
            textColors.drawScreenText(
                context,
                Component.translatable("$KEY.select"),
                left + TEXT_X + TEXT_WIDTH / 2.0,
                top + (VIEW_TOP + VIEW_BOTTOM) / 2.0 - 2,
                scale = SCALE,
                centered = true
            )
            return
        }
        barIcons(context)
        val nameLeft = left + BAR_NAME_CENTER_X - BAR_NAME_WIDTH / 2
        context.enableScissor(nameLeft, top + BAR_NAME_Y - 1, nameLeft + BAR_NAME_WIDTH, top + BAR_NAME_Y - 1 + BAR_NAME_HEIGHT)
        textColors.drawScreenText(
            context,
            fit(note.title, BAR_NAME_WIDTH, bold = true).withStyle(ChatFormatting.BOLD),
            left + BAR_NAME_CENTER_X,
            top + BAR_NAME_Y,
            font = CobblemonResources.DEFAULT_LARGE,
            centered = true
        )
        context.disableScissor()

        val body = layoutOf(note.text)
        val viewHeight = VIEW_BOTTOM - VIEW_TOP
        contentScroll.resize((body.height * SCALE).toInt() + TEXT_TOP - VIEW_TOP + 2, viewHeight)
        val scroll = contentScroll.offset
        val hoveredItem = itemAt(mouseX, mouseY)

        context.enableScissor(left + PANEL_X + 1, top + VIEW_TOP, left + 313, top + VIEW_BOTTOM)
        val pose = context.pose()
        pose.pushPose()
        pose.translate((left + TEXT_X).toDouble(), top + TEXT_TOP - scroll, 0.0)
        pose.scale(SCALE, SCALE, 1.0f)
        val color = 0xFF000000.toInt() or textColors.panel
        val link = 0xFF000000.toInt() or textColors.label
        body.atoms.forEach { atom ->
            val item = atom.item
            if (item == null) {
                context.drawString(font, atom.text, atom.x, atom.y, color, false)
            } else {
                pose.pushPose()
                pose.translate(atom.x.toFloat(), (atom.y - 1).toFloat(), 0.0f)
                pose.scale(CaracatronNotesText.ICON / 16.0f, CaracatronNotesText.ICON / 16.0f, 1.0f)
                context.renderItem(stacks.getOrPut(item) { BuiltInRegistries.ITEM.get(item).defaultInstance }, 0, 0)
                pose.popPose()
                val nameX = atom.x + CaracatronNotesText.ICON + 2
                context.drawString(font, atom.text, nameX, atom.y, link, false)
                if (item == hoveredItem) context.fill(nameX, atom.y + font.lineHeight - 1, atom.x + atom.width, atom.y + font.lineHeight, link)
            }
        }
        pose.popPose()
        context.disableScissor()
        contentScroll.render(context, left, top, part("scrollbar_track"), part("scrollbar_track"), trackAlpha = DIMMED_ALPHA)
    }

    private fun renderEditor(context: GuiGraphics, mouseX: Double, mouseY: Double) {
        barIcons(context)
        titleArea.render(context, left, top)
        bodyArea.render(context, left, top)
        button(context, SAVE_X, Component.translatable("$KEY.save"), mouseX, mouseY, enabled = titleArea.value.isNotBlank())
        button(context, CANCEL_X, Component.translatable("$KEY.cancel"), mouseX, mouseY, enabled = true)
        updateSuggestions()
        renderSuggestions(context, mouseX, mouseY)
    }

    private fun renderSuggestions(context: GuiGraphics, mouseX: Double, mouseY: Double) {
        val shown = activeSuggestions() ?: return
        val rows = shown.matches.size
        val boxX = left + BODY_AREA_X
        val boxY = top + BODY_AREA_Y + BODY_AREA_HEIGHT - rows * SUGGEST_ROW - 1
        val pose = context.pose()
        pose.pushPose()
        pose.translate(0.0f, 0.0f, SUGGEST_Z)
        context.fill(boxX, boxY, boxX + BODY_AREA_WIDTH, boxY + rows * SUGGEST_ROW, SUGGEST_COLOR)
        context.renderOutline(boxX - 1, boxY - 1, BODY_AREA_WIDTH + 2, rows * SUGGEST_ROW + 2, SUGGEST_BORDER)
        val hovered = suggestionAt(mouseX, mouseY)
        shown.matches.forEachIndexed { index, id ->
            val rowY = boxY + index * SUGGEST_ROW
            if (index == suggestIndex) context.fill(boxX, rowY, boxX + BODY_AREA_WIDTH, rowY + SUGGEST_ROW, SUGGEST_SELECTED)
            else if (index == hovered) context.fill(boxX, rowY, boxX + BODY_AREA_WIDTH, rowY + SUGGEST_ROW, CaracatronDrawer.HOVER_COLOR)
            pose.pushPose()
            pose.translate((boxX + 2).toFloat(), (rowY + 1).toFloat(), 0.0f)
            pose.scale(SCALE, SCALE, 1.0f)
            val stack = stacks.getOrPut(id) { BuiltInRegistries.ITEM.get(id).defaultInstance }
            context.renderItem(stack, 0, 0)
            val name = stack.hoverName.string
            context.drawString(font, name, 20, 4, 0xFFFFFF, false)
            context.drawString(font, id.toString(), 24 + font.width(name), 4, 0x9A9A9A, false)
            pose.popPose()
        }
        pose.popPose()
    }

    private fun button(context: GuiGraphics, x: Int, text: Component, mouseX: Double, mouseY: Double, enabled: Boolean) {
        val over = enabled && inside(mouseX, mouseY, x, BUTTON_Y, BUTTON_WIDTH, BUTTON_HEIGHT)
        val buttonX = left + x
        val buttonY = top + BUTTON_Y
        context.fill(buttonX, buttonY, buttonX + BUTTON_WIDTH, buttonY + BUTTON_HEIGHT, BUTTON_COLOR)
        context.renderOutline(buttonX, buttonY, BUTTON_WIDTH, BUTTON_HEIGHT, if (over) BUTTON_HOVER_BORDER else BUTTON_BORDER)
        val label = text.copy().withStyle(ChatFormatting.BOLD)
        if (enabled) {
            textColors.drawScreenText(context, label, buttonX + BUTTON_WIDTH / 2.0, buttonY + 3.0, scale = SCALE, centered = true)
        } else {
            drawScaledText(context = context, text = label, x = buttonX + BUTTON_WIDTH / 2.0, y = buttonY + 3.0, scale = SCALE, centered = true, opacity = DIMMED_ALPHA)
        }
    }

    private fun barIcons(context: GuiGraphics) {
        tinted(context, CaracatronColors.icon("notes"), left + BAR_NOTES_X.toFloat(), top + BAR_ICON_Y.toFloat(), 13, 15, CaracatronTextColors.LIGHT)
        tinted(context, CaracatronColors.icon("feather"), left + BAR_FEATHER_X.toFloat(), top + BAR_ICON_Y.toFloat(), 15, 15, CaracatronTextColors.LIGHT)
    }

    private fun renderTooltips(context: GuiGraphics, mouseX: Int, mouseY: Int, x: Double, y: Double) {
        if (colorSelect.showsTooltip(x, y)) {
            context.renderComponentTooltip(font, colorSelect.tooltip(x, y), mouseX, mouseY)
            return
        }
        sidePanel.tooltip(x, y)?.let { lines ->
            context.renderComponentTooltip(font, lines, mouseX, mouseY)
            return
        }
        if (colorSelect.isOver(x, y) || filterSelect.isOverDrawer(x, y) || editing) return
        val item = itemAt(x, y)
        if (item != null) {
            context.renderTooltip(font, stacks.getOrPut(item) { BuiltInRegistries.ITEM.get(item).defaultInstance }, mouseX, mouseY)
            return
        }
        when (buttonAt(x, y)) {
            1 -> context.renderTooltip(font, Component.translatable("$KEY.edit"), mouseX, mouseY)
            2 -> context.renderTooltip(font, Component.translatable("$KEY.delete"), mouseX, mouseY)
        }
    }

    override fun mouseClicked(mouseX: Double, mouseY: Double, button: Int): Boolean {
        val x = mouseX - left
        val y = mouseY - top
        if (button == 0) {
            if (colorSelect.mouseClicked(x, y) || (!editing && filterSelect.mouseClicked(x, y, Order.entries, order))) {
                CaracatronPages.playClick()
                return true
            }
            if (sidePanel.mouseClicked(x, y) || navigation.mouseClicked(x, y)) return true
            if (editing) return clickEditor(x, y) || super.mouseClicked(mouseX, mouseY, button)

            if (listScroll.startDrag(x, y) || contentScroll.startDrag(x, y)) return true
            if (inside(x, y, FILTER_ARROW_X - 1, FILTER_UP_Y - 1, 8, 5)) return changeOrder(-1)
            if (inside(x, y, FILTER_ARROW_X - 1, FILTER_DOWN_Y - 1, 8, 5)) return changeOrder(1)
            if (isOverAddRow(x, y)) {
                startEditing(null)
                return true
            }
            val row = rowAt(x, y)
            if (row >= 0) {
                val note = listed[row]
                when (buttonAt(x, y)) {
                    1 -> startEditing(note)
                    2 -> confirmDelete(note)
                    else -> {
                        selectedId = note.id
                        contentScroll.reset()
                        CaracatronPages.playClick()
                    }
                }
                return true
            }
            itemAt(x, y)?.takeIf { CaracatronPage.MATERIALS.enabled }?.let { item ->
                caracatron.openMaterial(item)
                return true
            }
        }
        return super.mouseClicked(mouseX, mouseY, button)
    }

    private fun clickEditor(x: Double, y: Double): Boolean {
        val picked = suggestionAt(x, y)
        if (picked >= 0) {
            suggestIndex = picked
            acceptSuggestion()
            return true
        }
        if (inside(x, y, SAVE_X, BUTTON_Y, BUTTON_WIDTH, BUTTON_HEIGHT)) {
            save()
            CaracatronPages.playClick()
            return true
        }
        if (inside(x, y, CANCEL_X, BUTTON_Y, BUTTON_WIDTH, BUTTON_HEIGHT)) {
            stopEditing()
            CaracatronPages.playClick()
            return true
        }
        val onTitle = titleArea.mouseClicked(x, y)
        val onBody = !onTitle && bodyArea.mouseClicked(x, y)
        if (!onTitle) titleArea.focused = false
        if (!onBody) bodyArea.focused = false
        return onTitle || onBody
    }

    override fun mouseDragged(mouseX: Double, mouseY: Double, button: Int, deltaX: Double, deltaY: Double): Boolean {
        if (colorSelect.drag(deltaY)) return true
        if (editing && (titleArea.mouseDragged(mouseX - left, mouseY - top) || bodyArea.mouseDragged(mouseX - left, mouseY - top))) return true
        if (filterSelect.drag(deltaY) || listScroll.drag(deltaY) || contentScroll.drag(deltaY)) return true
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY)
    }

    override fun mouseReleased(mouseX: Double, mouseY: Double, button: Int): Boolean {
        colorSelect.stopDrag()
        filterSelect.stopDrag()
        listScroll.stopDrag()
        contentScroll.stopDrag()
        titleArea.mouseReleased()
        bodyArea.mouseReleased()
        return super.mouseReleased(mouseX, mouseY, button)
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
        val x = mouseX - left
        val y = mouseY - top
        if (colorSelect.mouseScrolled(x, y, scrollY)) return true
        if (navigation.mouseScrolled(x, y, scrollY)) return true
        if (editing && bodyArea.isOver(x, y)) return bodyArea.mouseScrolled(scrollY)
        if (filterSelect.mouseScrolled(x, y, scrollY)) return true
        when {
            scrollY != 0.0 && inside(x, y, BAR_X, FILTER_BAR_Y, BAR_WIDTH, BAR_HEIGHT) -> {
                return CaracatronState.wheelLocked || changeOrder(if (scrollY > 0) -1 else 1)
            }
            inside(x, y, LIST_X, LIST_TOP, LIST_RIGHT - LIST_X + 6, LIST_BOTTOM - LIST_TOP) -> listScroll.scrollBy(-scrollY * ROW_STEP)
            inside(x, y, PANEL_X, VIEW_TOP, PANEL_WIDTH, VIEW_BOTTOM - VIEW_TOP) -> contentScroll.scrollBy(-scrollY * CaracatronNotesText.LINE)
            else -> return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY)
        }
        return true
    }

    /**
     * Keys a field doesn't use, like the space bar (typed through [charTyped]), would fall through to the game's key
     * bindings and make the player jump or fly, so while anything is being typed in every key is taken, except Escape.
     */
    override fun keyPressed(key: Int, scanCode: Int, modifiers: Int): Boolean {
        if (handleKey(key, scanCode, modifiers)) return true
        val typing = if (editing) titleArea.focused || bodyArea.focused else searchBox.isFocused
        return typing && key != GLFW.GLFW_KEY_ESCAPE
    }

    private fun handleKey(key: Int, scanCode: Int, modifiers: Int): Boolean {
        if (editing) {
            val shown = activeSuggestions()
            if (shown != null) {
                when (key) {
                    GLFW.GLFW_KEY_UP -> suggestIndex = Math.floorMod(suggestIndex - 1, shown.matches.size)
                    GLFW.GLFW_KEY_DOWN -> suggestIndex = Math.floorMod(suggestIndex + 1, shown.matches.size)
                    GLFW.GLFW_KEY_TAB, GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> acceptSuggestion()
                    GLFW.GLFW_KEY_ESCAPE -> dismissed = true
                    else -> return typeKey(key) || super.keyPressed(key, scanCode, modifiers)
                }
                return true
            }
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                stopEditing()
                return true
            }
            return typeKey(key) || super.keyPressed(key, scanCode, modifiers)
        }
        return super.keyPressed(key, scanCode, modifiers)
    }

    private fun typeKey(key: Int): Boolean {
        if (titleArea.keyPressed(key)) {
            if (!titleArea.focused) bodyArea.focused = true
            return true
        }
        return bodyArea.keyPressed(key)
    }

    override fun charTyped(character: Char, modifiers: Int): Boolean {
        if (editing && (titleArea.charTyped(character) || bodyArea.charTyped(character))) return true
        return super.charTyped(character, modifiers)
    }

    override fun removed() {
        super.removed()
        CaracatronNotesWorld.onChange = null
        editing = false
    }

    private fun notesChanged() {
        val notes = CaracatronNotesWorld.notes
        if (awaitingNew) {
            notes.firstOrNull { it.id !in knownIds }?.let {
                selectedId = it.id
                awaitingNew = false
            }
        }
        if (selected == null) selectedId = null
        layoutText = null
        if (::searchBox.isInitialized) updateList()
        if (selectedId == null) selectedId = listed.firstOrNull()?.id
    }

    private fun startEditing(note: CaracatronNote?) {
        editing = true
        editedId = note?.id.orEmpty()
        titleArea.value = note?.title.orEmpty()
        bodyArea.value = note?.text.orEmpty()
        titleArea.focused = note == null
        bodyArea.focused = note != null
        typedBefore = null
        searchBox.visible = false
        CaracatronPages.playClick()
    }

    private fun stopEditing() {
        editing = false
        titleArea.focused = false
        bodyArea.focused = false
        suggestions = null
        searchBox.visible = true
    }

    private fun save() {
        val title = titleArea.value.trim()
        if (title.isEmpty()) return
        if (editedId.isEmpty()) {
            awaitingNew = true
            knownIds = CaracatronNotesWorld.notes.mapTo(HashSet()) { it.id }
        }
        ClientPlayNetworking.send(CaracatronNotesSavePayload(editedId, title, bodyArea.value))
        stopEditing()
    }

    private fun confirmDelete(note: CaracatronNote) {
        val minecraft = minecraft ?: return
        minecraft.setScreen(ConfirmScreen({ yes ->
            minecraft.setScreen(this)
            if (yes) ClientPlayNetworking.send(CaracatronNotesDeletePayload(note.id))
        }, Component.translatable("$KEY.delete"), Component.translatable("$KEY.delete.confirm", note.title)))
    }

    private fun changeOrder(step: Int): Boolean {
        val next = Order.entries.getOrNull(order.ordinal + step) ?: return true
        order = next
        updateList()
        CaracatronPages.playClick()
        return true
    }

    private fun updateList() {
        val query = CaracatronScreen.normalize(search.trim())
        val matching = CaracatronNotesWorld.notes.filter {
            query.isEmpty() || CaracatronScreen.normalize(it.title).contains(query) || CaracatronScreen.normalize(it.text).contains(query)
        }
        listed = if (order == Order.BY_NAME) matching.sortedBy { CaracatronScreen.normalize(it.title) } else matching
        listScroll.reset()
    }

    private fun layoutOf(text: String): CaracatronNotesText.Layout {
        if (layoutText != text) {
            layoutText = text
            layout = CaracatronNotesText.layout(text, (TEXT_WIDTH / SCALE).toInt())
        }
        return layout
    }

    private fun updateSuggestions() {
        if (!bodyArea.focused) {
            suggestions = null
            typedBefore = null
            return
        }
        val before = bodyArea.split().first
        if (before == typedBefore) return
        typedBefore = before
        suggestions = CaracatronNotesText.suggest(before)
        suggestIndex = 0
        dismissed = false
    }

    private fun activeSuggestions(): CaracatronNotesText.Suggestions? = if (editing && !dismissed && bodyArea.focused) suggestions else null

    private fun acceptSuggestion() {
        val shown = activeSuggestions() ?: return
        val id = shown.matches.getOrNull(suggestIndex) ?: return
        bodyArea.replaceBeforeCursor(shown.length, "\\$id ")
    }

    private fun suggestionAt(x: Double, y: Double): Int {
        val shown = activeSuggestions() ?: return -1
        val boxY = BODY_AREA_Y + BODY_AREA_HEIGHT - shown.matches.size * SUGGEST_ROW - 1
        if (!inside(x, y, BODY_AREA_X, boxY, BODY_AREA_WIDTH, shown.matches.size * SUGGEST_ROW)) return -1
        return ((y - boxY) / SUGGEST_ROW).toInt()
    }

    private fun rowTop(index: Int): Int = LIST_TOP + ROW_TOP_PADDING + index * ROW_STEP - listScroll.offset.toInt()

    private fun rowAt(x: Double, y: Double): Int {
        if (colorSelect.isOver(x, y) || filterSelect.isOverDrawer(x, y) || editing) return -1
        if (!inside(x, y, LIST_X, LIST_TOP, ROW_WIDTH, LIST_BOTTOM - LIST_TOP)) return -1
        val index = ((y - LIST_TOP - ROW_TOP_PADDING + listScroll.offset) / ROW_STEP).toInt()
        val rowY = rowTop(index)
        return if (index in listed.indices && y >= rowY && y < rowY + ROW_HEIGHT) index else -1
    }

    /**
     * Button of the row under the mouse: `1` for edit, `2` for delete, `0` for none.
     */
    private fun buttonAt(x: Double, y: Double): Int {
        val row = rowAt(x, y)
        if (row < 0) return 0
        return when {
            inside(x, y, LIST_X + ROW_EDIT_X - 1, rowTop(row) + 1, ROW_BUTTON_WIDTH, 10) -> 1
            inside(x, y, LIST_X + ROW_DELETE_X - 1, rowTop(row) + 1, ROW_BUTTON_WIDTH + 1, 10) -> 2
            else -> 0
        }
    }

    private fun isOverAddRow(x: Double, y: Double): Boolean {
        if (colorSelect.isOver(x, y) || filterSelect.isOverDrawer(x, y) || editing) return false
        if (!inside(x, y, LIST_X, LIST_TOP, ROW_WIDTH, LIST_BOTTOM - LIST_TOP)) return false
        val rowY = rowTop(listed.size)
        return y >= rowY && y < rowY + ROW_HEIGHT
    }

    /**
     * Item whose icon or name is under the mouse in the open note.
     */
    private fun itemAt(x: Double, y: Double): ResourceLocation? {
        val note = selected ?: return null
        if (editing || colorSelect.isOver(x, y) || !inside(x, y, PANEL_X, VIEW_TOP, PANEL_WIDTH, VIEW_BOTTOM - VIEW_TOP)) return null
        val scroll = contentScroll.offset
        return layoutOf(note.text).atoms.firstOrNull { atom ->
            atom.item != null && inside(
                x,
                y,
                TEXT_X + (atom.x * SCALE).toInt(),
                (TEXT_TOP - scroll + atom.y * SCALE).toInt(),
                (atom.width * SCALE).toInt() + 1,
                (CaracatronNotesText.LINE * SCALE).toInt()
            )
        }?.item
    }

    private fun tinted(context: GuiGraphics, texture: ResourceLocation, x: Float, y: Float, width: Int, height: Int, color: Int) {
        blitk(
            matrixStack = context.pose(),
            texture = texture,
            x = x / SCALE,
            y = y / SCALE,
            width = width,
            height = height,
            red = (color shr 16 and 0xFF) / 255.0f,
            green = (color shr 8 and 0xFF) / 255.0f,
            blue = (color and 0xFF) / 255.0f,
            scale = SCALE
        )
    }

    private fun fit(text: String, maxWidth: Int, bold: Boolean = false): MutableComponent {
        val style = Style.EMPTY.withFont(CobblemonResources.DEFAULT_LARGE).withBold(bold)
        fun width(value: String) = font.width(Component.literal(value).withStyle(style))
        if (width(text) <= maxWidth) return Component.literal(text)
        var end = text.length
        while (end > 0 && width(text.substring(0, end).trimEnd() + ELLIPSIS) > maxWidth) end--
        return Component.literal(text.substring(0, end).trimEnd() + ELLIPSIS)
    }

    private fun icon(context: GuiGraphics, texture: ResourceLocation, x: Float, y: Float) {
        blitk(matrixStack = context.pose(), texture = texture, x = (left + x) / SCALE, y = (top + y) / SCALE, width = 14, height = 14, scale = SCALE)
    }

    private fun arrow(context: GuiGraphics, x: Float, y: Float, pointingUp: Boolean, alpha: Float) {
        val pose = context.pose()
        pose.pushPose()
        pose.translate(left + x, top + y + if (pointingUp) ARROW_HEIGHT * SCALE else 0.0f, 0.0f)
        pose.scale(SCALE, if (pointingUp) -SCALE else SCALE, 1.0f)
        RenderSystem.disableCull()
        blitk(matrixStack = pose, texture = CaracatronColors.icon("select_arrow"), x = 0, y = 0, width = ARROW_WIDTH, height = ARROW_HEIGHT, alpha = alpha)
        RenderSystem.enableCull()
        pose.popPose()
    }

    private fun part(name: String): ResourceLocation = CaracatronColors.part(folder, name)

    private fun inside(x: Double, y: Double, areaX: Int, areaY: Int, areaWidth: Int, areaHeight: Int): Boolean {
        return x >= areaX && x < areaX + areaWidth && y >= areaY && y < areaY + areaHeight
    }
}
