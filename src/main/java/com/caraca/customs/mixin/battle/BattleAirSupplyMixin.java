package com.caraca.customs.mixin.battle;

import com.caraca.customs.battle.BattleBreath;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keeps the air of players in a Pokémon battle as it is, under water or out of it ({@link BattleBreath}).
 *
 * @author hadouz01
 * @since 1.10.8
 */
@Mixin(LivingEntity.class)
public abstract class BattleAirSupplyMixin {

    @Inject(method = "decreaseAirSupply", at = @At("HEAD"), cancellable = true)
    private void caraca$holdBreath(int air, CallbackInfoReturnable<Integer> cir) {
        if (BattleBreath.holdsBreath((LivingEntity) (Object) this)) cir.setReturnValue(air);
    }

    @Inject(method = "increaseAirSupply", at = @At("HEAD"), cancellable = true)
    private void caraca$keepAir(int air, CallbackInfoReturnable<Integer> cir) {
        if (BattleBreath.holdsBreath((LivingEntity) (Object) this)) cir.setReturnValue(air);
    }
}
