package com.caraca.customs.mixin.armor;

import com.caraca.customs.armor.StoneArmorEffects;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets a player in Dusk Stone armor look Endermen in the eyes without making them angry.
 *
 * @author hadouz01
 * @since 1.10.1
 */
@Mixin(EnderMan.class)
public abstract class EnderManGazeMixin {

    @Inject(method = "isLookingAtMe", at = @At("HEAD"), cancellable = true)
    private void caraca$ignoreHiddenGaze(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (StoneArmorEffects.isHidden(player)) cir.setReturnValue(false);
    }
}
