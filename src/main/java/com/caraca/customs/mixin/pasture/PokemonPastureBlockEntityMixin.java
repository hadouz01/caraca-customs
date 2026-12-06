package com.caraca.customs.mixin.pasture;

import com.caraca.customs.pasture.PastureDrops;
import com.caraca.customs.pasture.PortablePastureInventory;
import com.caraca.customs.pasture.PortablePastureStorage;
import com.caraca.customs.pasture.PortablePastures;
import com.cobblemon.mod.common.block.entity.PokemonPastureBlockEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Gives Cobblemon's {@link PokemonPastureBlockEntity} what a Portable Pasture needs ({@link PortablePastureStorage}),
 * saved only for Portable Pastures, and puts Pokémon in those without sending them out ({@link PortablePastures#tether}).
 *
 * @author hadouz01
 * @since 1.10.1
 */
@Mixin(PokemonPastureBlockEntity.class)
public abstract class PokemonPastureBlockEntityMixin implements PortablePastureStorage {

    @Unique
    private static final String COMPARTMENT_KEY = "CaracaCompartment";

    @Unique
    private static final String EGG_START_KEY = "CaracaEggStart";

    @Unique
    private static final String EGG_TICKS_KEY = "CaracaEggTicks";

    @Unique
    private final PortablePastureInventory caraca$compartment = new PortablePastureInventory();

    @Unique
    private long caraca$eggStart = -1L;

    @Unique
    private int caraca$eggTicks = -1;

    @Override
    public PortablePastureInventory caraca$compartment() {
        return this.caraca$compartment;
    }

    @Override
    public long caraca$eggStart() {
        return this.caraca$eggStart;
    }

    @Override
    public void caraca$setEggStart(long time) {
        this.caraca$eggStart = time;
        ((BlockEntity) (Object) this).setChanged();
    }

    @Override
    public int caraca$eggTicks() {
        return this.caraca$eggTicks;
    }

    @Override
    public void caraca$setEggTicks(int ticks) {
        this.caraca$eggTicks = ticks;
        ((BlockEntity) (Object) this).setChanged();
    }

    @Unique
    private boolean caraca$isPortable() {
        return PortablePastures.isPortable(((BlockEntity) (Object) this).getBlockState());
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void caraca$watchCompartment(BlockPos pos, BlockState state, CallbackInfo ci) {
        this.caraca$compartment.addListener(container -> ((BlockEntity) (Object) this).setChanged());
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void caraca$saveCompartment(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        if (!caraca$isPortable()) return;
        tag.put(COMPARTMENT_KEY, ContainerHelper.saveAllItems(new CompoundTag(), this.caraca$compartment.getItems(), registries));
        tag.putLong(EGG_START_KEY, this.caraca$eggStart);
        tag.putInt(EGG_TICKS_KEY, this.caraca$eggTicks);
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void caraca$loadCompartment(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        if (tag.contains(COMPARTMENT_KEY, CompoundTag.TAG_COMPOUND)) {
            this.caraca$compartment.clearContent();
            ContainerHelper.loadAllItems(tag.getCompound(COMPARTMENT_KEY), this.caraca$compartment.getItems(), registries);
        }
        if (tag.contains(EGG_START_KEY)) this.caraca$eggStart = tag.getLong(EGG_START_KEY);
        if (tag.contains(EGG_TICKS_KEY)) this.caraca$eggTicks = tag.getInt(EGG_TICKS_KEY);
    }

    @Inject(method = "togglePastureOn", at = @At("HEAD"), remap = false)
    private void caraca$dropNearby(boolean on, CallbackInfo ci) {
        BlockEntity self = (BlockEntity) (Object) this;
        if (caraca$isPortable() || !(self.getLevel() instanceof ServerLevel level)) return;
        PastureDrops.tickRegular(level, (PokemonPastureBlockEntity) (Object) this);
    }

    @Inject(method = "canAddPokemon", at = @At("HEAD"), cancellable = true, remap = false)
    private void caraca$canAddWithoutWalking(ServerPlayer player, Pokemon pokemon, int maxPerPlayer, CallbackInfoReturnable<Boolean> cir) {
        if (caraca$isPortable()) cir.setReturnValue(PortablePastures.canAdd((PokemonPastureBlockEntity) (Object) this, player, pokemon, maxPerPlayer));
    }

    @Inject(method = "tether", at = @At("HEAD"), cancellable = true, remap = false)
    private void caraca$tetherInside(ServerPlayer player, Pokemon pokemon, Direction directionToBehind, CallbackInfoReturnable<Boolean> cir) {
        if (caraca$isPortable()) cir.setReturnValue(PortablePastures.tether((PokemonPastureBlockEntity) (Object) this, player, pokemon));
    }
}
