package com.caraca.customs.mixin.client;

import com.caraca.customs.client.painting.BallPaintClient;
import com.cobblemon.mod.common.client.render.ModelLayer;
import com.cobblemon.mod.common.client.render.ModelTextureSupplier;
import com.cobblemon.mod.common.client.render.models.blockbench.PosableModel;
import com.cobblemon.mod.common.client.render.models.blockbench.repository.RenderContext;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Draws the Colourful Ball's painted layers with the drawn part in its paint's color, through
 * {@link BallPaintClient#textureOf}, whenever Cobblemon draws a bedrock model's layers.
 *
 * @author hadouz01
 * @since 1.9.0
 */
@Mixin(value = PosableModel.class, remap = false)
public abstract class PosableModelPaintMixin {

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lcom/cobblemon/mod/common/client/render/ModelLayer;getTexture()Lcom/cobblemon/mod/common/client/render/ModelTextureSupplier;"))
    private ModelTextureSupplier caraca$paintLayer(ModelLayer layer, Operation<ModelTextureSupplier> original, @Local(argsOnly = true) RenderContext context) {
        return BallPaintClient.textureOf(layer, original.call(layer), context);
    }
}
