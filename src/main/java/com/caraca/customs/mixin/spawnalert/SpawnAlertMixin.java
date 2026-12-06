package com.caraca.customs.mixin.spawnalert;

import com.caraca.customs.spawnalert.SpawnAlerts;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Tells the spawn alerts about every new entity, since commands and eggs skip Cobblemon's spawn event ({@link SpawnAlerts}).
 *
 * @author hadouz01
 * @since 1.10.11
 */
@Mixin(ServerLevel.class)
public abstract class SpawnAlertMixin {

    @Inject(method = "addFreshEntity", at = @At("RETURN"))
    private void caraca$alertSpawn(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) SpawnAlerts.onAdded((ServerLevel) (Object) this, entity);
    }
}
