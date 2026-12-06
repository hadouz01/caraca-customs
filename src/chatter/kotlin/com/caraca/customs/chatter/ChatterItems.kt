package com.caraca.customs.chatter

import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.pokemon.stats.ItemEvSource
import com.cobblemon.mod.common.pokemon.Pokemon
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import java.util.UUID

/**
 * Items a Pokémon holds and items used on it, in groups lines can ask for:
 *
 * - `held` / `held_group`: the item it holds, by id path and group ([heldGroupsOf]), like `leftovers` or `berry_heal`.
 * - `used` / `used_group` with the `item_used` event: an item just used on it ([usedGroupsOf]), like `rare_candy`,
 *   `exp_candy`, `potion`, `revive`, `status_heal`, `berry`, `vitamin`, `feather`, `bottle_cap` or `mint`, and `held_given`
 *   when it was just given an item to hold.
 *
 * Candies, healing, vitamins and feathers, Bottle Caps and held items come from Cobblemon's events; mints are noticed
 * when the Pokémon's minted nature changes. `{held}` and `{used}` are the items' names.
 *
 * @author hadouz01
 * @since 1.8.0
 */
object ChatterItems {

    private val HEAL_BERRIES = setOf("oran", "sitrus", "figy", "wiki", "mago", "aguav", "iapapa", "enigma", "berry_juice")
    private val STATUS_BERRIES = setOf("cheri", "chesto", "pecha", "rawst", "aspear", "persim", "lum", "leppa")
    private val PINCH_BERRIES = setOf(
        "liechi", "ganlon", "salac", "petaya", "apicot", "lansat", "starf", "micle", "custap", "jaboca", "rowap", "kee", "maranga"
    )
    private val RESIST_BERRIES = setOf(
        "occa", "passho", "wacan", "rindo", "yache", "chople", "kebia", "shuca", "coba", "payapa", "tanga", "charti", "kasib", "haban",
        "colbur", "babiri", "chilan", "roseli"
    )
    private val EV_BERRIES = setOf("pomeg", "kelpsy", "qualot", "hondew", "grepa", "tamato")
    private val HELD = mapOf(
        "exp" to setOf("lucky_egg", "exp_share"),
        "recovery" to setOf("leftovers", "black_sludge", "shell_bell", "big_root"),
        "choice" to setOf("choice_band", "choice_specs", "choice_scarf"),
        "focus" to setOf("focus_sash", "focus_band"),
        "power" to setOf("life_orb", "expert_belt", "muscle_band", "wise_glasses"),
        "type_boost" to setOf(
            "charcoal", "mystic_water", "miracle_seed", "magnet", "never_melt_ice", "black_belt", "poison_barb", "soft_sand",
            "sharp_beak", "twisted_spoon", "silver_powder", "hard_stone", "spell_tag", "dragon_fang", "black_glasses", "metal_coat",
            "silk_scarf", "fairy_feather"
        ),
        "everstone" to setOf("everstone"),
        "eviolite" to setOf("eviolite"),
        "defense" to setOf("rocky_helmet", "assault_vest", "protective_pads", "safety_goggles"),
        "speed" to setOf("quick_claw", "quick_powder"),
        "training" to setOf("power_weight", "power_bracer", "power_belt", "power_lens", "power_band", "power_anklet", "macho_brace"),
        "luck" to setOf("amulet_coin", "soothe_bell", "luck_incense", "cleanse_tag"),
        "escape" to setOf("smoke_ball", "shed_shell", "eject_button", "red_card"),
        "herb" to setOf("mental_herb", "white_herb", "power_herb", "mirror_herb"),
        "aim" to setOf("scope_lens", "razor_claw", "wide_lens", "zoom_lens"),
        "flinch" to setOf("kings_rock", "razor_fang"),
        "balloon" to setOf("air_balloon"),
        "boots" to setOf("heavy_duty_boots")
    )
    private val USED = mapOf(
        "rare_candy" to setOf("rare_candy"),
        "potion" to setOf(
            "potion", "super_potion", "hyper_potion", "max_potion", "full_restore", "berry_juice", "remedy", "fine_remedy", "superb_remedy",
            "energy_root", "heal_powder", "medicinal_brew"
        ),
        "revive" to setOf("revive", "max_revive", "revival_herb"),
        "status_heal" to setOf("antidote", "awakening", "burn_heal", "ice_heal", "paralyze_heal", "full_heal"),
        "vitamin" to setOf("hp_up", "protein", "iron", "calcium", "zinc", "carbos"),
        "bottle_cap" to setOf("bottle_cap", "gold_bottle_cap")
    )

    private val mints = HashMap<UUID, String>()

    /**
     * Starts listening to items used on Pokémon and given to them.
     */
    fun register() {
        CobblemonEvents.EXPERIENCE_CANDY_USE_POST.subscribe(Priority.LOWEST) { used(it.pokemon, ItemStack(it.item)) }
        CobblemonEvents.POKEMON_HEALED.subscribe(Priority.LOWEST) { event ->
            (event.source as? Item)?.let { if (!event.isCanceled) used(event.pokemon, ItemStack(it)) }
        }
        CobblemonEvents.EV_GAINED_EVENT_POST.subscribe(Priority.LOWEST) { event ->
            (event.source as? ItemEvSource)?.let { used(event.pokemon, it.stack.copy()) }
        }
        CobblemonEvents.HYPER_TRAINED_IV_POST.subscribe(Priority.LOWEST) { used(it.pokemon, null, setOf("bottle_cap")) }
        CobblemonEvents.HELD_ITEM_POST.subscribe(Priority.LOWEST) { event ->
            if (!event.received.isEmpty) used(event.pokemon, event.received.copy(), setOf("held_given"))
        }
    }

    /**
     * Notices a mint: the first time it's called for a Pokémon it only learns its minted nature, after that a new one
     * counts as a mint used on it.
     *
     * @param pokemon Pokémon to check.
     */
    fun checkMint(pokemon: Pokemon) {
        val minted = pokemon.mintedNature?.name?.path.orEmpty()
        val before = mints.put(pokemon.uuid, minted)
        if (before != null && before != minted && minted.isNotEmpty()) used(pokemon, null, setOf("mint"))
    }

    /**
     * Forgets a Pokémon's minted nature, when its trainer leaves.
     *
     * @param pokemon Id of the Pokémon.
     */
    fun forget(pokemon: UUID) {
        mints -= pokemon
    }

    /**
     * What `held` and `held_group` ask about the item a Pokémon holds; empty when it holds nothing.
     *
     * @param pokemon Pokémon to read.
     */
    fun heldValuesOf(pokemon: Pokemon): Map<String, Set<String>> {
        val stack = pokemon.heldItem()
        if (stack.isEmpty) return mapOf("held" to setOf("nothing"), "held_group" to setOf("nothing"))
        val path = BuiltInRegistries.ITEM.getKey(stack.item).path
        return mapOf("held" to setOf(path), "held_group" to heldGroupsOf(path))
    }

    /**
     * Groups of a held item: `berry` plus `berry_heal`, `berry_status`, `berry_pinch`, `berry_resist`, `berry_ev` or
     * `berry_other`; or one of the [HELD] groups; always `item` too.
     *
     * @param path Item id path.
     */
    fun heldGroupsOf(path: String): Set<String> {
        val groups = hashSetOf("item")
        if (path.endsWith("_berry") || path == "berry_juice") {
            val berry = path.removeSuffix("_berry")
            groups += "berry"
            groups += when (berry) {
                in HEAL_BERRIES -> "berry_heal"
                in STATUS_BERRIES -> "berry_status"
                in PINCH_BERRIES -> "berry_pinch"
                in RESIST_BERRIES -> "berry_resist"
                in EV_BERRIES -> "berry_ev"
                else -> "berry_other"
            }
        }
        HELD.forEach { (group, items) -> if (path in items) groups += group }
        return groups
    }

    /**
     * Groups of an item used on a Pokémon: the [USED] groups, `exp_candy` for experience candies, `berry`, `feather`
     * (the stat feathers) and `mint`; always `item` too.
     *
     * @param path Item id path.
     */
    fun usedGroupsOf(path: String): Set<String> {
        val groups = hashSetOf("item")
        USED.forEach { (group, items) -> if (path in items) groups += group }
        if (path.startsWith("exp_candy")) groups += "exp_candy"
        if (path.endsWith("_berry")) groups += "berry"
        if (path.endsWith("_feather") && path != "fairy_feather") groups += "feather"
        if (path.endsWith("_mint")) groups += "mint"
        return groups
    }

    private fun used(pokemon: Pokemon, stack: ItemStack?, groups: Set<String> = emptySet()) {
        val path = stack?.let { BuiltInRegistries.ITEM.getKey(it.item).path }
        val values = mapOf(
            "used" to setOfNotNull(path),
            "used_group" to (path?.let(::usedGroupsOf).orEmpty() + groups)
        )
        ChatterSpeaker.reactToItem(pokemon, stack, values)
    }
}
