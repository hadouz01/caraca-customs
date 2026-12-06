package com.caraca.customs.mixin.client;

import com.caraca.customs.client.painting.BallPaintClient;
import com.cobblemon.mod.common.util.ResourceLocationExtensionsKt;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Swaps the Colourful Ball's party and PC icon for the one in the colors of the Pokémon shown, through
 * {@link BallPaintClient#assetPathOf}.
 *
 * @author hadouz01
 * @since 1.9.0
 */
@Mixin(value = ResourceLocationExtensionsKt.class, remap = false)
public abstract class BallAssetPathMixin {

    @Inject(method = "toAssetPath", at = @At("RETURN"), cancellable = true)
    private static void caraca$paintedIcon(ResourceLocation location, String prefix, String suffix, CallbackInfoReturnable<ResourceLocation> cir) {
        cir.setReturnValue(BallPaintClient.assetPathOf(location, prefix, cir.getReturnValue()));
    }
}
