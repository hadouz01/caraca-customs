package com.caraca.customs.client.conveyor

import com.caraca.customs.conveyor.BeltConveyorBlock
import com.caraca.customs.conveyor.BeltConveyors
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance
import net.minecraft.client.resources.sounds.SoundInstance
import net.minecraft.core.BlockPos
import net.minecraft.sounds.SoundSource
import net.minecraft.util.RandomSource
import net.minecraft.world.level.Level

/**
 * Hum of a working Belt Conveyor: a looping sound at the block that plays while it's on and stops when it turns off or
 * the block is gone.
 *
 * @author hadouz01
 * @since 1.10.10
 */
object BeltConveyorSound {

    private const val VOLUME = 0.6f

    private val playing = HashMap<BlockPos, Instance>()

    /**
     * Sets the client's hook, so conveyors start their sound, and forgets the sounds on disconnect, since Minecraft
     * stops them all without telling them.
     */
    fun register() {
        BeltConveyors.workingHook = ::ensure
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ -> playing.clear() }
    }

    private fun ensure(level: Level, pos: BlockPos) {
        val current = playing[pos]
        if (current != null && !current.isStopped) return
        val instance = Instance(level, pos.immutable())
        playing[instance.pos] = instance
        Minecraft.getInstance().soundManager.play(instance)
    }

    private class Instance(private val level: Level, val pos: BlockPos) :
        AbstractTickableSoundInstance(BeltConveyors.WORKING_SOUND, SoundSource.BLOCKS, RandomSource.create()) {

        init {
            x = pos.x + 0.5
            y = pos.y + 0.5
            z = pos.z + 0.5
            looping = true
            volume = VOLUME
            attenuation = SoundInstance.Attenuation.LINEAR
        }

        override fun tick() {
            val state = level.getBlockState(pos)
            if (state.block !is BeltConveyorBlock || !state.getValue(BeltConveyorBlock.ACTIVE)) {
                stop()
                playing.remove(pos)
            }
        }
    }
}
