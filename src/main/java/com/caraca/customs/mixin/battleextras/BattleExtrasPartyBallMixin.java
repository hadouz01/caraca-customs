package com.caraca.customs.mixin.battleextras;

import com.caraca.customs.client.painting.BallPaintClient;
import com.cobblemon.mod.common.pokemon.Pokemon;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Gives the Colourful Ball its colors on the party strip of Cobblemon Battle Extras, which writes the ball's icon path
 * by hand, so {@link com.caraca.customs.mixin.client.BallAssetPathMixin} never sees it.
 *
 * @author hadouz01
 * @since 1.10.6
 */
@Pseudo
@Mixin(targets = "name.modid.client.PartyInfoSideRenderer")
public abstract class BattleExtrasPartyBallMixin {

    @Inject(method = "getPartyBallTexture", at = @At("RETURN"), cancellable = true, remap = false)
    private static void caraca$paintedIcon(Pokemon pokemon, CallbackInfoReturnable<ResourceLocation> cir) {
        if (pokemon != null) cir.setReturnValue(BallPaintClient.partyIconOf(pokemon, cir.getReturnValue()));
    }
}
