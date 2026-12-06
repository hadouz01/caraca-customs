package com.caraca.customs.mixin.berry;

import com.caraca.customs.berry.BerryStageClock;
import com.caraca.customs.config.BerryConfigEntry;
import com.caraca.customs.config.DynamicConfig;
import com.caraca.customs.config.Feature;
import com.caraca.customs.mulch.MulchTracker;
import com.caraca.customs.util.BerryDebugNotifier;
import com.cobblemon.mod.common.api.berry.Berry;
import com.cobblemon.mod.common.api.mulch.MulchVariant;
import com.cobblemon.mod.common.block.entity.BerryBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Hooks into Cobblemon's {@link BerryBlockEntity} for the custom growth stage times (scheduling a block tick for the end of
 * each stage, see {@link BerryStageClock}), Growth Mulch and the mulch harvest counter.
 * <p>
 * Vanilla methods are remapped, Cobblemon ones use {@code remap = false}.
 *
 * @author hadouz01
 * @since 1.0.0
 */
@Mixin(BerryBlockEntity.class)
public abstract class BerryBlockEntityGrowthMixin implements MulchTracker, BerryStageClock {

    @Unique
    private static final int TICKS_PER_MINUTE = 1200;

    @Unique
    private static final int MIN_STAGE_TICKS = 60;

    @Unique
    private static final int MIN_GROWTH_MULCH_STAGE_TICKS = 20;

    @Unique
    private static final int GROWTH_MULCH_DIVISOR = 3;

    @Unique
    private static final String HARVEST_KEY = "CaracaMulchHarvests";

    @Unique
    private static final String STAGE_END_KEY = "CaracaStageEndsAt";

    @Unique
    private int caraca$mulchHarvests = MulchTracker.MULCH_HARVEST_USES;

    @Unique
    private long caraca$stageEndsAt = 0L;

    @Override
    public long caraca$stageEndsAt() {
        return this.caraca$stageEndsAt;
    }

    @Shadow(remap = false)
    private MulchVariant mulchVariant;

    @Shadow(remap = false)
    public abstract Berry berry();

    @Shadow(remap = false)
    public abstract void setStageTimer(int value);

    @Shadow(remap = false)
    public abstract void setGrowthTimer(int value);

    @Shadow(remap = false)
    public abstract void setMulch(MulchVariant mulch, Level world, BlockState state, BlockPos pos);

    @Unique
    private MulchVariant caraca$getSafeMulch() {
        return this.mulchVariant != null ? this.mulchVariant : MulchVariant.NONE;
    }

    @Override
    public boolean caraca$consumeMulchHarvest() {
        if (caraca$getSafeMulch() == MulchVariant.NONE) {
            this.caraca$mulchHarvests = MulchTracker.MULCH_HARVEST_USES;
            return false;
        }

        this.caraca$mulchHarvests--;
        if (this.caraca$mulchHarvests > 0) {
            return false;
        }

        this.caraca$mulchHarvests = MulchTracker.MULCH_HARVEST_USES;
        caraca$clearMulch();
        return true;
    }

    /**
     * Removes the active mulch through Cobblemon's own {@code setMulch}, which resets the native duration,
     * marks the entity dirty and notifies clients so the mulch model disappears.
     */
    @Unique
    private void caraca$clearMulch() {
        BerryBlockEntity self = (BerryBlockEntity) (Object) this;
        Level level = self.getLevel();
        if (level == null) {
            this.mulchVariant = MulchVariant.NONE;
            return;
        }
        this.setMulch(MulchVariant.NONE, level, self.getBlockState(), self.getBlockPos());
    }

    /**
     * Saves the mulch uses left and when the stage ends.
     */
    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void caraca$writeExtraData(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        tag.putInt(HARVEST_KEY, this.caraca$mulchHarvests);
        tag.putLong(STAGE_END_KEY, this.caraca$stageEndsAt);
    }

    /**
     * Reads back the mulch uses left and when the stage ends.
     */
    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void caraca$readExtraData(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        this.caraca$mulchHarvests = tag.contains(HARVEST_KEY) ? tag.getInt(HARVEST_KEY) : MulchTracker.MULCH_HARVEST_USES;
        this.caraca$stageEndsAt = tag.getLong(STAGE_END_KEY);
    }

    /**
     * Rolls the stage time from the berry's settings instead of Cobblemon's, a third of it with Growth Mulch.
     */
    @Inject(method = "goToNextStageTimer", at = @At("HEAD"), cancellable = true, remap = false)
    private void caraca$normalizeStageTimer(int stagesLeft, CallbackInfo ci) {
        if (!Feature.berriesEnabled()) {
            return;
        }

        Berry currentBerry = this.berry();
        if (currentBerry == null || stagesLeft <= 0) {
            return;
        }

        MulchVariant activeMulch = caraca$getSafeMulch();
        int nextStageTicks = caraca$calculateRandomStageTicks(currentBerry);

        if (activeMulch == MulchVariant.GROWTH) {
            nextStageTicks = Math.max(MIN_GROWTH_MULCH_STAGE_TICKS, nextStageTicks / GROWTH_MULCH_DIVISOR);
        }

        this.setStageTimer(nextStageTicks);
        this.setGrowthTimer(nextStageTicks);
        caraca$scheduleStageEnd(nextStageTicks);

        caraca$dispatchDebugNotification(currentBerry, nextStageTicks, activeMulch);
        ci.cancel();
    }

    /**
     * Remembers when the new stage ends and schedules a block tick for then, so the tree grows on time instead of
     * waiting for its next random tick.
     */
    @Unique
    private void caraca$scheduleStageEnd(int ticks) {
        BerryBlockEntity self = (BerryBlockEntity) (Object) this;
        if (!(self.getLevel() instanceof ServerLevel level)) {
            return;
        }
        this.caraca$stageEndsAt = level.getGameTime() + ticks;
        level.scheduleTick(self.getBlockPos(), self.getBlockState().getBlock(), ticks);
    }

    /**
     * Rolls a stage time in ticks between the berry's min and max minutes.
     */
    @Unique
    private int caraca$calculateRandomStageTicks(Berry berry) {
        BerryConfigEntry config = DynamicConfig.getConfigFor(berry.getIdentifier().toString());

        int lowerBoundTicks = Math.max(MIN_STAGE_TICKS, Math.round(config.getMinGrowthTime() * TICKS_PER_MINUTE));
        int upperBoundTicks = Math.max(lowerBoundTicks, Math.round(config.getMaxGrowthTime() * TICKS_PER_MINUTE));

        if (lowerBoundTicks >= upperBoundTicks) {
            return lowerBoundTicks;
        }
        return ThreadLocalRandom.current().nextInt(lowerBoundTicks, upperBoundTicks + 1);
    }

    /**
     * Tells the players in the dimension how long the stage takes, while the growth debugger is on.
     */
    @Unique
    private void caraca$dispatchDebugNotification(Berry berry, int ticks, MulchVariant activeMulch) {
        if (!DynamicConfig.getData().getDebugGrowthTick()) {
            return;
        }

        BerryDebugNotifier.INSTANCE.notifyStageTicksCalculated(
                (BerryBlockEntity) (Object) this,
                berry.getIdentifier().getPath(),
                ticks,
                activeMulch == MulchVariant.RICH,
                activeMulch == MulchVariant.GROWTH
        );
    }
}
