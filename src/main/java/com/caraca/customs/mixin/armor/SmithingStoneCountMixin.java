package com.caraca.customs.mixin.armor;

import com.caraca.customs.armor.StoneArmor;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Makes a stone armor piece on the smithing table take two evolution stones instead of one
 * ({@link StoneArmor#STONES_PER_PIECE}): no result with fewer, and the second one is used up when the piece is taken.
 *
 * @author hadouz01
 * @since 1.10.3
 */
@Mixin(SmithingMenu.class)
public abstract class SmithingStoneCountMixin extends ItemCombinerMenu {

    @Unique
    private static final int ADDITION_SLOT = 2;

    @Unique
    private static final int RESULT_SLOT = 0;

    protected SmithingStoneCountMixin(MenuType<?> type, int containerId, Inventory inventory, ContainerLevelAccess access) {
        super(type, containerId, inventory, access);
    }

    @Inject(method = "createResult", at = @At("TAIL"))
    private void caraca$needTwoStones(CallbackInfo ci) {
        ItemStack result = this.resultSlots.getItem(RESULT_SLOT);
        if (StoneArmor.isStoneArmor(result) && this.inputSlots.getItem(ADDITION_SLOT).getCount() < StoneArmor.STONES_PER_PIECE) {
            this.resultSlots.setItem(RESULT_SLOT, ItemStack.EMPTY);
        }
    }

    @Inject(method = "onTake", at = @At("HEAD"))
    private void caraca$useSecondStone(Player player, ItemStack stack, CallbackInfo ci) {
        if (StoneArmor.isStoneArmor(stack)) {
            this.inputSlots.getItem(ADDITION_SLOT).shrink(StoneArmor.STONES_PER_PIECE - 1);
        }
    }
}
