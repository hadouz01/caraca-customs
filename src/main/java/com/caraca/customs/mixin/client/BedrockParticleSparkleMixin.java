package com.caraca.customs.mixin.client;

import com.caraca.customs.client.painting.BallPaintClient;
import com.cobblemon.mod.common.api.snowstorm.BedrockParticleOptions;
import com.cobblemon.mod.common.client.particle.BedrockParticleOptionsRepository;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Swaps the Colourful Ball's particle effects, which don't exist, for the sparkle of the Pokémon coming out of it,
 * through {@link BallPaintClient#effectFor}.
 *
 * @author hadouz01
 * @since 1.9.0
 */
@Mixin(value = BedrockParticleOptionsRepository.class, remap = false)
public abstract class BedrockParticleSparkleMixin {

    @Inject(method = "getEffect", at = @At("HEAD"), cancellable = true)
    private void caraca$useSparkle(ResourceLocation identifier, CallbackInfoReturnable<BedrockParticleOptions> cir) {
        ResourceLocation sparkle = BallPaintClient.effectFor(identifier);
        if (sparkle != null) cir.setReturnValue(((BedrockParticleOptionsRepository) (Object) this).getEffect(sparkle));
    }
}
