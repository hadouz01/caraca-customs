package com.caraca.customs.caracatron

import net.minecraft.core.BlockPos
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState

/**
 * Block entity of a placed Caracatron. It holds nothing; it's there so `CaracatronBlockRenderer` can draw the floating
 * device every frame.
 *
 * @author hadouz01
 * @since 1.7.11
 */
class CaracatronBlockEntity(pos: BlockPos, state: BlockState) : BlockEntity(Caracatron.BLOCK_ENTITY, pos, state)
