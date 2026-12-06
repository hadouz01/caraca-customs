package com.caraca.customs.mixin.caracatron;

import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Reads the three slots of a smithing table recipe. In 1.21.1 they're package private and the recipe hands out no
 * ingredients at all, so the Caracatron's recipes tab couldn't show upgrades like netherite or modded gear.
 *
 * @author hadouz01
 * @since 1.8.1
 */
@Mixin(SmithingTransformRecipe.class)
public interface SmithingTransformRecipeAccessor {

    /**
     * Template slot, like the Netherite Upgrade.
     *
     * @return The template ingredient.
     */
    @Accessor("template")
    Ingredient caraca$getTemplate();

    /**
     * Item being upgraded.
     *
     * @return The base ingredient.
     */
    @Accessor("base")
    Ingredient caraca$getBase();

    /**
     * Material added to the base.
     *
     * @return The addition ingredient.
     */
    @Accessor("addition")
    Ingredient caraca$getAddition();
}
