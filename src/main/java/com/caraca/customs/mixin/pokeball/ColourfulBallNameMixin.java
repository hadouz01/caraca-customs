package com.caraca.customs.mixin.pokeball;

import com.caraca.customs.painting.BallPainting;
import com.caraca.customs.stored.StoredPokemonBalls;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Names Colourful Balls after the Apricorn color of their lids ({@link BallPainting#nameOf}) and adds the Pokémon inside
 * to the name of balls sent from the PC ({@link StoredPokemonBalls#nameOf}). Balls renamed on an anvil keep their own
 * name, since the custom name is read before this.
 *
 * @author hadouz01
 * @since 1.10.5
 */
@Mixin(Item.class)
public abstract class ColourfulBallNameMixin {

    @ModifyReturnValue(method = "getName(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/network/chat/Component;", at = @At("RETURN"))
    private Component caraca$ballName(Component original, ItemStack stack) {
        Component painted = BallPainting.nameOf(stack);
        return StoredPokemonBalls.nameOf(stack, painted != null ? painted : original);
    }
}
