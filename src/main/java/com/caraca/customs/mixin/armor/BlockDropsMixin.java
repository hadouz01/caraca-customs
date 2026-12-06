package com.caraca.customs.mixin.armor;

import com.caraca.customs.armor.LeafStoneHarvests;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Doubles the drops of plants broken by a player in Leaf Stone armor ({@link LeafStoneHarvests#dropsOf}).
 *
 * @author hadouz01
 * @since 1.10.3
 */
@Mixin(Block.class)
public abstract class BlockDropsMixin {

    @ModifyReturnValue(
            method = "getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)Ljava/util/List;",
            at = @At("RETURN")
    )
    private static List<ItemStack> caraca$doublePlantDrops(List<ItemStack> drops, @Local(argsOnly = true) BlockState state, @Local(argsOnly = true) Entity entity) {
        return LeafStoneHarvests.dropsOf(drops, state, entity);
    }
}
