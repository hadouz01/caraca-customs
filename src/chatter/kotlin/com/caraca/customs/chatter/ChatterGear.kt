package com.caraca.customs.chatter

import com.cobblemon.mod.common.item.PokeBallItem
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.tags.ItemTags
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.BowItem
import net.minecraft.world.item.CrossbowItem
import net.minecraft.world.item.ElytraItem
import net.minecraft.world.item.FishingRodItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.MaceItem
import net.minecraft.world.item.ShieldItem
import net.minecraft.world.item.TridentItem

/**
 * What a trainer wears and holds, for the `trainer_` conditions:
 *
 * - `trainer_hand` / `trainer_offhand`: what's in each hand: sword, axe, pickaxe, shovel, hoe, bow, crossbow, trident,
 *   mace, shield, fishing_rod, poke_ball, food, torch, block, empty or other; `trainer_hand_material` its material
 *   ([MATERIALS]), like `wooden` or `netherite`.
 * - `trainer_armor`: materials of the armor worn, plus `elytra` and `pumpkin`; `trainer_armor_full` the material of a
 *   whole set, or `none` with nothing on; `trainer_armor_worn` the slots with something (head, chest, legs, feet);
 *   `trainer_armor_state`: `damaged` (a piece with a quarter of its durability left or less) and `enchanted`.
 * - `trainer_ball`: groups of a Poké Ball in hand ([BALLS]), like `master`, `speed` or `care`.
 * - `trainer_accessory`: groups of the accessories worn with the Accessories mod, like `ring` or `cape`.
 *
 * `{trainer_item}`, `{trainer_ball}` and `{trainer_accessory}` name them ([namesOf]).
 *
 * @author hadouz01
 * @since 1.8.0
 */
object ChatterGear {

    private const val DAMAGED_SHARE = 0.25
    private val MATERIALS = listOf("netherite", "diamond", "golden", "iron", "chainmail", "stone", "wooden", "leather", "turtle", "copper")
    private val BALLS = linkedMapOf(
        "master" to listOf("master"),
        "top" to listOf("ultra", "beast"),
        "good" to listOf("great"),
        "speed" to listOf("quick", "fast"),
        "dark" to listOf("dusk", "moon"),
        "water" to listOf("net", "dive", "lure"),
        "care" to listOf("heal", "luxury", "friend", "love", "soothe"),
        "strength" to listOf("heavy", "level", "timer", "repeat", "nest"),
        "special" to listOf("cherish", "dream", "safari", "sport", "park", "premier"),
        "ancient" to listOf("ancient")
    )
    private val ACCESSORIES = linkedMapOf(
        "ring" to listOf("ring"),
        "necklace" to listOf("necklace", "amulet", "pendant", "charm"),
        "hat" to listOf("hat", "crown", "cap", "hood", "helm"),
        "cape" to listOf("cape", "cloak", "scarf"),
        "belt" to listOf("belt", "pouch"),
        "glove" to listOf("glove", "gauntlet", "bracelet"),
        "back" to listOf("backpack", "wings", "quiver"),
        "glasses" to listOf("glasses", "goggles", "lens", "mask")
    )
    private val ARMOR_SLOTS = listOf(
        EquipmentSlot.HEAD to "head", EquipmentSlot.CHEST to "chest", EquipmentSlot.LEGS to "legs", EquipmentSlot.FEET to "feet"
    )

    /**
     * What `trainer_` conditions can ask about a trainer.
     *
     * @param player Trainer.
     */
    fun valuesOf(player: ServerPlayer): Map<String, Set<String>> {
        val hand = player.mainHandItem
        val armor = ARMOR_SLOTS.map { (slot, name) -> name to player.getItemBySlot(slot) }.filter { !it.second.isEmpty }
        val materials = armor.mapTo(HashSet()) { (_, stack) -> materialOf(stack) ?: specialOf(stack) }
        val full = when {
            armor.isEmpty() -> "none"
            armor.size == ARMOR_SLOTS.size && materials.size == 1 -> materials.first()
            else -> "mixed"
        }
        val state = HashSet<String>()
        armor.forEach { (_, stack) ->
            if (stack.isDamageableItem && stack.maxDamage - stack.damageValue <= stack.maxDamage * DAMAGED_SHARE) state += "damaged"
            if (stack.isEnchanted) state += "enchanted"
        }
        val ball = listOf(hand, player.offhandItem).firstOrNull { it.item is PokeBallItem }
        return mapOf(
            "trainer_hand" to setOf(handOf(hand)),
            "trainer_offhand" to setOf(handOf(player.offhandItem)),
            "trainer_hand_material" to setOfNotNull(materialOf(hand)),
            "trainer_armor" to materials,
            "trainer_armor_full" to setOf(full),
            "trainer_armor_worn" to armor.mapTo(HashSet()) { it.first },
            "trainer_armor_state" to state,
            "trainer_ball" to (ball?.let(::ballGroupsOf) ?: emptySet()),
            "trainer_accessory" to accessoriesOf(player).flatMapTo(HashSet()) { accessoryGroupsOf(it) }
        )
    }

    /**
     * Names for `{trainer_item}`, `{trainer_ball}` and `{trainer_accessory}`.
     *
     * @param player Trainer.
     */
    fun namesOf(player: ServerPlayer): Map<String, Component> {
        val names = HashMap<String, Component>()
        if (!player.mainHandItem.isEmpty) names["trainer_item"] = player.mainHandItem.hoverName
        listOf(player.mainHandItem, player.offhandItem).firstOrNull { it.item is PokeBallItem }?.let { names["trainer_ball"] = it.hoverName }
        accessoriesOf(player).firstOrNull()?.let { names["trainer_accessory"] = it.hoverName }
        return names
    }

    /**
     * What a held item is, like `sword`, `bow` or `poke_ball`.
     *
     * @param stack The item.
     */
    fun handOf(stack: ItemStack): String {
        val item = stack.item
        return when {
            stack.isEmpty -> "empty"
            stack.`is`(ItemTags.SWORDS) -> "sword"
            stack.`is`(ItemTags.AXES) -> "axe"
            stack.`is`(ItemTags.PICKAXES) -> "pickaxe"
            stack.`is`(ItemTags.SHOVELS) -> "shovel"
            stack.`is`(ItemTags.HOES) -> "hoe"
            item is CrossbowItem -> "crossbow"
            item is BowItem -> "bow"
            item is TridentItem -> "trident"
            item is MaceItem -> "mace"
            item is ShieldItem -> "shield"
            item is FishingRodItem -> "fishing_rod"
            item is PokeBallItem -> "poke_ball"
            stack.has(DataComponents.FOOD) -> "food"
            pathOf(stack).endsWith("torch") -> "torch"
            item is BlockItem -> "block"
            else -> "other"
        }
    }

    private fun pathOf(stack: ItemStack): String = BuiltInRegistries.ITEM.getKey(stack.item).path

    private fun materialOf(stack: ItemStack): String? {
        if (stack.isEmpty) return null
        val path = pathOf(stack)
        return MATERIALS.firstOrNull { path.startsWith(it + "_") || path.contains("_${it}_") }
    }

    private fun specialOf(stack: ItemStack): String = when {
        stack.item is ElytraItem -> "elytra"
        pathOf(stack).contains("pumpkin") -> "pumpkin"
        else -> "other"
    }

    /**
     * Groups of a Poké Ball by its id: [BALLS] by keyword, `basic` when none fits, and `custom` for this mod's own.
     *
     * @param stack The Poké Ball.
     */
    fun ballGroupsOf(stack: ItemStack): Set<String> {
        val id = BuiltInRegistries.ITEM.getKey(stack.item)
        val groups = BALLS.filterValues { words -> words.any { it in id.path } }.keys.toMutableSet()
        if (groups.isEmpty()) groups += "basic"
        if (id.namespace == "caraca_customs") groups += "custom"
        return groups
    }

    private fun accessoryGroupsOf(stack: ItemStack): Set<String> {
        val path = pathOf(stack)
        return ACCESSORIES.filterValues { words -> words.any { it in path } }.keys.ifEmpty { setOf("other") } + "any"
    }

    /**
     * Accessories worn with the Accessories mod, read without depending on it; empty without the mod or when its API
     * changed.
     */
    private fun accessoriesOf(player: ServerPlayer): List<ItemStack> {
        if (!FabricLoader.getInstance().isModLoaded("accessories")) return emptyList()
        return runCatching {
            val api = Class.forName("io.wispforest.accessories.api.AccessoriesCapability")
            val capability = api.getMethod("get", LivingEntity::class.java).invoke(null, player) ?: return emptyList()
            val equipped = capability.javaClass.getMethod("getAllEquipped").invoke(capability) as List<*>
            equipped.mapNotNull { entry -> entry?.javaClass?.getMethod("stack")?.invoke(entry) as? ItemStack }.filter { !it.isEmpty }
        }.getOrDefault(emptyList())
    }
}
