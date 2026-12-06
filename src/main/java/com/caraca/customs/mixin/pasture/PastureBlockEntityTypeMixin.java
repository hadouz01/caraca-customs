package com.caraca.customs.mixin.pasture;

import com.caraca.customs.pasture.PortablePastures;
import com.cobblemon.mod.common.CobblemonBlockEntities;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets Cobblemon's pasture block entity live in a Portable Pasture, which isn't one of the blocks it was built with.
 *
 * @author hadouz01
 * @since 1.10.1
 */
@Mixin(BlockEntityType.class)
public abstract class PastureBlockEntityTypeMixin {

    @Inject(method = "isValid", at = @At("HEAD"), cancellable = true)
    private void caraca$acceptPortablePasture(BlockState state, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this == CobblemonBlockEntities.PASTURE && PortablePastures.isPortable(state)) cir.setReturnValue(true);
    }
}
