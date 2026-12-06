package com.caraca.customs.mixin.mobmon;

import com.caraca.customs.progression.MobmonLevels;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Gives the Pokémon Gunch's Mobmon pairs with each mob a level from the tier spawn levels ({@link MobmonLevels}),
 * instead of Mobmon's own range. Bosses keep Mobmon's level.
 *
 * @author hadouz01
 * @since 1.10.3
 */
@Pseudo
@Mixin(targets = "gunch.gunchsmobmon.MobGhostPairing")
public abstract class MobmonLevelMixin {

    @Inject(method = "initialLevel", at = @At("RETURN"), cancellable = true, remap = false)
    private static void caraca$tierLevel(Mob mob, CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(MobmonLevels.levelFor(mob, cir.getReturnValue()));
    }
}
