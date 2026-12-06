package com.caraca.customs.mixin.pokeball;

import com.caraca.customs.balls.NativeBallRecipeResults;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.function.Consumer;

/**
 * Makes every loot table that gives a Cobblemon ball replaced by a custom one (chests of vanilla and other mods, mob
 * drops...) give the custom ball instead, through {@link NativeBallRecipeResults}.
 *
 * @author hadouz01
 * @since 1.10.10
 */
@Mixin(LootTable.class)
public abstract class LootTableBallMixin {

    @ModifyVariable(method = "getRandomItemsRaw(Lnet/minecraft/world/level/storage/loot/LootContext;Ljava/util/function/Consumer;)V", at = @At("HEAD"), argsOnly = true)
    private Consumer<ItemStack> caraca$replaceLootBalls(Consumer<ItemStack> output) {
        return stack -> output.accept(NativeBallRecipeResults.replace(stack));
    }
}
