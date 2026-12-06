package com.caraca.customs.caracatron

import com.caraca.customs.mixin.caracatron.SmithingTransformRecipeAccessor
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.mojang.serialization.JsonOps
import net.minecraft.core.HolderLookup
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.RegistryOps
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.Ingredient
import net.minecraft.world.item.crafting.Recipe
import net.minecraft.world.item.crafting.RecipeSerializer
import net.minecraft.world.item.crafting.SmithingTransformRecipe

/**
 * Reads the ingredients and result of any recipe, modded ones included. Most recipes hand them out themselves, but the
 * smithing table and many mods' own recipe types give no ingredients (or no result) until something is crafted, so
 * those are read from the recipe's slots or, as a last try, from the recipe written back to JSON with its own codec.
 *
 * @author hadouz01
 * @since 1.8.1
 */
object CaracatronRecipeParts {

    private val RESULT_KEYS = listOf("result", "output")

    /**
     * Ingredients of a recipe in its own order, empty slots included when the recipe has them.
     *
     * @param recipe Any recipe.
     * @param registries Registries of the running game, for the JSON fallback.
     */
    fun ingredientsOf(recipe: Recipe<*>, registries: HolderLookup.Provider): List<Ingredient> {
        if (recipe is SmithingTransformRecipe) {
            val slots = recipe as SmithingTransformRecipeAccessor
            return listOf(slots.`caraca$getTemplate`(), slots.`caraca$getBase`(), slots.`caraca$getAddition`())
        }
        val own = recipe.ingredients
        if (own.any { !it.isEmpty }) return own
        val json = jsonOf(recipe, registries) ?: return own
        val ops = RegistryOps.create(JsonOps.INSTANCE, registries)
        val found = mutableListOf<Ingredient>()
        json.entrySet().filter { (key, _) -> key !in RESULT_KEYS }.forEach { (_, value) -> collect(value, ops, found) }
        return found
    }

    /**
     * Item a recipe makes, or an empty stack when it can't tell (like fireworks, which depend on what's crafted).
     *
     * @param recipe Any recipe.
     * @param registries Registries of the running game.
     */
    fun resultOf(recipe: Recipe<*>, registries: HolderLookup.Provider): ItemStack {
        val own = runCatching { recipe.getResultItem(registries) }.getOrNull()
        if (own != null && !own.isEmpty) return own
        val json = jsonOf(recipe, registries) ?: return ItemStack.EMPTY
        val ops = RegistryOps.create(JsonOps.INSTANCE, registries)
        val value = RESULT_KEYS.firstNotNullOfOrNull { json.get(it) } ?: return ItemStack.EMPTY
        if (value.isJsonPrimitive) {
            val item = ResourceLocation.tryParse(value.asString)?.let { BuiltInRegistries.ITEM.getOptional(it).orElse(null) }
            return item?.let(::ItemStack) ?: ItemStack.EMPTY
        }
        return ItemStack.CODEC.parse(ops, value).result().orElse(ItemStack.EMPTY)
    }

    /**
     * Keeps every piece of the JSON that reads as an ingredient. Lists are read item by item, since a list read as one
     * ingredient would mean "any of these" instead of one slot each.
     */
    private fun collect(value: JsonElement, ops: RegistryOps<JsonElement>, found: MutableList<Ingredient>) {
        when {
            value.isJsonArray -> value.asJsonArray.forEach { collect(it, ops, found) }
            value.isJsonObject -> {
                val ingredient = Ingredient.CODEC_NONEMPTY.parse(ops, value).result().orElse(null)
                if (ingredient != null) found += ingredient
                else value.asJsonObject.entrySet().filter { (key, _) -> key !in RESULT_KEYS }.forEach { (_, inner) -> collect(inner, ops, found) }
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun jsonOf(recipe: Recipe<*>, registries: HolderLookup.Provider): JsonObject? {
        val serializer = recipe.serializer as RecipeSerializer<Recipe<*>>
        val ops = RegistryOps.create(JsonOps.INSTANCE, registries)
        return runCatching { serializer.codec().codec().encodeStart(ops, recipe).result().orElse(null) as? JsonObject }.getOrNull()
    }
}
