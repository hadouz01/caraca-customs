package com.caraca.customs.mixin.catchindicator;

import com.caraca.customs.client.compat.CatchIndicatorOthers;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Gives Catch Indicator's names a Citrine Ball when the species was caught only by another player
 * ({@link CatchIndicatorOthers}).
 *
 * @author hadouz01
 * @since 1.10.10
 */
@Pseudo
@Mixin(targets = "com.levelsfr.catchindicator.client.PokemonNameRefreshScheduler")
public abstract class CatchIndicatorDecorateMixin {

    @WrapOperation(method = "decorateName", remap = false, at = @At(value = "INVOKE",
            target = "Lcom/levelsfr/catchindicator/client/PokemonNameplateSuffixHelper;composeDisplayName(Lnet/minecraft/network/chat/Component;Lcom/cobblemon/mod/common/pokemon/Pokemon;Lnet/minecraft/network/chat/Component;Z)Lnet/minecraft/network/chat/Component;"))
    private static Component caraca$othersIcon(Component name, Pokemon pokemon, Component icon, boolean known,
                                               Operation<Component> original) {
        return original.call(name, pokemon, CatchIndicatorOthers.iconFor(pokemon, icon), known);
    }
}
