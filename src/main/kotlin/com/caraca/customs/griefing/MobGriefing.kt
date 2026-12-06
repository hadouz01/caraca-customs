package com.caraca.customs.griefing

import com.caraca.customs.config.DynamicConfig
import net.minecraft.world.level.Level

/**
 * The mod's own mob griefing switches, on top of Minecraft's `mobGriefing` rule: Creeper explosions, Endermen moving
 * blocks and Ghast fireballs can each be turned off in the config, while the mobs still hurt like before.
 *
 * @author hadouz01
 * @since 1.10.3
 */
object MobGriefing {

    /**
     * How a Creeper's explosion treats blocks: none at all while Creeper griefing is off.
     *
     * @param interaction What Minecraft would use.
     */
    @JvmStatic
    fun creeperExplosion(interaction: Level.ExplosionInteraction): Level.ExplosionInteraction =
        if (DynamicConfig.data.creeperGriefing) interaction else Level.ExplosionInteraction.NONE

    /**
     * How a Ghast fireball's explosion treats blocks: none at all while Ghast griefing is off.
     *
     * @param interaction What Minecraft would use.
     */
    @JvmStatic
    fun ghastExplosion(interaction: Level.ExplosionInteraction): Level.ExplosionInteraction =
        if (DynamicConfig.data.ghastGriefing) interaction else Level.ExplosionInteraction.NONE

    /**
     * Whether a Ghast fireball's explosion starts fires.
     *
     * @param fire What Minecraft would do.
     */
    @JvmStatic
    fun ghastFire(fire: Boolean): Boolean = fire && DynamicConfig.data.ghastGriefing

    /**
     * Whether Endermen may pick up and put down blocks.
     */
    @JvmStatic
    fun endermenMoveBlocks(): Boolean = DynamicConfig.data.endermanGriefing
}
