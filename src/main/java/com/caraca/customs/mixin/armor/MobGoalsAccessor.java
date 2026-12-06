package com.caraca.customs.mixin.armor;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Reaches a mob's goals, to give monsters the Dawn Stone armor's keep away goal.
 *
 * @author hadouz01
 * @since 1.10.3
 */
@Mixin(Mob.class)
public interface MobGoalsAccessor {

    @Accessor("goalSelector")
    GoalSelector caraca$getGoalSelector();
}
