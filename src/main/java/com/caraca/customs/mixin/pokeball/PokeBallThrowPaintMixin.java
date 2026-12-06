package com.caraca.customs.mixin.pokeball;

import com.caraca.customs.painting.BallPainting;
import com.cobblemon.mod.common.item.PokeBallItem;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hands the paint of a thrown Colourful Ball to {@link BallPainting}, so the ball entity it throws carries it.
 *
 * @author hadouz01
 * @since 1.9.0
 */
@Mixin(PokeBallItem.class)
public abstract class PokeBallThrowPaintMixin {

    @Inject(method = "use", at = @At("HEAD"))
    private void caraca$rememberPaint(Level level, Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
        BallPainting.startThrow(player.getItemInHand(hand));
    }

    @Inject(method = "use", at = @At("RETURN"))
    private void caraca$forgetPaint(Level level, Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
        BallPainting.endThrow();
    }
}
