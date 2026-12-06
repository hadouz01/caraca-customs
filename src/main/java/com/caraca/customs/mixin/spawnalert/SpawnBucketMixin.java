package com.caraca.customs.mixin.spawnalert;

import com.caraca.customs.spawnalert.SpawnAlerts;
import com.cobblemon.mod.common.api.spawning.detail.SingleEntitySpawnAction;
import com.cobblemon.mod.common.api.spawning.detail.SpawnAction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Tells the spawn alerts which rarity bucket a Cobblemon spawn came from while its entity is being added, since the entity
 * doesn't keep it ({@link SpawnAlerts#spawningBucket}).
 *
 * @author hadouz01
 * @since 1.10.11
 */
@Mixin(value = SingleEntitySpawnAction.class, remap = false)
public abstract class SpawnBucketMixin {

    @Inject(method = "run", at = @At("HEAD"))
    private void caraca$startBucket(CallbackInfoReturnable<Object> cir) {
        SpawnAlerts.spawningBucket = ((SpawnAction<?>) (Object) this).getBucket();
    }

    @Inject(method = "run", at = @At("RETURN"))
    private void caraca$endBucket(CallbackInfoReturnable<Object> cir) {
        SpawnAlerts.spawningBucket = null;
    }
}
