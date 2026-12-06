package com.caraca.customs.mixin.client;

import com.caraca.customs.client.gui.drops.PokemonDropTooltip;
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.net.messages.client.pasture.OpenPasturePacket;
import com.cobblemon.mod.common.pokemon.Species;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hands the Pokémon of the pasture row under the mouse to the drops box.
 *
 * @author hadouz01
 * @since 1.10.11
 */
@Mixin(targets = "com.cobblemon.mod.common.client.gui.pasture.PasturePokemonScrollList$PastureSlot")
public abstract class PastureSlotDropsMixin {

    @Shadow(remap = false)
    public abstract OpenPasturePacket.PasturePokemonDataDTO getPokemon();

    @Inject(method = "render", at = @At("TAIL"))
    private void caraca$showDrops(GuiGraphics context, int index, int rowTop, int rowLeft, int rowWidth, int rowHeight,
                                  int mouseX, int mouseY, boolean isHovered, float partialTicks, CallbackInfo ci) {
        if (!isHovered) return;
        OpenPasturePacket.PasturePokemonDataDTO pokemon = getPokemon();
        Species species = PokemonSpecies.INSTANCE.getByIdentifier(pokemon.getSpecies());
        if (species != null) PokemonDropTooltip.hover(species.getForm(pokemon.getAspects()));
    }
}
