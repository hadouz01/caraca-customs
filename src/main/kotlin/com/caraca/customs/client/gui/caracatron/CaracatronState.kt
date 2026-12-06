package com.caraca.customs.client.gui.caracatron

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.resources.ResourceLocation
import java.nio.file.Files

/**
 * What the Caracatron remembers between uses on this client, kept in `config/caraca_customs/caracatron_state.json`
 * apart from the mod config, so a server's settings never touch it: the last page, each page's search, the selected
 * species and item, their open tabs, the Wiki's open guide and drawers and the mouse wheel locks.
 *
 * @author hadouz01
 * @since 1.7.6
 */
object CaracatronState {

    private const val LAST_PAGE = "lastPage"
    private const val SEARCHES = "searches"
    private const val SPECIES = "species"
    private const val FORM = "form"
    private const val MATERIAL = "material"
    private const val SPAWN_TAB = "spawnTab"
    private const val MATERIAL_TAB = "materialTab"
    private const val COLOR_LOCKED = "colorLocked"
    private const val WHEEL_LOCKED = "wheelLocked"
    private const val WIKI = "wiki"
    private const val WIKI_GUIDE = "guide"
    private const val WIKI_SEARCH = "search"
    private const val WIKI_FILTER = "filter"
    private const val WIKI_EXPANDED = "expanded"

    private val file = FabricLoader.getInstance().configDir.resolve("caraca_customs").resolve("caracatron_state.json")

    private val json: JsonObject? = runCatching { JsonParser.parseString(Files.readString(file)).asJsonObject }.getOrNull()

    /**
     * Page the Caracatron was on when it was last closed, the one it opens on next time.
     */
    var lastPage: CaracatronPage = string(LAST_PAGE)?.let(CaracatronPage::byKey) ?: CaracatronPage.CARACA
        set(value) {
            if (field == value) return
            field = value
            save()
        }

    /**
     * Whether the screen color lock is on, so the mouse wheel over the color select doesn't change the color. Turning
     * on [wheelLocked] turns it on too, and it can't be turned off while that one is on.
     */
    var colorLocked: Boolean = runCatching { json?.get(COLOR_LOCKED)?.asBoolean }.getOrNull() ?: false
        set(value) {
            if (field == value || (!value && wheelLocked)) return
            field = value
            save()
        }

    /**
     * Whether the mouse wheel shortcuts are off: switching pages, filters and colors with the wheel. Lists still scroll.
     */
    var wheelLocked: Boolean = runCatching { json?.get(WHEEL_LOCKED)?.asBoolean }.getOrNull() ?: false
        set(value) {
            if (field == value) return
            field = value
            if (value) colorLocked = true
            save()
        }

    /**
     * Whether the mouse wheel can't change the screen color, through either lock.
     */
    val colorWheelLocked: Boolean get() = colorLocked || wheelLocked

    /**
     * Search text of each page the last time the Caracatron was closed.
     */
    var searches: Map<CaracatronPage, String> = readSearches()
        private set

    /**
     * Species selected the last time the Caracatron was closed.
     */
    var species: ResourceLocation? = string(SPECIES)?.let(ResourceLocation::tryParse)
        private set

    /**
     * Regional form of [species] selected the last time, empty for the species' own slot.
     */
    var form: String = string(FORM).orEmpty()
        private set

    /**
     * Item selected on the materials page the last time the Caracatron was closed.
     */
    var material: ResourceLocation? = string(MATERIAL)?.let(ResourceLocation::tryParse)
        private set

    /**
     * Spawn tab open the last time the Caracatron was closed.
     */
    var spawnTab: String? = string(SPAWN_TAB)
        private set

    /**
     * Materials tab open the last time the Caracatron was closed.
     */
    var materialTab: String? = string(MATERIAL_TAB)
        private set

    /**
     * What the Wiki page showed when it last closed.
     *
     * @property guide Id of the open guide.
     * @property search Search text.
     * @property filter Filter in use ([com.caraca.customs.client.gui.caracatron.wiki.CaracatronWikiFilter.key]).
     * @property expanded Open tiers and drawers.
     */
    data class WikiMemory(val guide: String?, val search: String, val filter: String?, val expanded: Set<String>)

    /**
     * The Wiki page the last time it closed.
     */
    var wiki: WikiMemory = readWiki()
        private set

    /**
     * Remembers what the Wiki page shows as it closes.
     *
     * @param memory Open guide, search, filter and drawers.
     */
    fun rememberWiki(memory: WikiMemory) {
        if (memory == wiki) return
        wiki = memory
        save()
    }

    /**
     * Remembers the searches, selections and tabs of a Caracatron that's closing.
     *
     * @param searches Search text of each page.
     * @param species Selected species.
     * @param form Selected regional form, empty for the species' own slot.
     * @param material Selected item of the materials page.
     * @param spawnTab Open spawn tab.
     * @param materialTab Open materials tab.
     */
    fun remember(
        searches: Map<CaracatronPage, String>,
        species: ResourceLocation?,
        form: String,
        material: ResourceLocation?,
        spawnTab: String,
        materialTab: String
    ) {
        this.searches = searches.filterValues { it.isNotEmpty() }
        this.species = species
        this.form = form
        this.material = material
        this.spawnTab = spawnTab
        this.materialTab = materialTab
        save()
    }

    private fun string(key: String): String? = runCatching { json?.get(key)?.asString }.getOrNull()

    private fun readWiki(): WikiMemory {
        val saved = runCatching { json?.getAsJsonObject(WIKI) }.getOrNull() ?: return WikiMemory(null, "", null, emptySet())
        fun text(key: String) = runCatching { saved.get(key)?.asString }.getOrNull()
        val expanded = runCatching { saved.getAsJsonArray(WIKI_EXPANDED)?.mapTo(HashSet()) { it.asString } }.getOrNull().orEmpty()
        return WikiMemory(text(WIKI_GUIDE), text(WIKI_SEARCH).orEmpty(), text(WIKI_FILTER), expanded)
    }

    private fun readSearches(): Map<CaracatronPage, String> {
        val saved = runCatching { json?.getAsJsonObject(SEARCHES) }.getOrNull() ?: return emptyMap()
        return CaracatronPage.entries.mapNotNull { page -> runCatching { saved.get(page.key)?.asString }.getOrNull()?.let { page to it } }.toMap()
    }

    private fun save() {
        runCatching {
            val out = JsonObject()
            out.addProperty(LAST_PAGE, lastPage.key)
            out.addProperty(COLOR_LOCKED, colorLocked)
            out.addProperty(WHEEL_LOCKED, wheelLocked)
            out.add(SEARCHES, JsonObject().apply { searches.forEach { (page, text) -> addProperty(page.key, text) } })
            species?.let { out.addProperty(SPECIES, it.toString()) }
            if (form.isNotEmpty()) out.addProperty(FORM, form)
            material?.let { out.addProperty(MATERIAL, it.toString()) }
            spawnTab?.let { out.addProperty(SPAWN_TAB, it) }
            materialTab?.let { out.addProperty(MATERIAL_TAB, it) }
            out.add(WIKI, JsonObject().apply {
                wiki.guide?.let { addProperty(WIKI_GUIDE, it) }
                addProperty(WIKI_SEARCH, wiki.search)
                wiki.filter?.let { addProperty(WIKI_FILTER, it) }
                add(WIKI_EXPANDED, JsonArray().apply { wiki.expanded.sorted().forEach(::add) })
            })
            Files.createDirectories(file.parent)
            Files.writeString(file, out.toString())
        }
    }
}
