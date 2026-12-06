package com.caraca.customs.mixin.armor;

import com.caraca.customs.armor.LeafStoneHarvests;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Doubles the sweet berries a player in Leaf Stone armor picks by hand ({@link LeafStoneHarvests#picked}).
 *
 * @author hadouz01
 * @since 1.10.3
 */
@Mixin(SweetBerryBushBlock.class)
public abstract class SweetBerryPickMixin {

    @ModifyArg(
            method = "useWithoutItem",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/SweetBerryBushBlock;popResource(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/item/ItemStack;)V"
            ),
            index = 2
    )
    private ItemStack caraca$doubleBerries(ItemStack stack, @Local(argsOnly = true) Player player) {
        return LeafStoneHarvests.picked(stack, player);
    }
}
