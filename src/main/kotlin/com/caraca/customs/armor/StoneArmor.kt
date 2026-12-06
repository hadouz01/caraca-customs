package com.caraca.customs.armor

import com.caraca.CaracaCustoms
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents
import net.minecraft.Util
import net.minecraft.core.Holder
import net.minecraft.core.Registry
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.item.ArmorItem
import net.minecraft.world.item.ArmorMaterial
import net.minecraft.world.item.CreativeModeTabs
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.crafting.Ingredient
import java.util.EnumMap
import kotlin.math.ceil

/**
 * Evolution stone armor: a netherite armor piece and two evolution stones on a smithing table give a piece of that
 * stone's set ([StoneArmorKind]). Wearing at least two pieces of a set gives its effects ([StoneArmorEffects]), plus
 * 5 more health points. Any piece gives a torch's light, and four pieces of any sets as much light as the Caracatron
 * ([StoneArmorLight]).
 *
 * The pieces never break: they wear down to their last point of durability, and then they stop protecting and lose
 * their effects until they're repaired on an anvil, where each Netherite Ingot brings back a third of the durability.
 *
 * @author hadouz01
 * @since 1.10.1
 */
object StoneArmor {

    private const val NETHERITE_DURABILITY = 37
    private const val ENCHANTABILITY = 15
    private const val TOUGHNESS = 3.0f
    private const val KNOCKBACK_RESISTANCE = 0.1f
    private const val INGOTS_FOR_FULL_REPAIR = 3.0
    private const val PIECES_FOR_EFFECTS = 2

    /**
     * Evolution stones a piece takes on the smithing table.
     */
    const val STONES_PER_PIECE = 2

    private val DEFENSE: Map<ArmorItem.Type, Int> = Util.make(EnumMap(ArmorItem.Type::class.java)) {
        it[ArmorItem.Type.BOOTS] = 3
        it[ArmorItem.Type.LEGGINGS] = 6
        it[ArmorItem.Type.CHESTPLATE] = 8
        it[ArmorItem.Type.HELMET] = 3
        it[ArmorItem.Type.BODY] = 11
    }

    private val PIECES = listOf(ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS)

    private val pieces = EnumMap<StoneArmorKind, List<StoneArmorItem>>(StoneArmorKind::class.java)

    /**
     * Registers every set's material and its four pieces, adds them to the combat tab and starts their effects.
     */
    fun register() {
        for (kind in StoneArmorKind.entries) {
            val material = materialOf(kind)
            pieces[kind] = PIECES.map { type ->
                val item = StoneArmorItem(kind, material, type, Item.Properties().durability(type.getDurability(NETHERITE_DURABILITY)).fireResistant())
                Registry.register(BuiltInRegistries.ITEM, CaracaCustoms.id("${kind.path}_${type.getName()}"), item)
            }
        }
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.COMBAT).register { entries ->
            pieces.values.flatten().forEach(entries::accept)
        }
        StoneArmorEffects.register()
    }

    private fun materialOf(kind: StoneArmorKind): Holder<ArmorMaterial> = Registry.registerForHolder(
        BuiltInRegistries.ARMOR_MATERIAL,
        CaracaCustoms.id(kind.path),
        ArmorMaterial(
            DEFENSE,
            ENCHANTABILITY,
            SoundEvents.ARMOR_EQUIP_NETHERITE,
            { Ingredient.of(Items.NETHERITE_INGOT) },
            listOf(ArmorMaterial.Layer(CaracaCustoms.id(kind.path))),
            TOUGHNESS,
            KNOCKBACK_RESISTANCE
        )
    )

    /**
     * Checks whether an item is a piece of stone armor.
     *
     * @param stack Item to check.
     */
    @JvmStatic
    fun isStoneArmor(stack: ItemStack): Boolean = stack.item is StoneArmorItem

    /**
     * Checks whether a piece of stone armor is down to its last point of durability.
     *
     * @param stack Item to check.
     * @return Whether it's a worn out stone armor piece.
     */
    @JvmStatic
    fun isWornOut(stack: ItemStack): Boolean = stack.item is StoneArmorItem && stack.damageValue >= stack.maxDamage - 1

    /**
     * Limits the wear a stone armor piece takes, so it stops at its last point of durability.
     *
     * @param stack Item being worn down.
     * @param amount Wear asked for.
     * @return The wear it takes.
     */
    @JvmStatic
    fun wearOf(stack: ItemStack, amount: Int): Int {
        if (stack.item !is StoneArmorItem || amount <= 0) return amount
        return amount.coerceAtMost((stack.maxDamage - 1 - stack.damageValue).coerceAtLeast(0))
    }

    /**
     * Works out an anvil repair of stone armor with Netherite Ingots, each bringing back a third of the durability.
     *
     * @param armor The worn piece.
     * @param ingots The ingots offered.
     * @return The damage left and the ingots used, or `null` when it isn't such a repair.
     */
    @JvmStatic
    fun repairOf(armor: ItemStack, ingots: ItemStack): IntArray? {
        if (armor.item !is StoneArmorItem || !ingots.`is`(Items.NETHERITE_INGOT) || !armor.isDamaged) return null
        val perIngot = ceil(armor.maxDamage / INGOTS_FOR_FULL_REPAIR).toInt()
        val used = minOf(ingots.count, ceil(armor.damageValue / perIngot.toDouble()).toInt())
        return intArrayOf((armor.damageValue - used * perIngot).coerceAtLeast(0), used)
    }

    /**
     * Checks whether someone wears at least two working pieces of a set, which is what turns its effects on.
     *
     * @param entity Who's wearing it.
     * @param kind Set to look for.
     */
    @JvmStatic
    fun wears(entity: LivingEntity, kind: StoneArmorKind): Boolean = EquipmentSlot.entries.count { slot ->
        slot.type == EquipmentSlot.Type.HUMANOID_ARMOR && entity.getItemBySlot(slot).let { (it.item as? StoneArmorItem)?.kind == kind && !isWornOut(it) }
    } >= PIECES_FOR_EFFECTS

    /**
     * Counts the working stone armor pieces someone wears, of any set.
     *
     * @param entity Who's wearing them.
     */
    @JvmStatic
    fun piecesWorn(entity: LivingEntity): Int = EquipmentSlot.entries.count { slot ->
        slot.type == EquipmentSlot.Type.HUMANOID_ARMOR && entity.getItemBySlot(slot).let { it.item is StoneArmorItem && !isWornOut(it) }
    }

    /**
     * Checks whether someone wears any set with its effects on, which gives the shared health.
     *
     * @param entity Who's wearing it.
     */
    @JvmStatic
    fun wearsAny(entity: LivingEntity): Boolean = StoneArmorKind.entries.any { wears(entity, it) }
}
