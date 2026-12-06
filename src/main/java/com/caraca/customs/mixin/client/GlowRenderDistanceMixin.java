package com.caraca.customs.mixin.client;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets a glowing Pokémon, like one highlighted from a spawn alert, be drawn 3 chunks farther than usual, so its
 * outline can be seen from afar.
 *
 * @author hadouz01
 * @since 1.10.11
 */
@Mixin(Entity.class)
public abstract class GlowRenderDistanceMixin {

    @Unique
    private static final double EXTRA_BLOCKS = 48.0;

    @Inject(method = "shouldRenderAtSqrDistance", at = @At("HEAD"), cancellable = true)
    private void caraca$farGlow(double distance, CallbackInfoReturnable<Boolean> cir) {
        Entity self = (Entity) (Object) this;
        if (!(self instanceof PokemonEntity) || !self.isCurrentlyGlowing()) return;
        double size = self.getBoundingBox().getSize();
        if (Double.isNaN(size)) size = 1.0;
        double range = size * 64.0 * Entity.getViewScale() + EXTRA_BLOCKS;
        cir.setReturnValue(distance < range * range);
    }
}
