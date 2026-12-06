package com.caraca.customs.mixin.armor;

import com.caraca.customs.armor.StoneArmorEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.sensing.Sensor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hides players in Dusk Stone armor from the senses of mobs with a brain (Piglins, Hoglins, Zoglins, Breezes...), which
 * pick their targets without going through {@code Mob.setTarget}.
 *
 * @author hadouz01
 * @since 1.10.1
 */
@Mixin(Sensor.class)
public abstract class SensorTargetMixin {

    @Inject(method = {"isEntityAttackable", "isEntityAttackableIgnoringLineOfSight"}, at = @At("HEAD"), cancellable = true)
    private static void caraca$hideFromSenses(LivingEntity attacker, LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
        if (StoneArmorEffects.isHidden(target)) cir.setReturnValue(false);
    }
}
