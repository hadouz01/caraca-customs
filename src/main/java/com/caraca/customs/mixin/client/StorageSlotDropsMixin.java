package com.caraca.customs.mixin.client;

import com.caraca.customs.client.gui.drops.PokemonDropTooltip;
import com.cobblemon.mod.common.pokemon.Pokemon;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hands the Pokémon of the PC slot under the mouse to the drops box.
 *
 * @author hadouz01
 * @since 1.10.11
 */
@Mixin(targets = "com.cobblemon.mod.common.client.gui.pc.StorageSlot")
public abstract class StorageSlotDropsMixin {

    @Shadow(remap = false)
    public abstract boolean isHovered(int mouseX, int mouseY);

    @Shadow(remap = false)
    public abstract Pokemon getPokemon();

    @Shadow(remap = false)
    public abstract boolean shouldRender();

    @Inject(method = "renderWidget", at = @At("TAIL"))
    private void caraca$showDrops(GuiGraphics context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        Pokemon pokemon = getPokemon();
        if (pokemon != null && shouldRender() && isHovered(mouseX, mouseY)) {
            PokemonDropTooltip.hover(pokemon.getForm());
        }
    }
}
