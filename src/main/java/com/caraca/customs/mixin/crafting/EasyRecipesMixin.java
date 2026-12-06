package com.caraca.customs.mixin.crafting;

import com.caraca.customs.crafting.EasyRecipes;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.crafting.RecipeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/**
 * Swaps Cobblemon's Healing Machine and PC recipes for the easy ones turned on in the config ({@link EasyRecipes}),
 * before the recipe JSONs are parsed.
 *
 * @author hadouz01
 * @since 1.10.3
 */
@Mixin(RecipeManager.class)
public abstract class EasyRecipesMixin {

    @Inject(method = "apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V", at = @At("HEAD"))
    private void caraca$easyRecipes(Map<ResourceLocation, JsonElement> recipes, ResourceManager resourceManager, ProfilerFiller profiler, CallbackInfo ci) {
        EasyRecipes.apply(recipes);
    }
}
