package com.caraca.customs.mixin.armor;

import com.caraca.customs.armor.StoneArmorEffects;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Lets a player in Water Stone armor mine while floating in water as fast as on land
 * ({@link StoneArmorEffects#miningMultiplier}).
 *
 * @author hadouz01
 * @since 1.10.1
 */
@Mixin(Player.class)
public abstract class PlayerMiningMixin {

    @ModifyReturnValue(method = "getDestroySpeed", at = @At("RETURN"))
    private float caraca$mineLikeOnLand(float speed) {
        return speed * StoneArmorEffects.miningMultiplier((Player) (Object) this);
    }
}
