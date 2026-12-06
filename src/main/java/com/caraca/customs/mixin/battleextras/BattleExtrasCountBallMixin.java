package com.caraca.customs.mixin.battleextras;

import com.caraca.customs.client.compat.BattleExtrasBalls;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

/**
 * Gives this mod's balls, and the paint of Colourful Balls, to the team counter of Cobblemon Battle Extras
 * ({@link BattleExtrasBalls}). The slot being drawn is caught when the counter reads it.
 *
 * @author hadouz01
 * @since 1.10.8
 */
@Pseudo
@Mixin(targets = "name.modid.client.PokemonCountRenderer")
public abstract class BattleExtrasCountBallMixin {

    @Inject(method = "drawPokemonCount", at = @At("HEAD"), remap = false)
    private static void caraca$startCount(CallbackInfo ci) {
        BattleExtrasBalls.forget();
    }

    @Inject(method = "drawPokemonCount", at = @At("RETURN"), remap = false)
    private static void caraca$endCount(CallbackInfo ci) {
        BattleExtrasBalls.forget();
    }

    @ModifyExpressionValue(method = "drawPokemonCount", remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lname/modid/client/PokemonCountRenderer$RenderedBallSlot;actorUuid()Ljava/util/UUID;"))
    private static UUID caraca$slotActor(UUID actor) {
        return BattleExtrasBalls.seeActor(actor);
    }

    @ModifyExpressionValue(method = "drawPokemonCount", remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lname/modid/client/PokemonCountRenderer$RenderedBallSlot;slotIndex()I"))
    private static int caraca$slotIndex(int index) {
        return BattleExtrasBalls.seeSlot(index);
    }

    @Inject(method = "getBallTextureByName", at = @At("RETURN"), cancellable = true, remap = false)
    private static void caraca$ballIcon(String name, CallbackInfoReturnable<ResourceLocation> cir) {
        cir.setReturnValue(BattleExtrasBalls.iconOf(name, cir.getReturnValue()));
    }
}
