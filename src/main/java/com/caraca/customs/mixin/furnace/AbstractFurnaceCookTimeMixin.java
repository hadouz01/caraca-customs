package com.caraca.customs.mixin.furnace;

import com.caraca.customs.furnace.TieredFurnaceBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Shortens the cook time of every recipe in an upgraded furnace by its tier's speed
 * ({@link TieredFurnaceBlockEntity#cookTimeOf}).
 *
 * @author hadouz01
 * @since 1.10.2
 */
@Mixin(AbstractFurnaceBlockEntity.class)
public abstract class AbstractFurnaceCookTimeMixin {

    @Inject(method = "getTotalCookTime", at = @At("RETURN"), cancellable = true)
    private static void caraca$cookFaster(Level level, AbstractFurnaceBlockEntity furnace, CallbackInfoReturnable<Integer> cir) {
        if (furnace instanceof TieredFurnaceBlockEntity tiered) cir.setReturnValue(tiered.cookTimeOf(cir.getReturnValue()));
    }
}
