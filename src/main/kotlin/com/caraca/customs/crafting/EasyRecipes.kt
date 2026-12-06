package com.caraca.customs.crafting

import com.caraca.customs.config.DynamicConfig
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import net.minecraft.resources.ResourceLocation

/**
 * Easier recipes for Cobblemon's Healing Machine and PC, each turned on in the config. They take the place of
 * Cobblemon's recipe when the datapacks load, so the recipe book, recipe viewers and the Caracatron show them too.
 *
 * @author hadouz01
 * @since 1.10.3
 */
object EasyRecipes {

    private val HEALING_MACHINE = ResourceLocation.fromNamespaceAndPath("cobblemon", "healing_machine")
    private val PC = ResourceLocation.fromNamespaceAndPath("cobblemon", "pc")

    private const val COPPER = "c:ingots/copper"

    /**
     * Swaps the Healing Machine and PC recipes for the easy ones turned on, before the recipe JSONs are parsed.
     *
     * @param recipes Every recipe JSON, by id.
     */
    @JvmStatic
    fun apply(recipes: Map<ResourceLocation, JsonElement>) {
        val data = DynamicConfig.data
        if (data.easyHealingMachineRecipe) {
            replace(recipes, HEALING_MACHINE, listOf("CCC", "CHC", "CCC"), mapOf('C' to tag(COPPER), 'H' to item("cobblemon:medicinal_leek")))
        }
        if (data.easyPcRecipe) {
            replace(recipes, PC, listOf("CGC", "C C", "SCS"), mapOf('C' to tag(COPPER), 'G' to item("minecraft:glass"), 'S' to item("minecraft:stone")))
        }
    }

    private fun replace(recipes: Map<ResourceLocation, JsonElement>, id: ResourceLocation, pattern: List<String>, key: Map<Char, JsonObject>) {
        val recipe = recipes[id] as? JsonObject ?: return
        if (recipe.get("type")?.asString != "minecraft:crafting_shaped") return
        recipe.add("pattern", JsonArray().apply { pattern.forEach { add(JsonPrimitive(it)) } })
        recipe.add("key", JsonObject().apply { key.forEach { (symbol, ingredient) -> add(symbol.toString(), ingredient) } })
    }

    private fun item(id: String): JsonObject = JsonObject().apply { addProperty("item", id) }

    private fun tag(id: String): JsonObject = JsonObject().apply { addProperty("tag", id) }
}
