package com.caraca.customs.mixin.client;

import com.caraca.customs.client.furnace.FurnaceSpeedLabel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.FurnaceScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Writes how fast a furnace cooks under the arrow of its screen, like "1x" on a plain Furnace and "3x" on a Gold
 * Furnace ({@link FurnaceSpeedLabel}).
 *
 * @author hadouz01
 * @since 1.10.3
 */
@Mixin(AbstractContainerScreen.class)
public abstract class FurnaceSpeedLabelMixin {

    @Unique
    private static final int ARROW_CENTER_X = 91;

    @Unique
    private static final int LABEL_Y = 53;

    @Unique
    private static final int LABEL_COLOR = 0x404040;

    @Inject(method = "renderLabels", at = @At("TAIL"))
    private void caraca$drawSpeed(GuiGraphics graphics, int mouseX, int mouseY, CallbackInfo ci) {
        if (!((Object) this instanceof FurnaceScreen)) {
            return;
        }
        String label = FurnaceSpeedLabel.labelOf(((Screen) (Object) this).getTitle());
        if (label == null) {
            return;
        }
        var font = Minecraft.getInstance().font;
        graphics.drawString(font, label, ARROW_CENTER_X - font.width(label) / 2, LABEL_Y, LABEL_COLOR, false);
    }
}
