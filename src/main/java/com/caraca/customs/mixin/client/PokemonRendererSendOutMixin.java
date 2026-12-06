package com.caraca.customs.mixin.client;

import com.caraca.customs.client.painting.BallPaintClient;
import com.cobblemon.mod.common.client.entity.PokemonClientDelegate;
import com.cobblemon.mod.common.client.render.models.blockbench.PosableModel;
import com.cobblemon.mod.common.client.render.pokemon.PokemonRenderer;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lets the ball drawn while a Pokémon comes out use the Pokémon's paint, through {@link BallPaintClient#beginSendOut}.
 *
 * @author hadouz01
 * @since 1.9.0
 */
@Mixin(value = PokemonRenderer.class, remap = false)
public abstract class PokemonRendererSendOutMixin {

    @Inject(method = "renderTransition", at = @At("HEAD"))
    private void caraca$beginSendOut(PosableModel model, int beamMode, PokemonEntity entity, float partialTicks, PoseStack pose,
                                     MultiBufferSource buffer, int light, PokemonClientDelegate delegate, CallbackInfo ci) {
        BallPaintClient.beginSendOut(entity);
    }

    @Inject(method = "renderTransition", at = @At("RETURN"))
    private void caraca$endSendOut(PosableModel model, int beamMode, PokemonEntity entity, float partialTicks, PoseStack pose,
                                   MultiBufferSource buffer, int light, PokemonClientDelegate delegate, CallbackInfo ci) {
        BallPaintClient.endSendOut();
    }
}
