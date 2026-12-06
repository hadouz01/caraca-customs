package com.caraca.customs.mixin.armor;

import com.caraca.customs.armor.StoneArmorEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Keeps mobs from picking a player in Dusk Stone armor as their target, even after being hit by them
 * ({@link StoneArmorEffects#isHidden}).
 *
 * @author hadouz01
 * @since 1.10.1
 */
@Mixin(Mob.class)
public abstract class MobTargetMixin {

    @ModifyVariable(method = "setTarget", at = @At("HEAD"), argsOnly = true)
    private LivingEntity caraca$skipHiddenTarget(LivingEntity target) {
        return StoneArmorEffects.isHidden(target) ? null : target;
    }
}
