package com.caraca.customs.client.gui.caracatron

import com.caraca.customs.caracatron.CaracatronForms
import com.caraca.customs.network.CaracatronMobDrop
import com.cobblemon.mod.common.api.drop.ItemDropEntry
import com.cobblemon.mod.common.pokemon.FormData
import com.cobblemon.mod.common.pokemon.Species
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation

/**
 * Item drops of a species' form, or of the species itself.
 *
 * @property formName Name of the form when its drops differ from the species', `null` for the species' own drops.
 * @property entries Item drops, in the order of the drop table.
 *
 * @author hadouz01
 * @since 1.7.5
 */
data class CaracatronDropGroup(val formName: String?, val entries: List<ItemDropEntry>)

/**
 * Item search of the drops page, built from the drop tables Cobblemon already syncs with the species, plus the native
 * drops of Mobmon's mobs sent when the Caracatron opens, so it never asks the server anything.
 *
 * Each dropped item is indexed once with its name and id, along with the species that drop it, so a search only walks a
 * few hundred items.
 *
 * @param slots Listed slots, in the order of the Caracatron's list: each species, and the regional forms listed apart
 * ([CaracatronForms]) with their form.
 * @param normalize Lowercases a text and strips its accents, the same way species names are searched.
 * @param mobDrops Native drops of Mobmon's mobs, by species, used instead of their empty drop tables.
 *
 * @author hadouz01
 * @since 1.7.5
 */
class CaracatronDropIndex(
    slots: List<Pair<Species, FormData?>>,
    normalize: (String) -> String,
    private val mobDrops: Map<ResourceLocation, List<CaracatronMobDrop>> = emptyMap()
) {

    /**
     * An indexed item.
     *
     * @property id Item id.
     * @property searchText Translated name and id, both lowercase.
     * @property holders Positions in the species list of the species that drop it.
     */
    private class IndexedItem(val id: ResourceLocation, val searchText: String, val holders: IntArray)

    /**
     * Result of a search.
     *
     * @property species Positions in the species list of the species that drop a matching item.
     * @property items Matching items.
     */
    class Result(val species: BooleanArray, val items: Set<ResourceLocation>)

    private val groups: List<List<CaracatronDropGroup>> = slots.map { (species, form) -> groupsOf(species, form) }

    private val items: List<IndexedItem>

    init {
        val holders = LinkedHashMap<ResourceLocation, MutableList<Int>>()
        groups.forEachIndexed { index, speciesGroups ->
            speciesGroups.asSequence().flatMap { it.entries }.map { it.item }.distinct().forEach { item ->
                holders.getOrPut(item) { mutableListOf() } += index
            }
        }
        items = holders.map { (id, positions) ->
            val name = BuiltInRegistries.ITEM.getOptional(id).map { it.description.string }.orElse(id.path)
            IndexedItem(id, "${normalize(name)}\n$id", positions.toIntArray())
        }
    }

    private val speciesCount = slots.size
    private val holderCounts: Map<ResourceLocation, Int> = items.associate { it.id to it.holders.size }
    private var lastQuery: String? = null
    private var lastResult: Result? = null

    /**
     * Gets the drops of the species at a position of the species list.
     *
     * @param index Position in the species list.
     */
    fun dropsAt(index: Int): List<CaracatronDropGroup> = groups.getOrElse(index) { emptyList() }

    /**
     * Counts the listed species that drop an item, for the materials page.
     *
     * @param item Item identifier.
     * @since 1.7.5
     */
    fun holderCount(item: ResourceLocation): Int = holderCounts[item] ?: 0

    /**
     * Scores how much of the searched items a species drops: the best of its matching drops, by average amount times chance,
     * so a sure single drop and a rare stack can be compared.
     *
     * @param index Position in the species list.
     * @param items Searched items.
     */
    fun bestDrop(index: Int, items: Set<ResourceLocation>): Double = bestEntry(index, items)?.let(::score) ?: 0.0

    /**
     * The species' drop entry of the searched items giving the most on average, the one the drops page shows on its slot.
     *
     * @param index Position of the species in the dex sorted list.
     * @param items Items matching the search.
     * @return The entry, or `null` when the species drops none of them.
     */
    fun bestEntry(index: Int, items: Set<ResourceLocation>): ItemDropEntry? {
        return dropsAt(index).asSequence().flatMap { it.entries }.filter { it.item in items }.maxByOrNull(::score)
    }

    private fun score(entry: ItemDropEntry): Double {
        val range = entry.quantityRange
        val amount = if (range != null) (range.first + range.last) / 2.0 else entry.quantity.toDouble()
        return amount * entry.percentage
    }

    /**
     * Finds the items whose name or id contains the query, and the species that drop them. The last search is kept, so
     * redrawing or refiltering with the same text costs nothing.
     *
     * @param query Search text, already lowercase and without accents.
     */
    fun search(query: String): Result {
        if (query == lastQuery) lastResult?.let { return it }
        val marked = BooleanArray(speciesCount)
        val matched = HashSet<ResourceLocation>()
        for (item in items) {
            if (!item.searchText.contains(query)) continue
            matched += item.id
            for (holder in item.holders) marked[holder] = true
        }
        return Result(marked, matched).also {
            lastQuery = query
            lastResult = it
        }
    }

    /**
     * Groups a slot's item drops. A regional form listed apart gets only its own table; a species gets its standard
     * form's first, then every other form with its own drop table that has no slot of its own. A Mobmon mob gets its
     * native drops instead.
     */
    private fun groupsOf(species: Species, form: FormData?): List<CaracatronDropGroup> {
        mobDrops[species.resourceIdentifier]?.let { drops -> return listOf(CaracatronDropGroup(null, drops.map(::entryOf))) }
        if (form != null) return listOf(CaracatronDropGroup(null, itemDrops(form.drops.entries)))
        val base = species.standardForm.drops
        val listed = CaracatronForms.listedForms(species).map { it.name }
        val groups = mutableListOf(CaracatronDropGroup(null, itemDrops(base.entries)))
        species.forms.filter { it.drops !== base && it.name != species.standardForm.name && it.name !in listed }.forEach { other ->
            groups += CaracatronDropGroup(other.name, itemDrops(other.drops.entries))
        }
        return groups.filter { it.formName == null || it.entries.isNotEmpty() }
    }

    private fun itemDrops(entries: List<*>): List<ItemDropEntry> = entries.filterIsInstance<ItemDropEntry>()

    private fun entryOf(drop: CaracatronMobDrop): ItemDropEntry = ItemDropEntry().apply {
        item = drop.item
        percentage = drop.chance
        quantity = drop.min
        quantityRange = if (drop.min != drop.max) drop.min..drop.max else null
    }
}
