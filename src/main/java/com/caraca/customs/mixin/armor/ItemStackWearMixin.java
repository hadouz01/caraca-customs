package com.caraca.customs.mixin.armor;

import com.caraca.customs.armor.StoneArmor;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Stops evolution stone armor at its last point of durability instead of breaking it, and takes away its armor points
 * and other attributes while it's worn out ({@link StoneArmor}).
 *
 * @author hadouz01
 * @since 1.10.1
 */
@Mixin(ItemStack.class)
public abstract class ItemStackWearMixin {

    @ModifyVariable(
            method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer;Ljava/util/function/Consumer;)V",
            at = @At("HEAD"),
            argsOnly = true
    )
    private int caraca$stopBeforeBreaking(int amount) {
        return StoneArmor.wearOf((ItemStack) (Object) this, amount);
    }

    @Inject(
            method = {
                    "forEachModifier(Lnet/minecraft/world/entity/EquipmentSlotGroup;Ljava/util/function/BiConsumer;)V",
                    "forEachModifier(Lnet/minecraft/world/entity/EquipmentSlot;Ljava/util/function/BiConsumer;)V"
            },
            at = @At("HEAD"),
            cancellable = true
    )
    private void caraca$noAttributesWhenWornOut(CallbackInfo ci) {
        if (StoneArmor.isWornOut((ItemStack) (Object) this)) ci.cancel();
    }
}
