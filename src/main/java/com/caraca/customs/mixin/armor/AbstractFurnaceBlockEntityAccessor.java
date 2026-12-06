package com.caraca.customs.mixin.armor;

import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Reaches a furnace's burn timer, so Fire Stone armor can keep it burning without fuel.
 *
 * @author hadouz01
 * @since 1.10.1
 */
@Mixin(AbstractFurnaceBlockEntity.class)
public interface AbstractFurnaceBlockEntityAccessor {

    @Accessor("litTime")
    int caraca$getLitTime();

    @Accessor("litTime")
    void caraca$setLitTime(int ticks);

    @Accessor("litDuration")
    void caraca$setLitDuration(int ticks);
}
