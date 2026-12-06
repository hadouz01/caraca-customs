package com.caraca.customs.client.gui.caracatron.notes

import com.caraca.customs.client.gui.caracatron.CaracatronScreen
import net.minecraft.client.Minecraft
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.Items

/**
 * Text of the Notes page: lays a note out in lines, turning each `\namespace:item` into the item's icon and name, and
 * finds the items to suggest while one is being typed.
 *
 * @author hadouz01
 * @since 1.10.10
 */
object CaracatronNotesText {

    /**
     * Height of a line, in the units the text is drawn in (the panel draws them at half size).
     */
    const val LINE = 12

    /**
     * Size of an item's icon in those units.
     */
    const val ICON = 10

    private const val ICON_GAP = 2
    private const val MAX_SUGGESTIONS = 8

    private val ITEM = Regex("\\\\([a-z0-9_.-]+:[a-z0-9_./-]+)")
    private val TYPING = Regex("\\\\([a-z0-9_.:/-]*)$", RegexOption.IGNORE_CASE)

    /**
     * A piece of a line: a bit of text, or an item with its name.
     *
     * @property x Left edge in the layout's units.
     * @property y Top edge in the layout's units.
     * @property width Width in the layout's units.
     * @property text Text to draw, or the item's name.
     * @property item Item shown before the name, `null` for plain text.
     */
    class Atom(val x: Int, val y: Int, val width: Int, val text: String, val item: ResourceLocation?)

    /**
     * Lines of a note.
     *
     * @property atoms Every piece, in reading order.
     * @property height Height of all the lines in the layout's units.
     */
    class Layout(val atoms: List<Atom>, val height: Int)

    /**
     * Item the typing at the end of a text may be naming.
     *
     * @property length Characters of the `\...` being typed, the backslash included.
     * @property matches Items to suggest.
     */
    class Suggestions(val length: Int, val matches: List<ResourceLocation>)

    /**
     * Lays a text out.
     *
     * @param text Body of the note.
     * @param width Width of a line in the layout's units.
     * @return The pieces and the total height.
     */
    fun layout(text: String, width: Int): Layout {
        val font = Minecraft.getInstance().font
        val atoms = mutableListOf<Atom>()
        var y = 0
        text.split('\n').forEach { paragraph ->
            var x = 0
            fun place(piece: String, item: ResourceLocation?, pieceWidth: Int) {
                if (x > 0 && x + pieceWidth > width) {
                    x = 0
                    y += LINE
                }
                atoms += Atom(x, y, pieceWidth, piece, item)
                x += pieceWidth
            }

            var last = 0
            val pieces = mutableListOf<Pair<String, ResourceLocation?>>()
            ITEM.findAll(paragraph).forEach { match ->
                val id = ResourceLocation.tryParse(match.groupValues[1])
                if (id != null && isItem(id)) {
                    pieces += paragraph.substring(last, match.range.first) to null
                    pieces += "" to id
                    last = match.range.last + 1
                }
            }
            pieces += paragraph.substring(last) to null

            pieces.forEach { (plain, item) ->
                if (item != null) {
                    val name = BuiltInRegistries.ITEM.get(item).defaultInstance.hoverName.string
                    place(name, item, ICON + ICON_GAP + font.width(name))
                } else {
                    Regex("\\S+\\s*|\\s+").findAll(plain).forEach { word -> place(word.value, null, font.width(word.value)) }
                }
            }
            y += LINE
        }
        return Layout(atoms, y)
    }

    /**
     * Finds the items to suggest for what's typed right before the cursor, when it starts with a backslash and isn't
     * followed by a space yet.
     *
     * @param beforeCursor Text before the cursor.
     * @return The suggestions, or `null` when no item is being typed.
     */
    fun suggest(beforeCursor: String): Suggestions? {
        val match = TYPING.find(beforeCursor) ?: return null
        val query = CaracatronScreen.normalize(match.groupValues[1])
        if (query.isEmpty()) return null
        val matches = BuiltInRegistries.ITEM.keySet()
            .filter { it.path != "air" && isItem(it) }
            .filter { id ->
                id.toString().contains(query) || CaracatronScreen.normalize(BuiltInRegistries.ITEM.get(id).defaultInstance.hoverName.string).contains(query)
            }
            .sortedWith(compareBy({ !it.toString().startsWith(query) && !it.path.startsWith(query) }, { it.toString() }))
            .take(MAX_SUGGESTIONS)
        return if (matches.isEmpty()) null else Suggestions(match.value.length, matches)
    }

    private fun isItem(id: ResourceLocation): Boolean {
        return BuiltInRegistries.ITEM.containsKey(id) && BuiltInRegistries.ITEM.get(id) != Items.AIR
    }
}
