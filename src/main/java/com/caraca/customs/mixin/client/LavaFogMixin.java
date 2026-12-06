package com.caraca.customs.mixin.client;

import com.caraca.customs.armor.StoneArmorEffects;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lets a player in Fire Stone armor see under lava as far as on land, with the lava fog pushed out to the render
 * distance ({@link StoneArmorEffects#seesInLava}).
 *
 * @author hadouz01
 * @since 1.10.3
 */
@Mixin(FogRenderer.class)
public abstract class LavaFogMixin {

    @Unique
    private static final float FOG_START = -8.0f;

    @Inject(method = "setupFog", at = @At("TAIL"))
    private static void caraca$clearLavaFog(Camera camera, FogRenderer.FogMode mode, float farPlaneDistance, boolean thickFog, float partialTick, CallbackInfo ci) {
        if (camera.getFluidInCamera() != FogType.LAVA || !StoneArmorEffects.seesInLava(camera.getEntity())) {
            return;
        }
        RenderSystem.setShaderFogStart(FOG_START);
        RenderSystem.setShaderFogEnd(farPlaneDistance);
    }
}
