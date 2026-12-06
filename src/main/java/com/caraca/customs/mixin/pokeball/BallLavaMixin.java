package com.caraca.customs.mixin.pokeball;

import com.cobblemon.mod.common.entity.pokeball.EmptyPokeBallEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A thrown Poké Ball that misses and falls into lava turns into its item right there, like it does on a block. The item
 * is fire resistant, so it floats on the lava instead of burning.
 *
 * @author hadouz01
 * @since 1.10.10
 */
@Mixin(EmptyPokeBallEntity.class)
public abstract class BallLavaMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void caraca$floatOnLava(CallbackInfo ci) {
        EmptyPokeBallEntity ball = (EmptyPokeBallEntity) (Object) this;
        Entity entity = ball;
        if (entity.level().isClientSide() || entity.isRemoved() || !entity.isInLava()) return;
        if (ball.getCaptureState() != EmptyPokeBallEntity.CaptureState.NOT) return;

        entity.clearFire();
        boolean creative = ball.getOwner() instanceof ServerPlayer player && player.isCreative();
        if (!creative) {
            entity.spawnAtLocation(new ItemStack(ball.getPokeBall().item()));
        }
        entity.discard();
    }
}
