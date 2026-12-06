package com.caraca.customs.mixin.progression;

import com.caraca.customs.progression.TierSpawnLevels;
import com.cobblemon.mod.common.entity.pokemon.ai.sensors.AlphaLevelMatchingSensor;
import com.cobblemon.mod.common.pokemon.Pokemon;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Gives wild alphas near a player the highest level of that player's tier spawn levels, or their evolution level when
 * that's higher ({@link TierSpawnLevels#alphaLevelFor}), instead of Cobblemon's match to the strongest party Pokémon,
 * which took alphas well past the tier.
 *
 * @author hadouz01
 * @since 1.10.4
 */
@Mixin(AlphaLevelMatchingSensor.Companion.class)
public abstract class AlphaLevelMatchingMixin {

    @Inject(method = "getTargetLevel", at = @At("RETURN"), cancellable = true, remap = false)
    private void caraca$tierLevel(Pokemon pokemon, ServerPlayer player, CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(TierSpawnLevels.alphaLevelFor(pokemon, player, cir.getReturnValue()));
    }
}
