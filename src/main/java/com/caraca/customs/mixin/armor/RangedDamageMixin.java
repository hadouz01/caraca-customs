package com.caraca.customs.mixin.armor;

import com.caraca.customs.armor.DawnStoneEffects;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Cuts ranged hits on someone in Dawn Stone armor down to a quarter ({@link DawnStoneEffects#damageMultiplier}).
 *
 * @author hadouz01
 * @since 1.10.3
 */
@Mixin(LivingEntity.class)
public abstract class RangedDamageMixin {

    @ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true)
    private float caraca$softenRangedHits(float amount, @Local(argsOnly = true) DamageSource source) {
        return amount * DawnStoneEffects.damageMultiplier((LivingEntity) (Object) this, source);
    }
}
