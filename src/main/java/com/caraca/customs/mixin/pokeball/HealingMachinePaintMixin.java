package com.caraca.customs.mixin.pokeball;

import com.caraca.customs.painting.BallPaint;
import com.caraca.customs.painting.HealingMachinePaints;
import com.cobblemon.mod.common.api.storage.party.PartyStore;
import com.cobblemon.mod.common.block.entity.HealingMachineBlockEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Keeps the paint of each Colourful Ball put on a Healing Machine next to Cobblemon's ball names, saved and sent to
 * clients with the block entity ({@link HealingMachinePaints}).
 *
 * @author hadouz01
 * @since 1.10.9
 */
@Mixin(value = HealingMachineBlockEntity.class, remap = false)
public abstract class HealingMachinePaintMixin implements HealingMachinePaints {

    @Unique
    private static final String PAINTS_KEY = "CaracaBallPaints";

    @Unique
    private final Map<Integer, String> caraca$paints = new HashMap<>();

    @Unique
    private Map<Integer, String> caraca$snapshot;

    @Override
    public BallPaint caraca$paintAt(int index) {
        String aspect = caraca$paints.get(index);
        return aspect == null ? null : BallPaint.Companion.fromAspects(List.of(aspect));
    }

    @Inject(method = "setUser", at = @At(value = "INVOKE",
            target = "Lcom/cobblemon/mod/common/block/entity/HealingMachineBlockEntity;markUpdated()V"))
    private void caraca$keepPaints(UUID user, PartyStore party, CallbackInfo ci) {
        caraca$paints.clear();
        List<Pokemon> slots = party.toGappyList();
        for (int index = 0; index < slots.size(); index++) {
            Pokemon pokemon = slots.get(index);
            BallPaint paint = pokemon == null ? null : BallPaint.Companion.fromAspects(pokemon.getAspects());
            if (paint != null) caraca$paints.put(index, paint.aspect());
        }
    }

    @Inject(method = "clearData", at = @At("HEAD"))
    private void caraca$clearPaints(CallbackInfo ci) {
        caraca$paints.clear();
    }

    @Inject(method = "snapshotAndClearData", at = @At("HEAD"))
    private void caraca$snapshotPaints(CallbackInfo ci) {
        caraca$snapshot = new HashMap<>(caraca$paints);
    }

    @Inject(method = "restoreSnapshot", at = @At("TAIL"))
    private void caraca$restorePaints(CallbackInfo ci) {
        if (caraca$snapshot == null) return;
        caraca$paints.clear();
        caraca$paints.putAll(caraca$snapshot);
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"), remap = true)
    private void caraca$savePaints(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        if (caraca$paints.isEmpty()) return;
        CompoundTag paints = new CompoundTag();
        caraca$paints.forEach((index, aspect) -> paints.putString(index.toString(), aspect));
        tag.put(PAINTS_KEY, paints);
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"), remap = true)
    private void caraca$loadPaints(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        caraca$paints.clear();
        CompoundTag paints = tag.getCompound(PAINTS_KEY);
        for (String key : paints.getAllKeys()) {
            try {
                caraca$paints.put(Integer.parseInt(key), paints.getString(key));
            } catch (NumberFormatException ignored) {
            }
        }
    }
}
