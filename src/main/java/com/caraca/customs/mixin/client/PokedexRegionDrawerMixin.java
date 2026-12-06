package com.caraca.customs.mixin.client;

import com.caraca.customs.client.gui.pokedex.PokedexRegionDrawer;
import com.cobblemon.mod.common.client.gui.pokedex.PokedexGUI;
import com.cobblemon.mod.common.client.gui.pokedex.PokedexGUIConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Gives Cobblemon's Pokédex region filter a drawer listing every region ({@link PokedexRegionDrawer}), on any Pokédex,
 * opened from the item or from the Caracatron.
 *
 * @author hadouz01
 * @since 1.10.3
 */
@Mixin(PokedexGUI.class)
public abstract class PokedexRegionDrawerMixin {

    @Shadow(remap = false)
    private List<ResourceLocation> availableRegions;

    @Shadow(remap = false)
    private int selectedRegionIndex;

    @Shadow(remap = false)
    private void updatePokemonCounts() {
    }

    @Shadow(remap = false)
    public abstract void updateFilters(boolean init);

    @Unique
    private final PokedexRegionDrawer caraca$regionDrawer = new PokedexRegionDrawer();

    @Unique
    private int caraca$originX() {
        return (((Screen) (Object) this).width - PokedexGUIConstants.BASE_WIDTH) / 2;
    }

    @Unique
    private int caraca$originY() {
        return (((Screen) (Object) this).height - PokedexGUIConstants.BASE_HEIGHT) / 2;
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void caraca$renderRegionDrawer(GuiGraphics context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        int x = caraca$originX();
        int y = caraca$originY();
        caraca$regionDrawer.render(context, x, y, mouseX - x, mouseY - y, availableRegions, selectedRegionIndex);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void caraca$clickRegionDrawer(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        if (button != 0) return;
        boolean used = caraca$regionDrawer.mouseClicked(mouseX - caraca$originX(), mouseY - caraca$originY(), availableRegions, selectedRegionIndex, index -> {
            selectedRegionIndex = index;
            updatePokemonCounts();
            updateFilters(false);
            return kotlin.Unit.INSTANCE;
        });
        if (used) cir.setReturnValue(true);
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void caraca$scrollRegionDrawer(double mouseX, double mouseY, double scrollX, double scrollY, CallbackInfoReturnable<Boolean> cir) {
        if (caraca$regionDrawer.mouseScrolled(mouseX - caraca$originX(), mouseY - caraca$originY(), scrollY)) cir.setReturnValue(true);
    }

    @Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
    private void caraca$dragRegionDrawer(double mouseX, double mouseY, int button, double deltaX, double deltaY, CallbackInfoReturnable<Boolean> cir) {
        if (caraca$regionDrawer.mouseDragged(deltaY)) cir.setReturnValue(true);
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"))
    private void caraca$releaseRegionDrawer(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        caraca$regionDrawer.mouseReleased();
    }
}
