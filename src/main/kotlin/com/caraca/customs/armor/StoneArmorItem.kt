package com.caraca.customs.armor

import net.minecraft.ChatFormatting
import net.minecraft.core.Holder
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ArmorItem
import net.minecraft.world.item.ArmorMaterial
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag

/**
 * A piece of evolution stone armor: netherite with the stone's effects, worn down to its last point of durability
 * instead of breaking ([StoneArmor.isWornOut]). The tooltip lists the set's effects, or how to repair it when it's worn
 * out. Every set shares the light and health lines.
 *
 * @property kind Stone of the set.
 *
 * @author hadouz01
 * @since 1.10.1
 */
class StoneArmorItem(val kind: StoneArmorKind, material: Holder<ArmorMaterial>, type: Type, properties: Properties) :
    ArmorItem(material, type, properties) {

    companion object {
        private val SHARED_EFFECTS = listOf("light", "health")
    }

    override fun appendHoverText(stack: ItemStack, context: TooltipContext, lines: MutableList<Component>, flag: TooltipFlag) {
        if (StoneArmor.isWornOut(stack)) {
            lines.add(Component.translatable("tooltip.caraca_customs.stone_armor.worn_out").withStyle(ChatFormatting.RED))
            lines.add(Component.translatable("tooltip.caraca_customs.stone_armor.repair").withStyle(ChatFormatting.GRAY))
            return
        }
        lines.add(Component.translatable("tooltip.caraca_customs.stone_armor.effects").withStyle(ChatFormatting.GRAY))
        for (effect in 1..kind.effects) {
            lines.add(Component.literal(" • ").append(Component.translatable("tooltip.caraca_customs.${kind.path}_armor.$effect")).withStyle(kind.color))
        }
        for (shared in SHARED_EFFECTS) {
            lines.add(Component.literal(" • ").append(Component.translatable("tooltip.caraca_customs.stone_armor.$shared")).withStyle(kind.color))
        }
    }
}
