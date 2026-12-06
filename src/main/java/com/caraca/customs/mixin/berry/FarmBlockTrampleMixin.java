package com.caraca.customs.mixin.berry;

import com.caraca.customs.armor.LeafStoneHarvests;
import com.caraca.customs.armor.StoneArmor;
import com.caraca.customs.armor.StoneArmorKind;
import com.caraca.customs.config.DynamicConfig;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Keeps players from trampling farmland when they fall on it, following {@link DynamicConfig}'s trampling protection,
 * so the crop or berry tree on it doesn't break. Players in Moon Stone or Leaf Stone armor never trample it. Mobs still
 * trample it like in vanilla.
 *
 * @author hadouz01
 * @since 1.7.11
 */
@Mixin(FarmBlock.class)
public abstract class FarmBlockTrampleMixin {

    /**
     * Skips turning the farmland to dirt when the falling player is protected.
     */
    @WrapWithCondition(
            method = "fallOn",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/FarmBlock;turnToDirt(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V"
            )
    )
    private boolean caraca$keepFarmland(Entity entity, BlockState state, Level level, BlockPos pos) {
        if (!(entity instanceof Player player)) {
            return true;
        }
        if (StoneArmor.wears(player, StoneArmorKind.MOON) || LeafStoneHarvests.keepsFarmland(player)) {
            return false;
        }
        return switch (DynamicConfig.getData().getTramplingProtection()) {
            case NEVER -> true;
            case ALWAYS -> false;
            case BOOTS -> !caraca$wearsProtectiveBoots(player);
        };
    }

    /**
     * Checks for leather or netherite boots, or any boots with Feather Falling.
     */
    @Unique
    private static boolean caraca$wearsProtectiveBoots(Player player) {
        ItemStack boots = player.getItemBySlot(EquipmentSlot.FEET);
        if (boots.is(Items.LEATHER_BOOTS) || boots.is(Items.NETHERITE_BOOTS)) {
            return true;
        }
        var featherFalling = player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FEATHER_FALLING);
        return EnchantmentHelper.getItemEnchantmentLevel(featherFalling, boots) > 0;
    }
}
