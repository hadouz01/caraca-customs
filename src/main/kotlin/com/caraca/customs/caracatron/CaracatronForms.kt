package com.caraca.customs.caracatron

import com.cobblemon.mod.common.api.pokemon.PokemonProperties
import com.cobblemon.mod.common.pokemon.FormData
import com.cobblemon.mod.common.pokemon.Species
import java.util.Collections
import java.util.WeakHashMap

/**
 * Forms the Caracatron lists in slots of their own, apart from their species: regional forms, like Alolan Sandshrew or
 * the Paldean Tauros, with the same dex number but their own types, spawns and drops. Every other form (Megas, Gmax,
 * cosmetic ones like Vivillon's) stays in its species' slot.
 *
 * Slots are told apart by the form's name, empty for the species' own slot, both on the screen and in the packets.
 *
 * @author hadouz01
 * @since 1.10.4
 */
object CaracatronForms {

    /**
     * Labels Cobblemon gives regional forms.
     */
    private val REGIONAL_LABELS = setOf("alolan_form", "galarian_form", "hisuian_form", "paldean_form")

    /**
     * Regional forms that only show in battle, which Cobblemon doesn't flag on [FormData].
     */
    private val BATTLE_FORMS = setOf("galar-zen")

    /**
     * Form each spawn detail's Pokémon spawns as, worked out once per properties object.
     */
    private val spawnForms: MutableMap<PokemonProperties, String> = Collections.synchronizedMap(WeakHashMap())

    /**
     * Forms of a species listed in slots of their own, in the species file's order.
     *
     * @param species Species to check.
     */
    fun listedForms(species: Species): List<FormData> {
        val standard = species.standardForm.name
        return species.forms.filter { form ->
            form.name != standard && form.labels.any { it in REGIONAL_LABELS } && form.name.lowercase() !in BATTLE_FORMS
        }
    }

    /**
     * Slot a form shows in.
     *
     * @param species Species of the form.
     * @param form Any form of the species.
     * @return The form's name when it has a slot of its own, otherwise empty, the species' slot.
     */
    fun slotOf(species: Species, form: FormData): String {
        return if (listedForms(species).any { it.name == form.name }) form.name else ""
    }

    /**
     * Listed form of a species by its slot name.
     *
     * @param species Species of the form.
     * @param slot Slot name, empty for the species' slot.
     * @return The form, or `null` for the species' slot or a name that isn't listed.
     */
    fun formOf(species: Species, slot: String): FormData? {
        if (slot.isEmpty()) return null
        return listedForms(species).firstOrNull { it.name.equals(slot, ignoreCase = true) }
    }

    /**
     * Slot of the Pokémon a spawn detail makes. Properties like `region_bias=alola` only turn into aspects on a real
     * Pokémon, so one is made from them, then the answer is kept for the next requests.
     *
     * @param species Species the properties spawn.
     * @param properties Properties of the spawn detail or herd member.
     * @return The slot name, empty for the species' slot.
     */
    fun spawnSlotOf(species: Species, properties: PokemonProperties): String {
        if (listedForms(species).isEmpty()) return ""
        return spawnForms.getOrPut(properties) {
            val form = runCatching { properties.create().form }.getOrNull() ?: species.getForm(properties.aspects)
            slotOf(species, form)
        }
    }
}
