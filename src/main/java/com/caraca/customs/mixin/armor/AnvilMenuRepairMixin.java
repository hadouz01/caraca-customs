package com.caraca.customs.mixin.armor;

import com.caraca.customs.armor.StoneArmor;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Makes each Netherite Ingot repair a third of an evolution stone armor piece on the anvil, instead of a quarter
 * ({@link StoneArmor#repairOf}).
 *
 * @author hadouz01
 * @since 1.10.1
 */
@Mixin(AnvilMenu.class)
public abstract class AnvilMenuRepairMixin extends ItemCombinerMenu {

    @Shadow
    private int repairItemCountCost;

    protected AnvilMenuRepairMixin(MenuType<?> type, int id, Inventory inventory, ContainerLevelAccess access) {
        super(type, id, inventory, access);
    }

    @Inject(method = "createResult", at = @At("TAIL"))
    private void caraca$repairByThirds(CallbackInfo ci) {
        ItemStack result = this.resultSlots.getItem(0);
        if (result.isEmpty()) return;
        int[] repair = StoneArmor.repairOf(this.inputSlots.getItem(0), this.inputSlots.getItem(1));
        if (repair == null) return;
        result.setDamageValue(repair[0]);
        this.repairItemCountCost = repair[1];
    }
}
