package com.caraca.customs.mixin.xaero;

import com.caraca.customs.client.compat.XaeroRadarLevels;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Writes the Pokémon's level over its icon on the entity radar of Xaero's Minimap, with the font, size and background
 * of the altitude label under it ({@link XaeroRadarLevels}).
 *
 * @author hadouz01
 * @since 1.10.6
 */
@Pseudo
@Mixin(targets = "xaero.hud.minimap.radar.render.element.RadarRenderer")
public abstract class XaeroRadarLevelMixin {

    @Shadow(remap = false)
    private double labelScale;

    @Shadow(remap = false)
    private boolean labelsAllowed;

    @Shadow(remap = false)
    private MultiBufferSource.BufferSource minimapBufferSource;

    @Shadow(remap = false)
    private VertexConsumer labelBgBuilder;

    @Unique
    private Entity caraca$entity;

    @Inject(method = "setupRenderForEntity", at = @At("HEAD"), remap = false)
    private void caraca$rememberEntity(Entity entity, CallbackInfo ci) {
        caraca$entity = entity;
    }

    @Inject(method = "renderIcon", at = @At("HEAD"), remap = false)
    private void caraca$drawLevel(
        CallbackInfo ci,
        @Local(argsOnly = true, ordinal = 0) double optionalScale,
        @Local(argsOnly = true, ordinal = 1) double figureScale,
        @Local(argsOnly = true) PoseStack poseStack
    ) {
        if (labelsAllowed) {
            XaeroRadarLevels.draw(caraca$entity, poseStack, minimapBufferSource, labelBgBuilder, labelScale, optionalScale, figureScale);
        }
    }
}
