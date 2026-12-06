package com.caraca.customs.mixin.griefing;

import com.caraca.customs.griefing.MobGriefing;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Keeps Ghast fireballs from breaking blocks and starting fires while Ghast griefing is off
 * ({@link MobGriefing#ghastExplosion}, {@link MobGriefing#ghastFire}).
 *
 * @author hadouz01
 * @since 1.10.3
 */
@Mixin(LargeFireball.class)
public abstract class GhastFireballGriefingMixin {

    @ModifyArg(
            method = "onHit",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;explode(Lnet/minecraft/world/entity/Entity;DDDFZLnet/minecraft/world/level/Level$ExplosionInteraction;)Lnet/minecraft/world/level/Explosion;"
            ),
            index = 5
    )
    private boolean caraca$noFire(boolean fire) {
        return MobGriefing.ghastFire(fire);
    }

    @ModifyArg(
            method = "onHit",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;explode(Lnet/minecraft/world/entity/Entity;DDDFZLnet/minecraft/world/level/Level$ExplosionInteraction;)Lnet/minecraft/world/level/Explosion;"
            ),
            index = 6
    )
    private Level.ExplosionInteraction caraca$keepBlocks(Level.ExplosionInteraction interaction) {
        return MobGriefing.ghastExplosion(interaction);
    }
}
