package com.caraca.customs.mixin.griefing;

import com.caraca.customs.griefing.MobGriefing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Stops Endermen from picking up and putting down blocks while Enderman griefing is off
 * ({@link MobGriefing#endermenMoveBlocks}).
 *
 * @author hadouz01
 * @since 1.10.3
 */
@Mixin(targets = {
        "net.minecraft.world.entity.monster.EnderMan$EndermanTakeBlockGoal",
        "net.minecraft.world.entity.monster.EnderMan$EndermanLeaveBlockGoal"
})
public abstract class EndermanBlockGoalMixin {

    @Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
    private void caraca$leaveBlocks(CallbackInfoReturnable<Boolean> cir) {
        if (!MobGriefing.endermenMoveBlocks()) {
            cir.setReturnValue(false);
        }
    }
}
