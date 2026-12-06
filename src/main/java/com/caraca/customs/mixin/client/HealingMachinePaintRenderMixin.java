package com.caraca.customs.mixin.client;

import com.caraca.customs.client.painting.BallPaintClient;
import com.cobblemon.mod.common.client.render.block.HealingMachineRenderer;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Draws the Colourful Balls on a Healing Machine in their own paint instead of the plain Colourful Ball
 * ({@link BallPaintClient#healingMachineStack}).
 *
 * @author hadouz01
 * @since 1.10.9
 */
@Mixin(HealingMachineRenderer.class)
public abstract class HealingMachinePaintRenderMixin {

    @ModifyExpressionValue(method = "render", at = @At(value = "INVOKE", remap = false,
            target = "Ljava/util/Map$Entry;getKey()Ljava/lang/Object;"))
    private Object caraca$slotIndex(Object index, @Share("slot") LocalIntRef slot) {
        slot.set(index instanceof Integer value ? value : -1);
        return index;
    }

    @ModifyExpressionValue(method = "render", at = @At(value = "INVOKE",
            target = "Lcom/cobblemon/mod/common/pokeball/PokeBall;stack$default(Lcom/cobblemon/mod/common/pokeball/PokeBall;IILjava/lang/Object;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack caraca$paintedBall(ItemStack stack, @Local(argsOnly = true) BlockEntity machine,
                                         @Share("slot") LocalIntRef slot) {
        return BallPaintClient.healingMachineStack(machine, slot.get(), stack);
    }
}
