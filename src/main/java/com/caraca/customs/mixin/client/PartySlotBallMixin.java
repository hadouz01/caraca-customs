package com.caraca.customs.mixin.client;

import com.caraca.customs.client.painting.BallPaintClient;
import com.cobblemon.mod.common.client.gui.interact.partyselect.PartySlotButton;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Gives the Colourful Ball icon its colors on the screen that picks which Pokémon gets an item. That screen only has
 * the Pokémon's properties and aspects, never a Pokémon, so
 * {@link com.caraca.customs.mixin.pokeball.PokemonCaughtBallMixin} never tells whose ball it is.
 *
 * @author hadouz01
 * @since 1.10.6
 */
@Mixin(PartySlotButton.class)
public abstract class PartySlotBallMixin {

    @Inject(
        method = "renderWidget",
        at = @At(
            value = "INVOKE",
            target = "Lcom/cobblemon/mod/common/util/ResourceLocationExtensionsKt;toAssetPath(Lnet/minecraft/resources/ResourceLocation;Ljava/lang/String;Ljava/lang/String;)Lnet/minecraft/resources/ResourceLocation;",
            remap = false
        )
    )
    private void caraca$rememberPaint(GuiGraphics context, int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        PartySlotButton button = (PartySlotButton) (Object) this;
        BallPaintClient.rememberShown(button.getPokemon().getPokeball(), button.getAspects());
    }
}
