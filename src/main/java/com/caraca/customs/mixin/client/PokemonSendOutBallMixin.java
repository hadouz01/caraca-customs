package com.caraca.customs.mixin.client;

import com.caraca.customs.client.painting.BallPaintClient;
import com.cobblemon.mod.common.client.render.pokemon.PokemonRenderer;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Draws the ball a Pokémon comes out of with the whole Colourful Ball texture in its paint, through
 * {@link BallPaintClient#sendOutTexture}, since Cobblemon draws that ball without its layers.
 *
 * @author hadouz01
 * @since 1.9.0
 */
@Mixin(value = PokemonRenderer.class, remap = false)
public abstract class PokemonSendOutBallMixin {

    @ModifyExpressionValue(
        method = "drawPokeBall",
        at = @At(value = "INVOKE", target = "Lcom/cobblemon/mod/common/client/render/models/blockbench/repository/VaryingModelRepository;getTexture(Lnet/minecraft/resources/ResourceLocation;Lcom/cobblemon/mod/common/client/render/models/blockbench/PosableState;)Lnet/minecraft/resources/ResourceLocation;")
    )
    private ResourceLocation caraca$paintedSendOutBall(ResourceLocation texture) {
        return BallPaintClient.sendOutTexture(texture);
    }
}
