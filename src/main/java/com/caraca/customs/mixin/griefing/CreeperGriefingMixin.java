package com.caraca.customs.mixin.griefing;

import com.caraca.customs.griefing.MobGriefing;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Keeps Creeper explosions from breaking blocks while Creeper griefing is off ({@link MobGriefing#creeperExplosion}).
 *
 * @author hadouz01
 * @since 1.10.3
 */
@Mixin(Creeper.class)
public abstract class CreeperGriefingMixin {

    @ModifyArg(
            method = "explodeCreeper",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;explode(Lnet/minecraft/world/entity/Entity;DDDFLnet/minecraft/world/level/Level$ExplosionInteraction;)Lnet/minecraft/world/level/Explosion;"
            ),
            index = 5
    )
    private Level.ExplosionInteraction caraca$keepBlocks(Level.ExplosionInteraction interaction) {
        return MobGriefing.creeperExplosion(interaction);
    }
}
