package com.caraca.customs.caracatron

import com.caraca.customs.network.CaracatronItemSource
import com.caraca.customs.network.CaracatronRecipe
import com.caraca.customs.network.CaracatronSnackIngredient
import com.cobblemon.mod.common.api.berry.Berries
import com.cobblemon.mod.common.api.berry.Berry
import com.cobblemon.mod.common.api.berry.spawncondition.AllBiomeCondition
import com.cobblemon.mod.common.item.crafting.CookingPotRecipe
import com.cobblemon.mod.common.item.crafting.CookingPotRecipeBase
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.minecraft.core.HolderLookup
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.MinecraftServer
import net.minecraft.tags.BiomeTags
import net.minecraft.world.item.crafting.CraftingRecipe
import net.minecraft.world.item.crafting.Ingredient
import net.minecraft.world.item.crafting.Recipe
import net.minecraft.world.item.crafting.RecipeHolder
import net.minecraft.world.item.crafting.RecipeType
import net.minecraft.world.item.crafting.ShapedRecipe

/**
 * Works out how to get the items of the Caracatron's snack tab and materials page. It runs on the server, since
 * Cobblemon doesn't send berry spawn rules to the client.
 * Berries list the Overworld biomes their groves grow in and the berries that mutate into them. Every item also gets
 * every recipe making it, the main one first, from a recipe index rebuilt on every datapack reload. Smithing table and
 * modded recipe types are read through [CaracatronRecipeParts].
 *
 * @author hadouz01
 * @since 1.7.4
 */
object CaracatronItemSources {

    private const val GRID_SIZE = 3
    private const val MAX_ALTERNATIVES = 128

    private var recipes: Map<ResourceLocation, List<Recipe<*>>>? = null

    /**
     * Drops the recipe index on every datapack reload and server stop, so it's built again from the new recipes.
     */
    fun register() {
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register { _, _, _ -> recipes = null }
        ServerLifecycleEvents.SERVER_STOPPED.register { recipes = null }
    }

    /**
     * Builds where each of these items comes from.
     *
     * @param items Item identifiers, in the order they're sent.
     * @param server Running server, for its biomes and recipes.
     * @return One source per item.
     */
    fun sourcesOf(items: Collection<ResourceLocation>, server: MinecraftServer): List<CaracatronItemSource> {
        val wanted = items.distinct()
        val recipes = recipesFor(wanted, server)
        return wanted.map { item -> sourceOf(item, recipes[item].orEmpty(), server) }
    }

    /**
     * Ingredients of a recipe, each one counted by how many slots take it, in the recipe's order. Tag ingredients show
     * their first item.
     *
     * @param recipe Any recipe.
     * @param registries Registries of the running server.
     * @return The ingredients and their counts.
     */
    fun ingredientsOf(recipe: Recipe<*>, registries: HolderLookup.Provider): List<CaracatronSnackIngredient> {
        val counts = linkedMapOf<ResourceLocation, Int>()
        val foods = HashSet<ResourceLocation>()
        CaracatronRecipeParts.ingredientsOf(recipe, registries).filterNot { it.isEmpty }.forEach { ingredient ->
            val first = ingredient.items.firstOrNull()?.let { BuiltInRegistries.ITEM.getKey(it.item) } ?: return@forEach
            counts.merge(first, 1, Int::plus)
            if (onlyFoods(ingredient)) foods += first
        }
        return counts.map { (item, count) -> CaracatronSnackIngredient(item, count, item in foods) }
    }

    private fun onlyFoods(ingredient: Ingredient): Boolean = ingredient.items.size > 1 && ingredient.items.count { it.has(DataComponents.FOOD) } * 2 > ingredient.items.size

    private fun alternativesOf(ingredient: Ingredient): List<ResourceLocation> {
        if (ingredient.isEmpty || ingredient.items.size < 2) return emptyList()
        return ingredient.items.map { BuiltInRegistries.ITEM.getKey(it.item) }.distinct().take(MAX_ALTERNATIVES)
    }

    private fun sourceOf(item: ResourceLocation, recipes: List<Recipe<*>>, server: MinecraftServer): CaracatronItemSource {
        val berry = Berries.getByIdentifier(item)
        val growsEverywhere = berry?.spawnConditions?.any { it is AllBiomeCondition } == true

        return CaracatronItemSource(
            item = item,
            growsEverywhere = growsEverywhere,
            biomes = if (berry == null || growsEverywhere) emptyList() else naturalBiomes(berry, server),
            mutations = berry?.let(::mutationsInto).orEmpty(),
            recipes = recipes.map { recipeOf(it, server.registryAccess()) }
        )
    }

    /**
     * Writes a recipe for the client: its type, counted ingredients, grid and how many items it makes.
     *
     * @param recipe Any recipe.
     * @param registries Registries of the running server, read for the result.
     */
    fun recipeOf(recipe: Recipe<*>, registries: HolderLookup.Provider): CaracatronRecipe {
        val (width, grid, alternatives) = gridOf(recipe, registries)
        val type = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.type)?.toString().orEmpty()
        val count = CaracatronRecipeParts.resultOf(recipe, registries).count.coerceAtLeast(1)
        return CaracatronRecipe(type, ingredientsOf(recipe, registries), width, grid, count, alternatives)
    }

    /**
     * Lays a recipe out as a grid. Crafting table and Campfire Pot recipes always fill a 3 × 3 grid: shaped ones keep
     * their layout from the top left, shapeless ones fill it in order. Other recipes list their ingredients in rows of 3,
     * so a furnace recipe is a single slot and a smithing table one is a row of three. Tag ingredients show their first item, and the slot also carries every item it accepts so the client can go through them.
     *
     * @return The grid's width and its slots, row by row.
     */
    private fun gridOf(recipe: Recipe<*>, registries: HolderLookup.Provider): Triple<Int, List<ResourceLocation?>, List<List<ResourceLocation>>> {
        val ingredients = CaracatronRecipeParts.ingredientsOf(recipe, registries)
        val slots = ingredients.map { ingredient ->
            if (ingredient.isEmpty) null else ingredient.items.firstOrNull()?.let { BuiltInRegistries.ITEM.getKey(it.item) }
        }
        val alternatives = ingredients.map(::alternativesOf)
        if (recipe !is CraftingRecipe && recipe !is CookingPotRecipeBase) {
            val filled = slots.indices.filter { slots[it] != null }
            return Triple(filled.size.coerceIn(1, GRID_SIZE), filled.map { slots[it] }, filled.map { alternatives[it] })
        }

        val grid = arrayOfNulls<ResourceLocation>(GRID_SIZE * GRID_SIZE)
        val grouped = Array(grid.size) { emptyList<ResourceLocation>() }
        val shapedWidth = shapedWidthOf(recipe)
        if (shapedWidth > 0) {
            slots.indices.forEach { index ->
                val place = index / shapedWidth * GRID_SIZE + index % shapedWidth
                grid[place] = slots[index]
                grouped[place] = alternatives[index]
            }
        } else {
            slots.indices.filter { slots[it] != null }.take(grid.size).forEachIndexed { place, index ->
                grid[place] = slots[index]
                grouped[place] = alternatives[index]
            }
        }
        return Triple(GRID_SIZE, grid.toList(), grouped.toList())
    }

    private fun shapedWidthOf(recipe: Recipe<*>): Int = when (recipe) {
        is ShapedRecipe -> recipe.width
        is CookingPotRecipe -> recipe.pattern.width()
        else -> 0
    }

    /**
     * Overworld biomes where any of the berry's spawn conditions lets its grove generate.
     */
    private fun naturalBiomes(berry: Berry, server: MinecraftServer): List<ResourceLocation> {
        if (berry.spawnConditions.isEmpty()) return emptyList()
        val biomes = server.registryAccess().registryOrThrow(Registries.BIOME)
        return biomes.getTagOrEmpty(BiomeTags.IS_OVERWORLD)
            .filter { holder -> berry.spawnConditions.any { it.canSpawn(berry, holder) } }
            .mapNotNull { holder -> holder.unwrapKey().orElse(null)?.location() }
            .distinct()
    }

    /**
     * Pairs of berries that mutate into this one, each pair listed once whatever berry holds the mutation.
     */
    private fun mutationsInto(result: Berry): List<Pair<ResourceLocation, ResourceLocation>> {
        return Berries.all()
            .flatMap { berry ->
                berry.mutations.filterValues { it == result.identifier }.keys.map { partner -> itemOf(berry.identifier) to itemOf(partner) }
            }
            .map { (first, second) -> if (first.toString() <= second.toString()) first to second else second to first }
            .distinct()
    }

    /**
     * Items of the berries that grow naturally in the world, the ones with any spawn condition. The others only come from
     * mutations.
     */
    fun naturalBerries(): Set<ResourceLocation> {
        return Berries.all().filter { it.spawnConditions.isNotEmpty() }.mapTo(HashSet()) { itemOf(it.identifier) }
    }

    private fun itemOf(berry: ResourceLocation): ResourceLocation {
        return Berries.getByIdentifier(berry)?.item()?.let { BuiltInRegistries.ITEM.getKey(it) } ?: berry
    }

    /**
     * Gets the first recipe making each of these items, from the recipe index.
     *
     * @return Each item that has a recipe, mapped to it.
     */
    private fun recipesFor(items: List<ResourceLocation>, server: MinecraftServer): Map<ResourceLocation, List<Recipe<*>>> {
        val index = recipes ?: buildRecipes(server).also { recipes = it }
        return items.mapNotNull { item -> index[item]?.let { item to it } }.toMap()
    }

    /**
     * Indexes, in a single pass over the recipes, every recipe making each item: crafting table recipes first, shaped
     * before shapeless, then by id. So the custom Poké Balls start with their apricorn and tier material recipe, before
     * the color mixes and the conversions from Cobblemon's balls.
     */
    private fun buildRecipes(server: MinecraftServer): Map<ResourceLocation, List<Recipe<*>>> {
        val registries = server.registryAccess()
        val order = compareBy<RecipeHolder<*>>(
            { if (it.value().type == RecipeType.CRAFTING) 0 else 1 },
            { if (shapedWidthOf(it.value()) > 0) 0 else 1 },
            { it.id().toString() }
        )
        return server.recipeManager.recipes
            .filter { holder -> CaracatronRecipeParts.ingredientsOf(holder.value(), registries).any { !it.isEmpty } }
            .mapNotNull { holder ->
                val result = CaracatronRecipeParts.resultOf(holder.value(), registries).takeUnless { it.isEmpty }
                    ?: return@mapNotNull null
                BuiltInRegistries.ITEM.getKey(result.item) to holder
            }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, holders) -> holders.sortedWith(order).map { it.value() } }
    }
}
