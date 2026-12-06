package com.caraca.customs.mixin.pokeball;

import com.caraca.customs.painting.BallPainting;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Gives a thrown Colourful Ball that drops as an item, after missing or falling into lava, the paint it was thrown with.
 * Cobblemon drops the plain ball, which would lose every color and the sparkle.
 *
 * @author hadouz01
 * @since 1.10.11
 */
@Mixin(Entity.class)
public abstract class BallDropPaintMixin {

    @ModifyVariable(
        method = "spawnAtLocation(Lnet/minecraft/world/item/ItemStack;F)Lnet/minecraft/world/entity/item/ItemEntity;",
        at = @At("HEAD"),
        argsOnly = true
    )
    private ItemStack caraca$keepPaint(ItemStack stack) {
        return BallPainting.paintedDrop((Entity) (Object) this, stack);
    }
}
