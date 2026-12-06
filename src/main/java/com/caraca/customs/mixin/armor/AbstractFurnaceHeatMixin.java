package com.caraca.customs.mixin.armor;

import com.caraca.customs.armor.StoneArmorEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lets furnaces, smokers and blast furnaces burn without fuel near a player in Fire Stone armor
 * ({@link StoneArmorEffects#heatFurnace}).
 *
 * @author hadouz01
 * @since 1.10.1
 */
@Mixin(AbstractFurnaceBlockEntity.class)
public abstract class AbstractFurnaceHeatMixin {

    @Inject(method = "serverTick", at = @At("HEAD"))
    private static void caraca$heatWithFireArmor(Level level, BlockPos pos, BlockState state, AbstractFurnaceBlockEntity furnace, CallbackInfo ci) {
        StoneArmorEffects.heatFurnace(level, pos, state, furnace);
    }
}
