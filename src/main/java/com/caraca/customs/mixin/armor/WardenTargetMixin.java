package com.caraca.customs.mixin.armor;

import com.caraca.customs.armor.StoneArmorEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.warden.Warden;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keeps the Warden from getting angry at or chasing a player in Dusk Stone armor.
 *
 * @author hadouz01
 * @since 1.10.1
 */
@Mixin(Warden.class)
public abstract class WardenTargetMixin {

    @Inject(method = "canTargetEntity", at = @At("HEAD"), cancellable = true)
    private void caraca$ignoreHidden(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (entity instanceof LivingEntity living && StoneArmorEffects.isHidden(living)) cir.setReturnValue(false);
    }
}
