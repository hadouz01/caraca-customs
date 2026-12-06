package com.caraca.customs.mixin.pokeball;

import com.caraca.customs.stored.StoredPokemonBalls;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keeps Poké Balls holding a Pokémon out of every recipe, so crafting, smelting or cooking with one never eats the
 * Pokémon inside.
 *
 * @author hadouz01
 * @since 1.10.5
 */
@Mixin(Ingredient.class)
public abstract class IngredientStoredPokemonMixin {

    @Inject(method = "test(Lnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true)
    private void caraca$skipStoredPokemon(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (StoredPokemonBalls.holdsPokemon(stack)) cir.setReturnValue(false);
    }
}
