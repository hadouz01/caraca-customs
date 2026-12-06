package com.caraca.customs.mixin.pokeball;

import com.caraca.customs.painting.BallPainting;
import com.cobblemon.mod.common.pokeball.PokeBall;
import com.cobblemon.mod.common.pokemon.Pokemon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Tells {@link BallPainting#onCaughtBallRead} whose ball is read, so the client can draw a Pokémon's own Colourful Ball
 * icon on Cobblemon's screens.
 *
 * @author hadouz01
 * @since 1.9.0
 */
@Mixin(value = Pokemon.class, remap = false)
public abstract class PokemonCaughtBallMixin {

    @Inject(method = "getCaughtBall", at = @At("RETURN"))
    private void caraca$caughtBallRead(CallbackInfoReturnable<PokeBall> cir) {
        BallPainting.onCaughtBallRead((Pokemon) (Object) this, cir.getReturnValue());
    }
}
