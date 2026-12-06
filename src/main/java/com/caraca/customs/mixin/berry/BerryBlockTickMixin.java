package com.caraca.customs.mixin.berry;

import com.caraca.customs.berry.BerryStageClock;
import com.caraca.customs.config.Feature;
import com.cobblemon.mod.common.block.BerryBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps Cobblemon's {@link BerryBlock} from growing before its stage ends ({@link BerryStageClock}). Its scheduled tick
 * grows the tree right away, so a tick that comes early is moved to the stage's end.
 *
 * @author hadouz01
 * @since 1.7.11
 */
@Mixin(BerryBlock.class)
public abstract class BerryBlockTickMixin {

    /**
     * Moves a tick that came before the stage's end to that moment.
     */
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void caraca$waitForStageEnd(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (!Feature.berriesEnabled() || !(level.getBlockEntity(pos) instanceof BerryStageClock clock)) {
            return;
        }

        long remaining = clock.caraca$stageEndsAt() - level.getGameTime();
        if (remaining > 0) {
            level.scheduleTick(pos, state.getBlock(), (int) remaining);
            ci.cancel();
        }
    }
}
