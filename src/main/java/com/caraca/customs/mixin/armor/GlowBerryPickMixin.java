package com.caraca.customs.mixin.armor;

import com.caraca.customs.armor.LeafStoneHarvests;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.CaveVinesBlock;
import net.minecraft.world.level.block.CaveVinesPlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Gives one more glow berry to a player in Leaf Stone armor picking them from a cave vine
 * ({@link LeafStoneHarvests#pickedGlowBerries}).
 *
 * @author hadouz01
 * @since 1.10.3
 */
@Mixin({CaveVinesBlock.class, CaveVinesPlantBlock.class})
public abstract class GlowBerryPickMixin {

    @WrapOperation(
            method = "useWithoutItem",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/CaveVines;use(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/InteractionResult;"
            )
    )
    private InteractionResult caraca$doubleGlowBerries(Entity entity, BlockState state, Level level, BlockPos pos, Operation<InteractionResult> original) {
        boolean ripe = CaveVines.hasGlowBerries(state);
        InteractionResult result = original.call(entity, state, level, pos);
        if (ripe) {
            LeafStoneHarvests.pickedGlowBerries(entity, level, pos);
        }
        return result;
    }
}
